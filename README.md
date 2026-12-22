# Municipalaccounting Android

Native Kotlin / Jetpack Compose offline Android companion project for Municipalaccounting Accountant Edition.

## Status

0.4.0 alpha offline accountant edition. Budget allocation uses the 436 exact 13-digit codes from the supplied `Budget_Preparation_Budget_wiseBULD.xlsx` master, preserves leading zeroes and derives classification from digit 4. The workspace now exposes desktop-equivalent module entry points for receipts/vouchers, deposit slips, cheque controls, bank reconciliation, investments, loans, deposits, advances, TDS acknowledgements, settings, grants, Form 64 payments, registers and reports. No internet permission is requested.

Money uses integer paise with exact decimal conversion. Heads use three function digits and four object digits. The first object digit determines classification: 1 income, 2 expenditure, 3 liability, 4 asset. This follows the desktop project's v1.3.7 classification.

## Build

Open in Android Studio. Install Android SDK 34 and use JDK 17 or newer. With Gradle 8.9 run `gradle :app:assembleDebug :app:testDebugUnitTest`.

## Current limits

The Android build is an offline companion and does not yet reproduce every desktop print layout or multi-line Form 64 deduction/measurement section. PDF printing, Excel file picker/import, cheque-series enforcement, bank reconciliation, period closing and restore-from-file remain follow-up work. Existing desktop backups are not compatible yet.

The build was verified with Gradle debug APK assembly and JVM unit tests. Install only after taking normal backups; this is still an alpha release.
