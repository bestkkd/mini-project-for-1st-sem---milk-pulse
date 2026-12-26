# MilkPulse — Smart Milk Monitoring System (Android)

A modern, offline-capable Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Firebase (Cloud Firestore + Google Sign-In)** for dairy farmers, milk collection centers, and dairy quality managers.

## Key Features

- **Role-Based Authentication & Workspaces**: Secure Google Sign-In via Jetpack Credential Manager with account-locked access for **Admin / Quality Manager**, **Collection Center Operator**, and **Farmer View**.
- **Real-Time Milk Data Entry**: Field-optimized large input form capturing Farmer ID/QR lookup, Morning/Evening shift, Quantity (L), Fat %, SNF %, Protein %, Temperature (°C), Density, Acidity %, pH, Center, Vehicle ID, and Remarks.
- **Automated Quality Grading & Payout Engine**: Real-time A/B/C/Reject grading, 0–100 quality score, dynamic Fat/SNF rate calculation, and automatic anomaly detection (high temperature, low Fat/SNF, pH out-of-range, and unusual >35% yield drops).
- **Bulk CSV Import & Native PDF/CSV Export**: Import batches from Excel/CSV files via Android Storage Access Framework (`OpenDocument`) and export formatted PDF summary reports (`PdfDocument`) or Excel-compatible CSV ledgers (`CreateDocument`).
- **Interactive Analytics Dashboard**: Today / 7 Days / 30 Days / All-Time KPIs, interactive 7-day production bar chart, dual-line Fat & SNF trend chart, peak morning vs. evening shift split, center comparisons, and top contributing farmers.
- **Farmer Directory & QR ID Pass**: Manage dairy suppliers, inspect individual delivery histories, and display deterministic Farmer QR ID cards.
- **Sample Photo Attachment & IoT Readiness**: Attach milk can/sample photos using the zero-permission Android Photo Picker (`PickVisualMedia`) and integrate BLE/USB lactoscan or temperature probes via `IotSensorAdapter`.
- **Bilingual (English + हिन्दी) & Dark Mode**: Instant switching between English and Hindi, plus System/Light/Dark themes.
- **Offline Persistence**: Backed by Cloud Firestore's local cache with automatic cloud sync and an immutable audit log & alert center.

## Setup & Environment

1. **Firebase Configuration**:
   - `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` are excluded via `.gitignore` for public repositories. When cloning, create a Firebase project with **Cloud Firestore** and **Google Sign-In**, download `google-services.json` into `app/`, and add your `firestore_database_id` string resource in `app/src/main/res/values/firebase_applet_config.xml`.
   - Security rules live in `firestore.rules` (schema blueprint in `firebase-blueprint.json`) and are verified via `firestore.test.js`. Replace the bootstrapped admin email with your own before deploying rules.
2. **Environment Variables**:
   - No third-party API keys are required for core operation. If extending with external services, configure secrets via the AI Studio **Secrets panel** (`.env.example`).
3. **Testing Security Rules Locally**:
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```
4. **Building the App**:
   ```bash
   gradle :app:assembleDebug
   ```
