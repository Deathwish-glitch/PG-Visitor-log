# QA Verification Report — PG Visitor Register (Android & Web Portal)

## Root Causes Identified & Fixed for Google Lens QR Scanning
1. **Broken Default Browser URL Removed**: Previously, when `webAppUrl` was blank, the QR code encoded the AI Studio emulator preview host, which requires AI Studio sign-in and does not host the visitor form. Removed that fallback and added strict `https://` validation + an inline **Public Browser Portal URL** setup card directly on the QR Code tab.
2. **ISO QR Contrast & Quiet Zone Upgrade**: Updated `QrCodeGenerator` (PNG bitmap, printable poster, and SVG) from `#173B2E` with `MARGIN = 2` to pure `#000000` black on `#FFFFFF` white with an ISO 18004 4-module quiet zone (`MARGIN = 4`), integer module scaling, `FilterQuality.None`, and an unclipped white border in `AdminQrCodeTab`.
3. **Warm-Launch Deep Link & In-App HTML Portal Preview**: Updated `AndroidManifest.xml` (`launchMode="singleTop"`) and `MainActivity.onNewIntent` for `pgvisitor://register`, added single-file `web_portal/pg_portal_standalone.html` (and bundled it in `app/src/main/assets/pg_portal_standalone.html`) for secure in-app `WebView` preview (`allowFileAccess = false`) and 1-file Apps Script deployment.

## Test Cases & Results

| # | Test Case | Result | Supporting Evidence |
|---|---|---|---|
| 1 | **QR Code Scannability & Target URL** | **Pass** | Regenerated `web_portal/pg_entrance_qr.png` (800x800, `#000000` on `#FFFFFF`, `MARGIN=4`) and `web_portal/pg_entrance_qr.svg`; decoded cleanly via ZXing `QRCodeReader` (`DECODED_QR=pgvisitor://register?pg=Green%20View%20PG`). |
| 2 | **Web Portal Form Load, Validation & Test Entry Submission** | **Pass** | Confirmed JS syntax and simulated submitting a 2-guest entry (`PGV-12345678`) without login via Node DOM VM (`WEB_PORTAL_E2E_DASHBOARD_AND_FILTER=PASS`), and built `pg_portal_standalone.html`. |
| 3 | **Web Portal Admin Dashboard & Filters** | **Pass** | Verified daily logs table updates, **Total Arrivals** (`2`) and **Active Guests (On Premises)** (`2` → `0` on Check Out), and date-range filter isolation. |
| 4 | **Backend & Firestore Security Rules** | **Pass** | 5/5 Firestore emulator tests (`firestore.test.js`) passed on `127.0.0.1:8085`; zero anonymous/password auth verified. |
| 5 | **Android Unit Tests & APK Build** | **Pass** | `VisitorValidatorTest` (7/7 tests) and `compile_applet` both passed cleanly. |
| 6 | **Physical Phone Google Lens Camera Scan** | **Manual Action Needed for Browser Redirect** | To open the HTML form in an external phone browser via Google Lens, paste your deployed Google Apps Script `/exec` (or public HTTPS web form) URL into the QR tab's **Public Browser Portal URL** box and tap **Save QR URL**. |
