# Digital Chat v4.0 — Project Index & Visual Showcase

This repository is organized into **4 primary deliverable folders**:

1. **`user-app/`** — Standalone Android User App (Kotlin + Jetpack Compose, Electric Indigo theme, package `com.aistudio.darkchat.xkrmzq`, `compileSdk 36`, `targetSdk 36`, `v4.0.0`).
   - Ready for direct import and APK generation in **CodeAssist** (v1/v2/v3 signing enabled with automatic debug-key fallback for release builds, legacy JNI packaging enabled, real PNG launcher icons across `mdpi`–`xxxhdpi`).
2. **`owner-admin-android/`** — Standalone Android Owner Admin Console (Kotlin + Jetpack Compose, Electric Indigo + Gold theme, package `com.aistudio.digitalchat.admin`, `compileSdk 36`, `targetSdk 36`, `v4.0.0`).
   - Ready for direct import and APK generation in **CodeAssist** with identical v1/v2/v3 signing and legacy packaging guarantees.
3. **`server/`** — Standalone Node.js v4.0.0 backend server handling authentication, messaging, communities, channels, business catalogs/orders/invoices, moderation, appeals, and LiveKit/AI proxy endpoints.
4. **`docs-and-screenshots/`** — Complete technical documentation (`API_DOCUMENTATION.md`, `FEATURE_MATRIX.md`, `WHATSAPP_PARITY_MATRIX.md`, `WHATSAPP_PARITY_AUDIT.md`, `SECURITY_NOTES.md`, `IMPLEMENTATION_REPORT.md`, `DATA_MIGRATION.md`, `COST_AND_PERFORMANCE.md`, `README.md`) plus visual UI mockups in `screenshots/`.

## Visual Showcase (`screenshots/`)

> **Important note:** Because this build environment has no live Android emulator or ADB access, runtime device screenshots cannot be captured automatically. The images below are **illustrative UI mockups** reflecting the Electric Indigo design language and layout concepts of Digital Chat v4.0:

- `01_chats_home_mockup.jpg` — Chats Home concept (filters, unread badges, pinned items, bottom navigation)
- `02_chat_business_mockup.jpg` — Chat Detail & Business Order Invoice card concept
- `03_updates_channels_mockup.jpg` — Updates, Stories, Channels & Community Poll concept
- `04_owner_admin_mockup.jpg` — Owner Admin Console KPIs & Moderation Queue concept
- `05_architecture_overview_mockup.jpg` — High-level architecture overview diagram

## Why Root Build Files Remain

The core Android Studio / AI Studio platform files at the workspace root (`app/`, `build.gradle.kts`, `settings.gradle.kts`, `gradle/`, `gradlew`, `gradle.properties`, `metadata.json`, `.env.example`, `debug.keystore.base64`) are required by the platform preview and streaming emulator and should not be deleted. All source edits in `app/src` are kept strictly synchronized with `user-app/app/src`.
