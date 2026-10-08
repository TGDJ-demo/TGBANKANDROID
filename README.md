# TGBank — TestGrid Demo Banking App

Ultra High Net Worth private-banking demo application built with **Jetpack Compose** for **UI / functional / regression testing** (Appium-friendly unique `testTag` locators throughout).

## Features for Automation

1. **Appium-friendly locators** — Compose test tags are exposed as native resource IDs; controls include stable, unique tags for automation, including payment success, checkmark, and reference-number values.
2. **Beneficiary flows** — saved beneficiaries + ACH / IMPS / NEFT / RTGS transfer rails (dropdown).
3. **Mock payment API traffic** — payments call endpoint-specific `https://httpbin.org/anything/tgbank/api/v1/...` routes. Requests contain only sanitized demo telemetry, a unique request ID, and mock scenario headers; no entered UPI ID, account number, amount, or note is sent.
4. **Form controls** — dropdowns (`ExposedDropdownMenu`), checkboxes, filter chips, switches, text fields.
5. **Slide to Pay** — density- and width-aware control with progress semantics and per-flow track/thumb IDs. UPI requires a completed slide before MPIN/OTP/biometric authorization.
6. **OTP scenario** — OTP dialog before payment (`otp_dialog`, `otp_input_field`, demo OTP `123456`); the combined payment-auth dialog uses `payment_auth_otp_input_field`.
7. **Biometric / fingerprint login** — mockable via Test Controls (`login_biometric_button`, `toggle_mock_biometric`).
8. **Premium color palette** — sapphire, teal, purple, and pink gradients; refined system-serif headings with sans-serif body text, light theme by default, and a persistent dark-mode setting.
9. **Session timeout scenario** — optional and disabled by default. Enable **Test Controls → Simulate Idle Session Timeout** and choose a 15–300 second timeout; the timer includes time spent in the background.
10. **Chaos Mode** — randomized mock API latency/failures, plus deterministic API, slow API, accessibility-policy, unsecured-Wi-Fi, and developer-options payment rejection scenarios from Test Controls.
11. **Sanjay G UHNW profile** — ~$24.5B balance, credit score **850**, banking score **998**, Black Diamond + Invitation-Only Metal cards.
12. **Notifications** — in-app notification center + snackbar toasts.
13. **Push / Seed Database** — Test Controls → “Push / Seed Database to Backend” resets and validates seed data.
14. **Payment auth** — UPI swipe confirmation is required before the MPIN (`123456`) / OTP / biometric dialog; all controls remain accessible to Appium.
15. **Payment success assertions** — transfer and UPI receipts expose separate checkmark and generated-reference locators (`send_success_checkmark`, `send_success_reference_number`, `upi_success_checkmark`, `upi_success_reference_number`).

Application ID: `com.testgrid.bank`

## Build APKs (Debug + Release)

```bash
./gradlew assembleDebug assembleRelease
```

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk`

Open the project root in **Android Studio**, let Gradle sync, then Run on emulator/device.

Login fields start empty. Use the **Use Demo Credentials** action to fill **Sanjay G** / PIN **1234**.

## Test Controls

Access via the flask icon in the top app bar. Includes:

- Force insufficient balance / failed transaction / network error
- Chaos Mode (random payment delay/failure)
- Optional idle-session logout scenario with an adjustable timeout (disabled by default)
- Deterministic mock API failure/slowdown and simulated accessibility, unsecured Wi-Fi, and developer-options security blocks
- Mock biometric success
- Require payment auth / force OTP
- Push / Seed Database
- Reset demo data

## Network logs

Filter Logcat by tag **`TGBankAPI`** for request/response diagnostics. To capture HTTP traffic in Charles, enable **Test Controls → Mock API & Charles Proxy → Route through Charles Proxy** and enter the Charles host reachable from the device (the default `10.0.2.2` is Android Emulator-only), or configure the device Wi-Fi proxy to Charles. To decrypt HTTPS in a debuggable APK, install the Charles user certificate and enable SSL Proxying for `httpbin.org`; the debug build trusts user-installed certificates, while release builds do not. Requests can be matched by `/anything/tgbank/api/v1/upi/pay`, the `X-TG-Bank-Endpoint` header, and unique `X-TG-Request-Id`. Appium can also read `upi_mock_api_response` on the UPI screen or `mock_api_response_status` in Test Controls. This is mock traffic only; use demo data, never real payment details.

## Android Studio open instructions (important)

1. **Unzip** `tg-bank-updated.zip` into a folder, e.g.  
   `~/AndroidStudioProjects/TGBank`  
   (the folder must contain `settings.gradle.kts`, `gradlew`, and `app/` at the **top level**).

2. In Android Studio: **File → Open** → select that folder (the one that contains `settings.gradle.kts`), **not** a parent empty folder.

3. Wait for Gradle sync. If prompted about Gradle JDK, pick **JDK 17** (or Embedded JDK).

4. Build → Rebuild Project, then Run.

If you still see “Cannot find IntelliJ IDEA project files”:
- Close the project
- Delete any partial `.idea` folder inside the project
- **File → Open** the project root again (folder with `settings.gradle.kts`)
- Or from terminal: `./gradlew assembleDebug`

Login fields start empty. Use the **Use Demo Credentials** action to fill **Sanjay G** / PIN **1234**.
