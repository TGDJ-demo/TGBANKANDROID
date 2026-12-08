# TGBank Appium test

This Maven project contains one TestNG scenario: sign in with the local demo account, scan a UPI QR payment, and complete the app's simulated payment. For TestGrid, it uses the documented device image-injection API to install the APK and inject a generated QR image. On a local emulator, it uses the app's demo-merchant scan option.

The debug APK is at `../app/build/outputs/apk/debug/app-debug.apk`. The TestGrid API uploads and installs this APK together with the generated QR image. Set `TESTGRID_APK_PATH` if you want to use another local APK.

The repository debug APK launches `com.testgrid.bank.MainActivity`. When using another APK, set `TESTGRID_APP_PACKAGE` and `TESTGRID_APP_ACTIVITY` to the package and launcher activity declared in that APK's manifest.

## TestGrid environment

- `TESTGRID_USER_TOKEN`: TestGrid user token.
- `TESTGRID_SESSION_COOKIE`: TestGrid `ci_session` cookie value, used for image upload.

Optional:

- `APPIUM_SERVER_URL` defaults to `https://cotesterdemo.testgrid.io/quantumgrid/wd/hub`.
- `TESTGRID_API_BASE_URL` defaults to `https://cotesterdemo.testgrid.io`.
- `TESTGRID_APK_PATH` defaults to the repository's `app/build/outputs/apk/debug/app-debug.apk`, whether Maven is run from the repository root or `appium-tests`.
- `TESTGRID_APP_PACKAGE` and `TESTGRID_APP_ACTIVITY` optionally override the APK package and launcher activity for TestGrid. Defaults match the repository debug APK.
- `TESTGRID_IMAGE_PATH` optionally points to a PNG or JPEG UPI QR image. If omitted, the test generates the dummy payment QR automatically. For a supplied image, the test reads its payee ID and amount from the QR and checks those values in the payment screen.
- `TESTGRID_DEVICE_ID` pins image installation and the Appium run to one TestGrid device; it defaults to `23`, the device ID from the latest session log.
- `TESTGRID_DEVICE_UDID` optionally sets the matching Appium UDID.

For local runs, create the ignored config file and set the token there:

```sh
cp appium-tests/.env.example appium-tests/.env
# Edit appium-tests/.env with your current TestGrid token and cookie.
bash appium-tests/run-testgrid.sh
```

The script loads `appium-tests/.env`, changes to the repository root, and runs the one TestGrid scenario. The `.env` file is ignored by Git; do not commit it. The APK must already exist at `TESTGRID_APK_PATH` (build it with `bash ./gradlew :app:assembleDebug` if needed).

## GitHub Actions

Add `TESTGRID_USER_TOKEN` and `TESTGRID_SESSION_COOKIE` as GitHub Actions repository secrets. Then run **TestGrid Appium** from the Actions tab using **Run workflow**. The workflow builds the debug APK and runs the scenario once; it does not run on pushes. Its optional `device_id` input defaults to `23`; `image_path` can select an image checked into the repository, otherwise the test generates the dummy QR. Configure the same environment variables as CircleCI project secrets when adding CircleCI later.

Before opening an Appium session, the test generates the UPI QR payload `upi://pay?pa=merchant@tg&pn=TG%20Demo%20Store&am=125.00&cu=USD` unless `TESTGRID_IMAGE_PATH` is set. It uploads the image to `/api/image-integration` using `user_token` as a URL query parameter and the `ci_session` cookie header, parses the returned `id`, and passes it as `ImageId` to `tg:cameraInjection` before clicking the camera button. It then POSTs the APK and image to `/api/device/install/image-injection` with resigning enabled. If an API request or device status check fails, no Appium session is created. Camera injection requires an Android 13+ device.

## Local emulator

Start an Android emulator and Appium 2 with the UiAutomator2 driver installed. From this directory, run:

```sh
APPIUM_SERVER_URL=http://127.0.0.1:4723 \
APPIUM_APP_PATH=app/build/outputs/apk/debug/app-debug.apk \
mvn test
```

Relative APK and image paths are resolved from the repository root. The local run does not require TestGrid credentials or a session cookie. It validates login and simulated payment, but uses the app's built-in demo merchant instead of testing camera image injection.
