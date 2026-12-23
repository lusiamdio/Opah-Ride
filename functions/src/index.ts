import * as crypto from "node:crypto";
import { initializeApp } from "firebase-admin/app";
import { getAppCheck } from "firebase-admin/app-check";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, getFirestore, Timestamp } from "firebase-admin/firestore";
import { onRequest, Request } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import { Response } from "express";

initializeApp();

const REGION = "europe-west2";
const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-opahride-344da6cd-1a9b-4653-ad4e-d08b6974fec8";

const smsTokenSecret = defineSecret("SMS_TOKEN_SECRET");
const resendApiKey = defineSecret("RESEND_API_KEY");

const db = getFirestore(DATABASE_ID);

const E164_PHONE_REGEX = /^\+[1-9]\d{7,14}$/;
const OTP_CODE_REGEX = /^\d{6}$/;
const TRIP_ID_REGEX = /^[a-zA-Z0-9_-]{1,128}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

const OTP_TTL_MS = 5 * 60 * 1000;
const OTP_RESEND_COOLDOWN_MS = 60 * 1000;
const OTP_MAX_SENDS_PER_HOUR = 5;
const OTP_MAX_ATTEMPTS = 5;
const ONE_HOUR_MS = 60 * 60 * 1000;

interface AuthContext {
  uid: string;
  email?: string;
}

function sendJson(res: Response, status: number, body: Record<string, unknown>): void {
  res.status(status).setHeader("Content-Type", "application/json; charset=utf-8").send(JSON.stringify(body));
}

function normalizeInternationalPhone(raw: unknown): string | null {
  if (typeof raw !== "string") return null;
  const compact = raw.replace(/[\s\-()]/g, "");
  const normalized = compact.startsWith("00") ? `+${compact.slice(2)}` : compact;
  return E164_PHONE_REGEX.test(normalized) ? normalized : null;
}

function maskPhone(phone: string): string {
  if (phone.length < 7) return "***";
  return `${phone.slice(0, 7)} *** ${phone.slice(-3)}`;
}

function escapeHtml(value: string): string {
  return value
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}

function formatKz(amount: number): string {
  const rounded = Math.round(Number.isFinite(amount) ? amount : 0);
  return `${rounded.toLocaleString("pt-PT")} Kz`;
}

function hashOtp(code: string, saltHex: string): Buffer {
  return crypto.scryptSync(code, saltHex, 32);
}

function verifyOtpHash(code: string, storedHash: string): boolean {
  const parts = storedHash.split(":");
  if (parts.length !== 2) return false;
  const [saltHex, expectedHex] = parts;
  if (!saltHex || !expectedHex) return false;
  const expected = Buffer.from(expectedHex, "hex");
  const actual = hashOtp(code, saltHex);
  if (expected.length !== actual.length) return false;
  return crypto.timingSafeEqual(expected, actual);
}

function validateExternalHttpsUrl(rawUrl: string): URL | null {
  try {
    const parsed = new URL(rawUrl);
    if (parsed.protocol !== "https:") return null;
    const host = parsed.hostname.toLowerCase();
    if (
      host === "localhost" ||
      host === "127.0.0.1" ||
      host === "::1" ||
      host === "169.254.169.254" ||
      host.startsWith("10.") ||
      host.startsWith("192.168.") ||
      /^172\.(1[6-9]|2\d|3[01])\./.test(host) ||
      host.endsWith(".local") ||
      host.endsWith(".internal")
    ) {
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

async function authenticateRequest(req: Request, res: Response): Promise<AuthContext | null> {
  if (req.method !== "POST") {
    res.setHeader("Allow", "POST");
    sendJson(res, 405, { error: "Método não permitido." });
    return null;
  }

  const appCheckToken = req.header("X-Firebase-AppCheck");
  if (!appCheckToken) {
    sendJson(res, 401, { error: "Token App Check em falta." });
    return null;
  }
  try {
    await getAppCheck().verifyToken(appCheckToken);
  } catch {
    sendJson(res, 401, { error: "Validação App Check inválida." });
    return null;
  }

  const authHeader = req.header("Authorization") || "";
  if (!authHeader.startsWith("Bearer ")) {
    sendJson(res, 401, { error: "Sessão Google obrigatória." });
    return null;
  }
  const idToken = authHeader.slice("Bearer ".length).trim();
  if (!idToken) {
    sendJson(res, 401, { error: "Token de sessão inválido." });
    return null;
  }

  try {
    const decoded = await getAuth().verifyIdToken(idToken);
    return { uid: decoded.uid, email: decoded.email };
  } catch {
    sendJson(res, 401, { error: "Sessão expirada. Inicie sessão novamente." });
    return null;
  }
}

export const sendPhoneOtp = onRequest(
  { region: REGION, secrets: [smsTokenSecret], cors: false, maxInstances: 10 },
  async (req, res) => {
    const auth = await authenticateRequest(req, res);
    if (!auth) return;

    const phone = normalizeInternationalPhone(req.body?.phone);
    if (!phone) {
      sendJson(res, 400, { error: "Insira um número internacional válido (ex.: +244..., +351..., +1...)." });
      return;
    }

    const gatewayRaw = (process.env.SMS_GATEWAY_URL || "").trim();
    const smsToken = (smsTokenSecret.value() || "").trim();
    const senderId = (process.env.SMS_SENDER_ID || "Opahride").trim().slice(0, 11);

    const gatewayUrl = validateExternalHttpsUrl(gatewayRaw);
    if (!gatewayUrl || !smsToken) {
      sendJson(res, 503, {
        error: "Gateway de SMS ainda não configurado no servidor (SMS_GATEWAY_URL / SMS_TOKEN_SECRET)."
      });
      return;
    }

    const nowMs = Date.now();
    const challengeRef = db.collection("otp_challenges").doc(auth.uid);

    const rateCheck = await db.runTransaction(async (tx) => {
      const snap = await tx.get(challengeRef);
      const data = snap.exists ? snap.data() || {} : {};
      const lastSentMs = data.lastSentAt instanceof Timestamp ? data.lastSentAt.toMillis() : 0;
      const windowStartMs = data.windowStartAt instanceof Timestamp ? data.windowStartAt.toMillis() : 0;
      const sendsInWindow = typeof data.sendsInWindow === "number" ? data.sendsInWindow : 0;

      if (lastSentMs > 0 && nowMs - lastSentMs < OTP_RESEND_COOLDOWN_MS) {
        const waitSec = Math.ceil((OTP_RESEND_COOLDOWN_MS - (nowMs - lastSentMs)) / 1000);
        return { allowed: false as const, message: `Aguarde ${waitSec}s antes de pedir novo código.` };
      }

      const inSameHour = windowStartMs > 0 && nowMs - windowStartMs < ONE_HOUR_MS;
      const nextSends = inSameHour ? sendsInWindow + 1 : 1;
      if (inSameHour && sendsInWindow >= OTP_MAX_SENDS_PER_HOUR) {
        return { allowed: false as const, message: "Limite horário de códigos SMS atingido. Tente mais tarde." };
      }

      const otpCode = crypto.randomInt(100000, 1000000).toString();
      const saltHex = crypto.randomBytes(16).toString("hex");
      const hashHex = hashOtp(otpCode, saltHex).toString("hex");

      tx.set(challengeRef, {
        uid: auth.uid,
        phone,
        otpHash: `${saltHex}:${hashHex}`,
        attempts: 0,
        expiresAt: Timestamp.fromMillis(nowMs + OTP_TTL_MS),
        lastSentAt: Timestamp.fromMillis(nowMs),
        windowStartAt: inSameHour ? Timestamp.fromMillis(windowStartMs) : Timestamp.fromMillis(nowMs),
        sendsInWindow: nextSends,
        updatedAt: FieldValue.serverTimestamp()
      });

      return { allowed: true as const, otpCode };
    });

    if (!rateCheck.allowed) {
      sendJson(res, 429, { error: rateCheck.message });
      return;
    }

    try {
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 10000);
      const smsResponse = await fetch(gatewayUrl.toString(), {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${smsToken}`
        },
        body: JSON.stringify({
          from: senderId,
          to: phone,
          message: `Opahride: o seu código de verificação é ${rateCheck.otpCode}. Válido por 5 minutos.`
        }),
        signal: controller.signal
      });
      clearTimeout(timer);

      if (!smsResponse.ok) {
        await challengeRef.delete().catch(() => undefined);
        sendJson(res, 502, { error: "Não foi possível enviar o SMS através do gateway." });
        return;
      }

      sendJson(res, 200, {
        sent: true,
        maskedPhone: maskPhone(phone),
        expiresInSec: Math.floor(OTP_TTL_MS / 1000)
      });
    } catch {
      await challengeRef.delete().catch(() => undefined);
      sendJson(res, 502, { error: "Falha de ligação ao gateway de SMS." });
    }
  }
);

export const verifyPhoneOtp = onRequest(
  { region: REGION, cors: false, maxInstances: 10 },
  async (req, res) => {
    const auth = await authenticateRequest(req, res);
    if (!auth) return;

    const phone = normalizeInternationalPhone(req.body?.phone);
    const code = typeof req.body?.code === "string" ? req.body.code.trim() : "";

    if (!phone || !OTP_CODE_REGEX.test(code)) {
      sendJson(res, 400, { error: "Número ou código de 6 dígitos inválido." });
      return;
    }

    const challengeRef = db.collection("otp_challenges").doc(auth.uid);
    const nowMs = Date.now();

    const verification = await db.runTransaction(async (tx) => {
      const snap = await tx.get(challengeRef);
      if (!snap.exists) {
        return { ok: false as const, status: 404, error: "Peça primeiro um código SMS." };
      }

      const data = snap.data() || {};
      const storedPhone = typeof data.phone === "string" ? data.phone : "";
      const storedHash = typeof data.otpHash === "string" ? data.otpHash : "";
      const attempts = typeof data.attempts === "number" ? data.attempts : 0;
      const expiresAtMs = data.expiresAt instanceof Timestamp ? data.expiresAt.toMillis() : 0;

      if (storedPhone !== phone) {
        return { ok: false as const, status: 400, error: "O código não corresponde a este número." };
      }
      if (nowMs > expiresAtMs) {
        tx.delete(challengeRef);
        return { ok: false as const, status: 410, error: "Código expirado. Peça um novo SMS." };
      }
      if (attempts >= OTP_MAX_ATTEMPTS) {
        tx.delete(challengeRef);
        return { ok: false as const, status: 429, error: "Demasiadas tentativas. Peça um novo código." };
      }

      if (!verifyOtpHash(code, storedHash)) {
        tx.update(challengeRef, { attempts: attempts + 1, updatedAt: FieldValue.serverTimestamp() });
        const left = Math.max(0, OTP_MAX_ATTEMPTS - (attempts + 1));
        return { ok: false as const, status: 400, error: `Código incorrecto. Restam ${left} tentativa(s).` };
      }

      tx.delete(challengeRef);
      const userRef = db.collection("users").doc(auth.uid);
      tx.set(
        userRef,
        {
          phone,
          verifiedPhone: phone,
          phoneVerified: true,
          updatedAt: FieldValue.serverTimestamp()
        },
        { merge: true }
      );
      return { ok: true as const };
    });

    if (!verification.ok) {
      sendJson(res, verification.status, { error: verification.error });
      return;
    }

    sendJson(res, 200, {
      verified: true,
      phone,
      message: "Número angolano verificado com sucesso."
    });
  }
);

export const sendTripReceiptEmail = onRequest(
  { region: REGION, secrets: [resendApiKey], cors: false, maxInstances: 10 },
  async (req, res) => {
    const auth = await authenticateRequest(req, res);
    if (!auth) return;

    const tripId = typeof req.body?.tripId === "string" ? req.body.tripId.trim() : "";
    const recipientInput = typeof req.body?.recipientEmail === "string"
      ? req.body.recipientEmail.trim().toLowerCase()
      : (auth.email || "").trim().toLowerCase();

    if (!TRIP_ID_REGEX.test(tripId)) {
      sendJson(res, 400, { error: "Identificador de viagem inválido." });
      return;
    }
    if (!recipientInput || recipientInput.length > 254 || !EMAIL_REGEX.test(recipientInput)) {
      sendJson(res, 400, { error: "Insira um endereço de email válido." });
      return;
    }

    const resendKey = (resendApiKey.value() || "").trim();
    const fromEmail = (process.env.RESEND_FROM_EMAIL || "").trim();
    if (!resendKey || !fromEmail) {
      sendJson(res, 503, {
        error: "Envio de email ainda não configurado no servidor (RESEND_API_KEY / RESEND_FROM_EMAIL)."
      });
      return;
    }

    const tripSnap = await db.collection("users").doc(auth.uid).collection("trips").doc(tripId).get();
    if (!tripSnap.exists) {
      sendJson(res, 404, { error: "Recibo não encontrado na sua conta na nuvem." });
      return;
    }

    const trip = tripSnap.data() || {};
    const tripRef = escapeHtml(String(trip.tripRef || tripId));
    const pickup = escapeHtml(String(trip.pickupName || "Luanda"));
    const destination = escapeHtml(String(trip.destinationName || "Luanda"));
    const category = escapeHtml(String(trip.categoryLabel || "OPAH Go"));
    const payment = escapeHtml(String(trip.paymentLabel || "Multicaixa"));
    const partner = escapeHtml(String(trip.counterpartyName || "Parceiro Opahride"));
    const vehicle = escapeHtml(String(trip.vehicleInfo || ""));
    const gross = Number(trip.grossFareKz || 0);
    const commission = Number(trip.commissionKz || 0);
    const net = Number(trip.netDriverKz || 0);
    const distanceKm = Number(trip.distanceKm || 0).toFixed(1);
    const durationMin = Math.round(Number(trip.durationMin || 0));

    const html = `
<!DOCTYPE html>
<html lang="pt-AO">
<body style="margin:0;padding:24px;background:#ffffff;font-family:Arial,sans-serif;color:#000000;">
  <div style="max-width:520px;margin:0 auto;padding:24px;border-radius:20px;background:#f7f7f8;">
    <div style="font-size:24px;font-weight:800;color:#FF6B00;margin-bottom:6px;">Opahride</div>
    <h1 style="font-size:20px;margin:0 0 4px;">Recibo da viagem ${tripRef}</h1>
    <p style="margin:0 0 18px;color:#666666;font-size:14px;">${category} · ${payment} · ${distanceKm} km · ${durationMin} min</p>
    <div style="background:#ffffff;border-radius:14px;padding:16px;margin-bottom:16px;">
      <p style="margin:0 0 8px;font-size:14px;"><strong>Recolha:</strong> ${pickup}</p>
      <p style="margin:0 0 8px;font-size:14px;"><strong>Destino:</strong> ${destination}</p>
      <p style="margin:0 0 8px;font-size:14px;"><strong>Parceiro:</strong> ${partner}${vehicle ? ` (${vehicle})` : ""}</p>
      <hr style="border:none;border-top:1px solid #ececef;margin:12px 0;" />
      <p style="margin:0 0 6px;font-size:14px;">Total bruto: <strong>${escapeHtml(formatKz(gross))}</strong></p>
      <p style="margin:0 0 6px;font-size:13px;color:#666666;">Comissão Opahride (12%): - ${escapeHtml(formatKz(commission))}</p>
      <p style="margin:0;font-size:14px;color:#0a8a4b;"><strong>Líquido motorista: ${escapeHtml(formatKz(net))}</strong></p>
    </div>
    <p style="margin:0;color:#666666;font-size:12px;">Obrigado por viajar com a Opahride em Luanda.</p>
  </div>
</body>
</html>`.trim();

    try {
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 10000);
      const emailResp = await fetch("https://api.resend.com/emails", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${resendKey}`
        },
        body: JSON.stringify({
          from: fromEmail,
          to: [recipientInput],
          subject: `Recibo Opahride ${String(trip.tripRef || tripId)}`,
          html
        }),
        signal: controller.signal
      });
      clearTimeout(timer);

      if (!emailResp.ok) {
        sendJson(res, 502, { error: "O serviço Resend recusou o envio do recibo." });
        return;
      }

      sendJson(res, 200, {
        sent: true,
        message: `Recibo enviado para ${recipientInput}.`
      });
    } catch {
      sendJson(res, 502, { error: "Falha de ligação ao serviço de email." });
    }
  }
);
