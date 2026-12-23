# Opahride Backend Proxy (Firebase Cloud Functions)

Secure server-side proxy keeping **`SMS_TOKEN_SECRET`** and **`RESEND_API_KEY`** completely out of the Android APK.

## Endpoints (Region: `europe-west2`)
Every endpoint requires:
- `Authorization: Bearer <Firebase Auth ID Token>`
- `X-Firebase-AppCheck: <Firebase App Check Token>`

| Endpoint | Purpose |
| --- | --- |
| `POST /sendPhoneOtp` | Validates `+244 9XXXXXXXX`, rate-limits requests, stores a salted `scrypt` hash in `/otp_challenges/{uid}`, and dispatches SMS via `SMS_GATEWAY_URL` using `SMS_TOKEN_SECRET`. |
| `POST /verifyPhoneOtp` | Verifies the 6-digit code in constant time (max 5 attempts, 5-min TTL) and updates `phoneVerified: true` + `verifiedPhone` on `/users/{uid}`. |
| `POST /sendTripReceiptEmail` | Reads the trip record directly from Firestore `/users/{uid}/trips/{tripId}` (never trusts client-supplied amounts), escapes all fields, and sends a `pt-AO` receipt via Resend (`RESEND_API_KEY`). |

## Deployment Steps
```bash
cd functions
npm install

# 1. Store private secrets in Google Cloud Secret Manager
firebase functions:secrets:set SMS_TOKEN_SECRET
firebase functions:secrets:set RESEND_API_KEY

# 2. Configure non-secret runtime values (SMS_GATEWAY_URL, SMS_SENDER_ID, RESEND_FROM_EMAIL)
cp .env.example .env.gmp-demo-project-529671908
# Edit .env.gmp-demo-project-529671908 with your real SMS provider endpoint and verified Resend sender domain.

# 3. Deploy functions (and ensure firestore.rules are deployed)
npm run build
firebase deploy --only functions
```

> If you deploy to a region other than `europe-west2`, update `BACKEND_BASE_URL` in `app/build.gradle.kts`.
