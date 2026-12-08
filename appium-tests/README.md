# TGBank Appium test

This Maven project contains one TestNG scenario: sign in with the local demo account, scan a UPI QR payment, and complete the app's simulated payment. For TestGrid, it uses the documented device image-injection API to install the APK and inject a generated QR image. On a local emulator, it uses the app's demo-merchant scan option.

The debug APK is at `../app/build/outputs/apk/debug/app-debug.apk`. The TestGrid API uploads and installs this APK together with the generated QR image. Set `TESTGRID_APK_PATH` if you want to use another local APK.

The repository debug APK launches `com.testgrid.bank.MainActivity`. When using another APK, set `TESTGRID_APP_PACKAGE` and `TESTGRID_APP_ACTIVITY` to the package and launcher activity declared in that APK's manifest.

## TestGrid environment

- `TESTGRID_USER_TOKEN`: TestGrid user token.
- `TESTGRID_SESSION_COOKIE`: TestGrid `ci_session` cookie value, used for image upload.
- `TESTGRID_DEVICE_ID`: required in `appium-tests/.env`; this ID selects the image-install target and is resolved through TestGrid to a device-specific Appium URL and UDID for the session.

Optional:

- `TESTGRID_API_BASE_URL` defaults to `https://cotesterdemo.testgrid.io`.
- `APPIUM_SERVER_URL` is used for local Appium runs; set it to a loopback URL such as `http://127.0.0.1:4723`.
- `TESTGRID_APK_PATH` defaults to the repository's `app/build/outputs/apk/debug/app-debug.apk`, whether Maven is run from the repository root or `appium-tests`.
- `TESTGRID_APP_PACKAGE` and `TESTGRID_APP_ACTIVITY` optionally override the APK package and launcher activity for TestGrid. Defaults match the repository debug APK.
- `TESTGRID_IMAGE_PATH` optionally points to a PNG or JPEG UPI QR image. If omitted, the test generates the dummy payment QR automatically. For a supplied image, the test reads its payee ID and amount from the QR and checks those values in the payment screen.

For local runs, create the ignored `appium-tests/.env` file with your TestGrid values:

```dotenv
TESTGRID_USER_TOKEN=your_testgrid_user_token
TESTGRID_SESSION_COOKIE=your_ci_session_cookie
TESTGRID_DEVICE_ID=your_testgrid_device_id
```

Then run from the repository root:

```sh
bash appium-tests/run-testgrid.sh
```

The test reads `TESTGRID_DEVICE_ID` directly from `appium-tests/.env`, uses it for image installation, then calls TestGrid's `GetAppiumCapabilities` API to obtain that device's Appium URL and UDID. It verifies the resulting session reports the requested device ID. The script loads the file, changes to the repository root, and runs the one TestGrid scenario. The `.env` file is ignored by Git; do not commit it. The APK must already exist at `TESTGRID_APK_PATH` (build it with `bash ./gradlew :app:assembleDebug` if needed).

## GitHub Actions

Add `TESTGRID_USER_TOKEN` and `TESTGRID_SESSION_COOKIE` as GitHub Actions repository secrets. Then run **TestGrid Appium** from the Actions tab using **Run workflow**, and enter the required device ID explicitly. The workflow writes that ID to `appium-tests/.env` before running the test; the Java test reads the device ID only from that file and fails if TestGrid reports that it assigned a different device. `image_path` can select an image checked into the repository, otherwise the test generates the dummy QR. Configure the same environment variables as CircleCI project secrets when adding CircleCI later.

Before opening an Appium session, the test generates a UPI QR payload for `bluebottle@tg` unless `TESTGRID_IMAGE_PATH` is set. It uploads the image to `/api/image-integration`, then POSTs the APK and image to `/api/device/install/image-injection` with resigning enabled. TestGrid's device capability API supplies the Appium endpoint and UDID for the selected device ID. The test also reports its final result through `tg:action` after the payment receipt assertions complete.

## Local emulator

Start an Android emulator and Appium 2 with the UiAutomator2 driver installed. From this directory, run:

```sh
APPIUM_SERVER_URL=http://127.0.0.1:4723 \
APPIUM_APP_PATH=app/build/outputs/apk/debug/app-debug.apk \
mvn test
```

Relative APK and image paths are resolved from the repository root. The local run does not require TestGrid credentials or a session cookie. It validates login and simulated payment, but uses the app's built-in demo merchant instead of testing camera image injection.
