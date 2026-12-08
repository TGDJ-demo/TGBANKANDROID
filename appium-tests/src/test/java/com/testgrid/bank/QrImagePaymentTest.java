package com.testgrid.bank;

import com.google.common.collect.ImmutableMap;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeWriter;
import io.appium.java_client.AppiumBy;
import io.appium.java_client.android.AndroidDriver;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.mime.MultipartEntityBuilder;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.DesiredCapabilities;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;

public class QrImagePaymentTest {
  private static final String APPIUM_URL_DEFAULT =
      "https://cotesterdemo.testgrid.io/quantumgrid/wd/hub";
  private static final String TESTGRID_API_BASE_DEFAULT = "https://cotesterdemo.testgrid.io";
  private static final String APP_PACKAGE = "com.testgrid.bank";
  private static final String TESTGRID_DEVICE_ID_DEFAULT = "23";
  private static final String QR_PAYLOAD =
      "upi://pay?pa=merchant@tg&pn=TG%20Demo%20Store&am=125.00&cu=USD";

  private AndroidDriver driver;
  private WebDriverWait wait;
  private boolean testGridExecution;
  private String testGridImageId;
  private String expectedPayeeId = "merchant@tg";
  private String expectedAmount = "125.00";

  @BeforeMethod
  public void setUp() throws Exception {
    String appiumUrl = environmentOrDefault("APPIUM_SERVER_URL", APPIUM_URL_DEFAULT);
    URL serverUrl = new URL(appiumUrl);
    testGridExecution = !isLoopbackHost(serverUrl.getHost());
    String testGridUserToken = "";
    String testGridSessionCookie = "";
    String testGridDeviceId = environmentOrDefault(
        "TESTGRID_DEVICE_ID",
        TESTGRID_DEVICE_ID_DEFAULT);

    if (testGridExecution) {
      testGridUserToken = requiredEnvironmentVariable("TESTGRID_USER_TOKEN");
      testGridSessionCookie = requiredEnvironmentVariable("TESTGRID_SESSION_COOKIE");
      String apiBase = environmentOrDefault("TESTGRID_API_BASE_URL", TESTGRID_API_BASE_DEFAULT)
          .replaceAll("/+$", "");
      Path apkPath = resolveProjectPath(environmentOrDefault(
          "TESTGRID_APK_PATH",
          defaultApkPath().toString()));
      String configuredImage = environmentOrDefault("TESTGRID_IMAGE_PATH", "");
      Path imagePath = configuredImage.isEmpty()
          ? null
          : resolveProjectPath(configuredImage);
      if (imagePath != null) {
        setExpectedPaymentFromImage(imagePath);
      }
      testGridImageId = installAppWithQrInjection(
          apiBase,
          testGridUserToken,
          testGridSessionCookie,
          testGridDeviceId,
          apkPath,
          imagePath);
      waitForImageInjection(apiBase, testGridUserToken, testGridDeviceId);
    }

    DesiredCapabilities capabilities = new DesiredCapabilities();
    capabilities.setCapability("platformName", "Android");
    capabilities.setCapability("appium:automationName", "UiAutomator2");
    capabilities.setCapability("appium:uiautomator2ServerLaunchTimeout", "90000");
    String appPackage = testGridExecution
        ? environmentOrDefault("TESTGRID_APP_PACKAGE", APP_PACKAGE)
        : APP_PACKAGE;
    String appActivity = testGridExecution
        ? environmentOrDefault("TESTGRID_APP_ACTIVITY", "com.testgrid.bank.MainActivity")
        : environmentOrDefault("APPIUM_APP_ACTIVITY", "com.testgrid.bank.MainActivity");
    capabilities.setCapability("appium:appPackage", appPackage);
    capabilities.setCapability(
        "appium:appActivity",
        appActivity);
    capabilities.setCapability("appium:autoGrantPermissions", true);
    capabilities.setCapability("appium:noReset", false);

    if (testGridExecution) {
      capabilities.setCapability("tg:userToken", testGridUserToken);
      capabilities.setCapability("tg:device_id", testGridDeviceId);
      capabilities.setCapability("tg:enableCameraInjection", "true");
      capabilities.setCapability("tg:projectName", "TGBank");
      capabilities.setCapability("tg:testName", "UPI QR payment");

      String deviceUdid = environmentOrDefault("TESTGRID_DEVICE_UDID", "");
      if (!deviceUdid.isEmpty()) {
        capabilities.setCapability("appium:udid", deviceUdid);
      }
    } else {
      Path appPath = resolveProjectPath(environmentOrDefault(
          "APPIUM_APP_PATH",
          defaultApkPath().toString()));
      if (!Files.isRegularFile(appPath)) {
        throw new IllegalStateException("Local APK does not exist: " + appPath);
      }
      capabilities.setCapability("appium:app", appPath.toString());

      String deviceUdid = environmentOrDefault("APPIUM_DEVICE_UDID", "");
      if (!deviceUdid.isEmpty()) {
        capabilities.setCapability("appium:udid", deviceUdid);
      }
    }

    driver = new AndroidDriver(serverUrl, capabilities);
    driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(5));
    wait = new WebDriverWait(driver, Duration.ofSeconds(60));
  }

  @Test(timeOut = 900_000)
  public void loginScanDummyQrAndCompleteSimulatedPayment() throws Exception {
    step("Log in with demo credentials", () -> {
      wait.until(ExpectedConditions.elementToBeClickable(
          testTag("login_quick_fill_button"))).click();
      wait.until(ExpectedConditions.elementToBeClickable(
          testTag("login_submit_button"))).click();

      wait.until(ExpectedConditions.visibilityOfElementLocated(
          testTag("home_screen_content")));
      assertEquals(driver.findElement(testTag("home_user_name")).getText(), "Sanjay G");
    });

    step("Open the UPI QR scanner", () -> {
      wait.until(ExpectedConditions.elementToBeClickable(
          testTag("nav_payments"))).click();
      wait.until(ExpectedConditions.elementToBeClickable(
          testTag("upi_scan_pay_tab"))).click();
      wait.until(ExpectedConditions.visibilityOfElementLocated(
          testTag("upi_scanner_card")));

      if (testGridExecution) {
        ((JavascriptExecutor) driver).executeScript(
            "tg:cameraInjection",
            ImmutableMap.of("ImageId", testGridImageId));
      }
      wait.until(ExpectedConditions.elementToBeClickable(
          testTag("upi_open_camera_button"))).click();
      grantCameraPermissionIfPrompted();
      wait.until(ExpectedConditions.visibilityOfElementLocated(
          testTag("in_app_camera_scanner")));
      if (testGridExecution) {
        wait.until(ExpectedConditions.visibilityOfElementLocated(
            testTag("camera_scanner_reticle")));
      } else {
        wait.until(ExpectedConditions.elementToBeClickable(
            testTag("scan_demo_merchant_1"))).click();
      }
    });

    step("Review the scanned merchant and amount", () -> {
      wait.until(ExpectedConditions.visibilityOfElementLocated(
          testTag("upi_payment_confirmation_control")));

      String payeeId = driver.findElement(testTag("upi_id_input")).getText().trim();
      assertEquals(payeeId, expectedPayeeId);
      String amount = driver.findElement(testTag("upi_amount_input")).getText().trim();
      assertEquals(amount, expectedAmount);
    });

    step("Authorize the simulated payment", () -> {
      swipeToPay();
      wait.until(ExpectedConditions.visibilityOfElementLocated(
          testTag("payment_security_dialog")));
      for (String digit : new String[] {"1", "2", "3", "4"}) {
        wait.until(ExpectedConditions.elementToBeClickable(
            testTag("keypad_btn_" + digit))).click();
      }

      wait.until(ExpectedConditions.visibilityOfElementLocated(
          testTag("upi_success_card")));
      assertEquals(
          driver.findElement(testTag("upi_success_title")).getText(),
          "Payment Successful");
      assertEquals(
          driver.findElement(testTag("upi_success_status")).getText(),
          "Completed (Simulated)");
      assertFalse(
          driver.findElement(testTag("upi_success_tx_id")).getText().trim().isEmpty(),
          "The receipt should include a transaction ID.");
    });
  }

  private void grantCameraPermissionIfPrompted() {
    By systemPermissionButton = AppiumBy.androidUIAutomator(
        "new UiSelector().text(\"While using the app\")");
    List<WebElement> systemPermissionButtons = driver.findElements(systemPermissionButton);
    if (!systemPermissionButtons.isEmpty()) {
      systemPermissionButtons.get(0).click();
      return;
    }

    List<WebElement> appPermissionButtons = driver.findElements(
        testTag("camera_permission_button"));
    if (!appPermissionButtons.isEmpty()) {
      appPermissionButtons.get(0).click();
      wait.until(ExpectedConditions.elementToBeClickable(systemPermissionButton)).click();
    }
  }

  private void step(String name, StepAction action) throws Exception {
    log("testStepName", name);
    log("pageLoadStart", name);
    try {
      action.run();
    } finally {
      log("pageLoadEnd", name);
    }
  }

  private void log(String key, String value) {
    if (testGridExecution) {
      ((JavascriptExecutor) driver).executeScript("tg:logs", ImmutableMap.of(key, value));
    }
  }

  private static boolean isLoopbackHost(String host) {
    return "localhost".equalsIgnoreCase(host)
        || "127.0.0.1".equals(host)
        || "::1".equals(host);
  }

  private static By testTag(String tag) {
    return AppiumBy.xpath("//*[@resource-id='" + tag + "']");
  }

  private void swipeToPay() {
    WebElement track = wait.until(ExpectedConditions.visibilityOfElementLocated(
        testTag("upi_payment_confirmation_track")));
    WebElement thumb = wait.until(ExpectedConditions.visibilityOfElementLocated(
        testTag("upi_payment_confirmation_thumb")));
    Rectangle trackBounds = track.getRect();
    Rectangle thumbBounds = thumb.getRect();

    driver.executeScript("mobile: dragGesture", Map.of(
        "startX", thumbBounds.getX() + thumbBounds.getWidth() / 2,
        "startY", thumbBounds.getY() + thumbBounds.getHeight() / 2,
        "endX", trackBounds.getX() + trackBounds.getWidth() - thumbBounds.getWidth() / 2,
        "endY", thumbBounds.getY() + thumbBounds.getHeight() / 2));
  }

  private String installAppWithQrInjection(
      String apiBase,
      String userToken,
      String sessionCookie,
      String deviceId,
      Path apkPath,
      Path configuredImagePath) throws Exception {
    if (!Files.isRegularFile(apkPath)) {
      throw new IllegalStateException("TestGrid APK does not exist: " + apkPath);
    }

    boolean generatedImage = configuredImagePath == null;
    Path imagePath = generatedImage
        ? Files.createTempFile("tgbank-dummy-upi-", ".png")
        : configuredImagePath;

    try {
      if (generatedImage) {
        MatrixToImageWriter.writeToPath(
            new QRCodeWriter().encode(QR_PAYLOAD, BarcodeFormat.QR_CODE, 600, 600),
            "PNG",
            imagePath);
      } else if (!Files.isRegularFile(imagePath)) {
        throw new IllegalStateException("TestGrid QR image does not exist: " + imagePath);
      }

      String imageId = uploadCameraInjectionImage(apiBase, userToken, sessionCookie, imagePath);
      String endpoint = apiBase + "/api/device/install/image-injection";
      HttpPost post = new HttpPost(endpoint);
      post.setEntity(MultipartEntityBuilder.create()
          .addTextBody("user_token", userToken)
          .addTextBody("device_id", deviceId)
          .addTextBody("resign", "true")
          .addBinaryBody(
              "apk_ipa_file",
              apkPath.toFile(),
              ContentType.APPLICATION_OCTET_STREAM,
              apkPath.getFileName().toString())
          .addBinaryBody(
              "image",
              imagePath.toFile(),
              imageContentType(imagePath),
              imagePath.getFileName().toString())
          .build());

      try (CloseableHttpClient client = HttpClients.createDefault();
           CloseableHttpResponse response = client.execute(post)) {
        int statusCode = response.getStatusLine().getStatusCode();
        String responseBody = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
        if (statusCode < 200 || statusCode >= 300
            || !isApiSuccess(responseBody)) {
          throw new IOException(
              "TestGrid image-injection install failed (HTTP " + statusCode + "): " + responseBody);
        }
      }
      return imageId;
    } finally {
      if (generatedImage) {
        Files.deleteIfExists(imagePath);
      }
    }
  }

  private String uploadCameraInjectionImage(
      String apiBase,
      String userToken,
      String sessionCookie,
      Path imagePath) throws IOException {
    String endpoint = apiBase + "/api/image-integration?user_token="
        + URLEncoder.encode(userToken, StandardCharsets.UTF_8);
    HttpPost post = new HttpPost(endpoint);
    String cookieHeader = sessionCookie.startsWith("ci_session=")
        ? sessionCookie
        : "ci_session=" + sessionCookie;
    post.setHeader("Cookie", cookieHeader);
    post.setEntity(MultipartEntityBuilder.create()
        .addBinaryBody(
            "image",
            imagePath.toFile(),
            imageContentType(imagePath),
            imagePath.getFileName().toString())
        .build());

    try (CloseableHttpClient client = HttpClients.createDefault();
         CloseableHttpResponse response = client.execute(post)) {
      int statusCode = response.getStatusLine().getStatusCode();
      String responseBody = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
      Matcher imageIdMatcher = Pattern.compile("\"id\"\\s*:\\s*\"?([^\",}\\s]+)\"?")
          .matcher(responseBody);
      if (statusCode < 200 || statusCode >= 300
          || !isApiSuccess(responseBody)
          || !imageIdMatcher.find()) {
        throw new IOException(
            "TestGrid camera image upload failed (HTTP " + statusCode + "): " + responseBody);
      }
      return imageIdMatcher.group(1);
    }
  }

  private static boolean isApiSuccess(String responseBody) {
    return Pattern.compile("\"(?:success|status)\"\\s*:\\s*true")
        .matcher(responseBody)
        .find();
  }

  private static ContentType imageContentType(Path imagePath) {
    String filename = imagePath.getFileName().toString().toLowerCase(Locale.ROOT);
    if (filename.endsWith(".png")) {
      return ContentType.IMAGE_PNG;
    }
    if (filename.endsWith(".jpg") || filename.endsWith(".jpeg")) {
      return ContentType.create("image/jpeg");
    }
    throw new IllegalArgumentException(
        "TESTGRID_IMAGE_PATH must point to a PNG or JPEG image: " + imagePath);
  }

  private void setExpectedPaymentFromImage(Path imagePath) throws IOException {
    if (!Files.isRegularFile(imagePath)) {
      throw new IllegalStateException("TestGrid QR image does not exist: " + imagePath);
    }

    BufferedImage image = ImageIO.read(imagePath.toFile());
    if (image == null) {
      throw new IOException("Unable to read QR image: " + imagePath);
    }

    String payload;
    try {
      payload = new MultiFormatReader()
          .decode(new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image))))
          .getText();
    } catch (NotFoundException exception) {
      throw new IOException("No QR code was found in the configured image: " + imagePath, exception);
    }

    URI uri = URI.create(payload);
    if (!"upi".equalsIgnoreCase(uri.getScheme()) || !"pay".equalsIgnoreCase(uri.getHost())) {
      throw new IOException("Configured QR image does not contain a UPI payment URI.");
    }

    expectedPayeeId = upiParameter(uri, "pa");
    String rawAmount = upiParameter(uri, "am");
    double amount;
    try {
      amount = Double.parseDouble(rawAmount);
    } catch (NumberFormatException exception) {
      throw new IOException("Configured UPI QR amount is not numeric.", exception);
    }
    if (!Double.isFinite(amount) || amount <= 0.0) {
      throw new IOException("Configured UPI QR amount must be greater than zero.");
    }
    expectedAmount = String.format(Locale.US, "%.2f", amount);
  }

  private static String upiParameter(URI uri, String name) throws IOException {
    String query = uri.getRawQuery();
    if (query != null) {
      for (String pair : query.split("&")) {
        String[] parts = pair.split("=", 2);
        if (parts.length == 2
            && URLDecoder.decode(parts[0], StandardCharsets.UTF_8).equals(name)) {
          String value = URLDecoder.decode(parts[1], StandardCharsets.UTF_8).trim();
          if (!value.isEmpty()) {
            return value;
          }
        }
      }
    }
    throw new IOException("Configured UPI QR is missing required parameter: " + name);
  }

  private void waitForImageInjection(
      String apiBase,
      String userToken,
      String deviceId) throws IOException, InterruptedException {
    long minimumWaitUntil = System.nanoTime() + Duration.ofSeconds(15).toNanos();
    long deadline = System.nanoTime() + Duration.ofMinutes(5).toNanos();
    int consecutiveIdleChecks = 0;

    while (System.nanoTime() < deadline) {
      String device = getTestGridDevice(apiBase, userToken, deviceId);
      boolean busy = readStatusFlag(device, "is_busy")
          || readStatusFlag(device, "is_preparing");
      if (busy) {
        consecutiveIdleChecks = 0;
      } else if (System.nanoTime() >= minimumWaitUntil && ++consecutiveIdleChecks >= 3) {
        return;
      }

      Thread.sleep(2_000);
    }

    throw new IOException(
        "Timed out waiting for TestGrid image injection to finish on device " + deviceId + ".");
  }

  private String getTestGridDevice(
      String apiBase,
      String userToken,
      String deviceId) throws IOException {
    HttpPost post = new HttpPost(apiBase + "/api/get-user-devices");
    post.setEntity(MultipartEntityBuilder.create()
        .addTextBody("user_token", userToken)
        .build());

    try (CloseableHttpClient client = HttpClients.createDefault();
         CloseableHttpResponse response = client.execute(post)) {
      int statusCode = response.getStatusLine().getStatusCode();
      String responseBody = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
      if (statusCode < 200 || statusCode >= 300) {
        throw new IOException("TestGrid device status request failed (HTTP " + statusCode + ").");
      }

      String deviceIdField = "\"device_id\"";
      int deviceIdIndex = responseBody.indexOf(deviceIdField);
      while (deviceIdIndex >= 0) {
        int fieldValueStart = responseBody.indexOf(':', deviceIdIndex + deviceIdField.length()) + 1;
        int nextDeviceIdIndex = responseBody.indexOf(deviceIdField, fieldValueStart);
        String deviceRecord = responseBody.substring(
            deviceIdIndex,
            nextDeviceIdIndex < 0 ? responseBody.length() : nextDeviceIdIndex);
        if (Pattern.compile(
                "\"device_id\"\\s*:\\s*\"" + Pattern.quote(deviceId) + "\"")
            .matcher(deviceRecord)
            .find()) {
          return deviceRecord;
        }
        deviceIdIndex = nextDeviceIdIndex;
      }

      throw new IOException("TestGrid did not return device " + deviceId + ".");
    }
  }

  private static boolean readStatusFlag(String deviceRecord, String field) throws IOException {
    Matcher matcher = Pattern.compile(
            "\"" + Pattern.quote(field) + "\"\\s*:\\s*(?:\"([^\"]+)\"|([0-9]+)|(true|false))")
        .matcher(deviceRecord);
    if (!matcher.find()) {
      throw new IOException("TestGrid device status is missing " + field + ".");
    }

    String value = matcher.group(1) != null
        ? matcher.group(1)
        : matcher.group(2) != null ? matcher.group(2) : matcher.group(3);
    return "1".equals(value) || "true".equalsIgnoreCase(value);
  }

  private static String requiredEnvironmentVariable(String name) {
    String value = System.getenv(name);
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalStateException("Set the required environment variable " + name + ".");
    }
    return value.trim();
  }

  private static String environmentOrDefault(String name, String defaultValue) {
    String value = System.getenv(name);
    return value == null || value.trim().isEmpty() ? defaultValue : value.trim();
  }

  private static Path defaultApkPath() {
    return projectRoot().resolve(
        Paths.get("app", "build", "outputs", "apk", "debug", "app-debug.apk"));
  }

  private static Path resolveProjectPath(String configuredPath) {
    Path path = Paths.get(configuredPath);
    return (path.isAbsolute() ? path : projectRoot().resolve(path)).normalize();
  }

  private static Path projectRoot() {
    Path workingDirectory = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
    if (Files.isDirectory(workingDirectory.resolve("app"))) {
      return workingDirectory;
    }
    Path parent = workingDirectory.getParent();
    if (parent != null && Files.isDirectory(parent.resolve("app"))) {
      return parent;
    }
    return workingDirectory;
  }

  @AfterMethod(alwaysRun = true)
  public void tearDown() {
    if (driver != null) {
      try {
        driver.quit();
      } finally {
        driver = null;
      }
    }
  }

  @FunctionalInterface
  private interface StepAction {
    void run() throws Exception;
  }
}
