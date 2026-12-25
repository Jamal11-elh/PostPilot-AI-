# PostPilot AI — Trusted Backend & Web Parity Contract

This document defines the production backend contract required **before public paid launch**, using the exact same Firebase project (`gen-lang-client-0903414719`) and Firestore database shared between the Android app and a future React/TypeScript web application.

## 1. Security Boundary: Prototype vs. Production

| Capability | Phase 1–3 MVP (Current Android App) | Production Launch (Trusted Cloud Functions / Node.js) |
| :--- | :--- | :--- |
| Authentication | Firebase Auth (Google Sign-In via Credential Manager) | Shared Firebase Auth (Google Sign-In + optional Email/Password enabled in Console) |
| Data Isolation | Firestore Security Rules under `/users/{uid}/...` | Identical Firestore Security Rules shared across Android & Web |
| Subscription Tier | Client may ONLY initialize `free` (`dev_preview`); upgrades blocked by rules | Stripe / Google Play Billing webhooks verify receipts and update `subscriptions/current` via Admin SDK |
| AI Quota & Usage | Client reads `usageRecords/{YYYY-MM}` only; direct client writes blocked by rules | Callable HTTPS Function reserves/increments quota atomically inside a Firestore transaction |
| Rate Limiting | Client-side request throttling + App Check | Cloud Functions rate limiter (per UID & IP) + App Check enforcement |
| Product Images | Zero-permission Android Photo Picker analyzed in memory | Optional Firebase Storage bucket (`users/{uid}/brands/{brandId}/logo`, `users/{uid}/products/{id}`) with Storage Rules |
| Publishing | Internal planning records only (`calendarPosts`) | Authorized OAuth tokens stored server-side via Cloud Functions + Secret Manager |

## 2. Planned Cloud Functions Endpoints (TypeScript)

1. **`generateContent`** (`onCall`, App Check required):
   - Verifies `context.auth.uid`.
   - Loads `subscriptions/current` and `usageRecords/{YYYY-MM}` inside `runTransaction`.
   - Rejects with `resource-exhausted` if `generationsUsed >= monthlyQuota`.
   - Enforces per-minute rate limit, loads `brandProfiles/{brandId}`, calls Gemini using the configured model ID from Remote Config / environment variables, persists the result to `generatedContent/{contentId}`, and increments `generationsUsed` atomically.
2. **`analyzeProductPhoto`** (`onCall`, App Check required):
   - Same quota transaction as `generateContent`. Accepts a Storage object path or base64 image payload (< 20 MB) and returns strictly grounded visible characteristics.
3. **`generateCampaign`** (`onCall`, App Check required):
   - Same quota transaction as `generateContent`. Generates a 7-day campaign document under `campaigns/{campaignId}`.
4. **`handleBillingWebhook`** (`onRequest`):
   - Validates webhook signature from Stripe / Google Play Billing RTDN.
   - Updates `users/{uid}/subscriptions/current` with `billingMode: "production"`, authoritative `tier`, `monthlyQuota`, and `brandLimit`.

## 3. Shared Web Client Compatibility Rules

All Firestore documents use platform-agnostic primitives so a future React/TypeScript web app uses the exact same collections and types without migration:
- Dates: ISO strings (`YYYY-MM-DD`) and billing period keys (`YYYY-MM`).
- Timestamps: Firestore `Timestamp` written via `serverTimestamp()`.
- Enums: lowercase strings (`free|creator|growth|agency`, `en|fr|es|ar`, `instagram|facebook|tiktok|linkedin|x|pinterest`, `draft|ready|planned`).
- Media references: optional `logoStoragePath` field (no Android `content://` URIs persisted to Firestore).
