# Municipalaccounting Android

Native Kotlin / Jetpack Compose offline Android companion project for Municipalaccounting Accountant Edition.

## Status

0.1.0 development preview, not a complete replacement for the desktop application. Currently implements local SQLite account heads, two-line balanced journal posting, journal history and ledger balances. No internet permission is requested.

Money uses integer paise with exact decimal conversion. Heads use three function digits and four object digits. The first object digit determines classification: 1 income, 2 expenditure, 3 liability, 4 asset. This follows the desktop project's v1.3.7 classification.

## Build

Open in Android Studio. Install Android SDK 34 and use JDK 17 or newer. With Gradle 8.9 run `gradle :app:assembleDebug :app:testDebugUnitTest`.

## Pending implementation

Council setup, funds/schemes, bank account subledgers, grants and sanction limits, budgets, multi-line vouchers, payment controls, reversals and audit trail, period closing, Form 64, PDF printing, Marathi translation, Excel import/export, backup/restore and migration tests. Existing desktop backups are not compatible yet.

Do not enter live council records into this preview: backup and correction workflows are not available yet. APK builds and GitHub publication must be verified before distributing this project.
