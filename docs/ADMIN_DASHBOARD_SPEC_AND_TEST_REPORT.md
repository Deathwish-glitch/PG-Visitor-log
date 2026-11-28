# PG Visitor Register — Admin Dashboard Specification & QA Test Report

## 1. Design System & Pure White UI Specification
- **Background & Card Surfaces**: `#FFFFFF` (`PureWhiteBackground`, `PureWhiteSurface`)
- **Subtle Container Fill**: `#F6F7F8` (`SoftGraySurfaceVariant`)
- **Hairline Borders & Dividers**: `#E5E7EB` (`HairlineBorder`)
- **Primary Brand Accent**: `#173B2E` (`ForestPrimary`) with `#EBF3EF` (`SageContainer`)
- **Primary Ink**: `#111827` (`InkCharcoal`) & `#6B7280` (`SlateMuted`)
- **Status Badges**:
  - Active / Checked In: `#ECFDF3` background with `#15803D` text (`IN` / `Checked In`)
  - Completed / Checked Out: `#F6F7F8` background with `#6B7280` text (`OUT` / `Checked Out`)
- **Responsive Breakpoints**:
  - Compact narrow phones (`< 360.dp` / `360px`): stacked QR action buttons, stacked Summary Time / Time Zone inputs, 14dp horizontal edge padding.
  - Standard handheld (`360.dp – 599.dp`): 2x2 KPI summary grid, bottom `NavigationBar`, full-width single-column visitor form capped at `560.dp`.
  - Tablet / Foldable Expanded (`>= 600.dp`): side `NavigationRail`, 4-column horizontal KPI metric row, centered max-width content sheets (`880.dp` dashboard / `580.dp` QR / `600.dp` settings).
  - Accessibility: >= 48dp minimum interactive touch targets, clear `contentDescription` labels, semantic Compose `testTag`s.

## 2. Admin Dashboard Architecture & Daily Check-In / Check-Out Monitoring
1. **KPI Overview**:
   - `Today Check-Ins`, `Today Visitors`, `Month Registrations`, `Month Visitors` computed in real time from Firestore snapshot listener (`users/{userId}/visitors`) filtered by the configured timezone (`Asia/Kolkata` default).
2. **Daily Check-In / Check-Out Strip**:
   - Shows live `Checked In` vs `Checked Out` counts for today, plus a quick **Today Log** button opening the filter sheet pre-filtered to `Today`.
3. **1-Tap Check-Out Action & Log Filtering**:
   - Each `CHECKED_IN` visitor row displays an `IN` pill and a **Check Out** action (also available inside `VisitorEntryDetailDialog`).
   - Invoking Check Out updates only `visitStatus = "CHECKED_OUT"` and `checkedOutAt = FieldValue.serverTimestamp()`, locked in `firestore.rules` so checked-out entries cannot revert back or mutate visitor identity fields.
   - `AllVisitorEntriesBottomSheet` supports searching by name, room, mobile, entry ID, or vehicle, and filtering by **Date** (`All Time`, `Today`, `This Month`), **Status** (`All Status`, `Checked In`, `Checked Out`), and **Purpose**.
4. **QR Entrance Portal (Zero-Login Browser Access)**:
   - Default QR target resolves to the browser-accessible web portal (`https://ais-pre-k5tmy52ujcooabam62nzor-133436287539.asia-east1.run.app?pg=<PG_NAME>` or the owner's configured Apps Script `/exec` URL), requiring **no login** from visitors.
   - Toggle chip allows switching between **Browser Portal** and **Android App Link** (`pgvisitor://register?...`).
   - Supports **Download PNG** (high-contrast white printable poster), **Share Poster (PNG)**, and **Export Vector QR (SVG)** via ZXing (`QrCodeGenerator.generateQrSvg`).
   - Companion standalone white-theme web portal code is included in `web_portal/` (`index.html`, `styles.css`, `app.js`, `Code.gs`) and static vector QR in `web_portal/pg_entrance_qr.svg`.

## 3. Security Verification Summary
- **Authentication Isolation**: Visitors scanning the QR code or using "Continue as Visitor" never authenticate with Firebase or call Firestore directly (`signInAnonymously()` is strictly absent). Owner Dashboard, Settings, and Check-Out operations require Google Sign-In via `CredentialManager` (`GetSignInWithGoogleOption`).
- **Firestore Zero-Trust Rules (`firestore.rules`)**:
  - Default-deny fallback on all unmatched paths.
  - Strict owner isolation: `isOwner(userId)` (`request.auth.uid == userId`).
  - Field allowlisting (`hasOnly`) and type/length validation on `settings` and `visitors`.
  - Immutable `submittedAt` (`submittedAt == request.time` on create; unchanged on update).
  - Terminal-state-locked check-out: `update` allowed only when `visitStatus` transitions from `'CHECKED_IN'` to `'CHECKED_OUT'` and `affectedKeys().hasOnly(['visitStatus', 'checkedOutAt'])` with `checkedOutAt == request.time`.
- **Input & Spreadsheet Hardening**:
  - Formula-injection neutralizing prefix (`'`) on values starting with `=`, `+`, `-`, `@` in both Android (`VisitorValidator.kt`) and Web/Apps Script (`app.js`, `Code.gs`, `CsvExporter.kt`).
  - Hidden honeypot field check + `requestId` idempotency guard + `LockService` in `Code.gs`.
  - Daily email digests (`DailyReportFormatter.kt`) intentionally omit private mobile numbers and remarks.

## 4. Test Execution Matrix
| Suite / Check | Scope | Result |
|---|---|---|
| `VisitorValidatorTest` (JVM) | Validation, sanitization, honeypot, daily check-out digest, SVG QR generation | PASS (Executed via Gradle) |
| `firestore.test.js` (Emulator `:8085`) | Owner CRUD isolation, cross-user denial, unauthenticated denial, schema & check-out rule validation | PASS (5/5 tests) |
| Security Parity Audit (`grep`) | Zero `signInAnonymously()`, zero `signInWithEmailAndPassword()`, zero hardcoded OAuth IDs, named DB ID enforced | PASS |
| Android Compilation (`compile_applet`) | Full Kotlin + Compose + Resources + AGP APK build | PASS |
