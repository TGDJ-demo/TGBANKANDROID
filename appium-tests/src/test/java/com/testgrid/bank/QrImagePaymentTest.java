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
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.TimeoutException;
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
  private static final String QR_PAYLOAD =
      "upi://pay?pa=bluebottle@tg&pn=TG%20Demo%20Store&am=125.00&cu=USD";


  private AndroidDriver driver;
  private WebDriverWait wait;
  private boolean testGridExecution;
  private String testGridImageId;
  private String expectedPayeeId = "bluebottle@tg";
  private String expectedAmount = "125.00";


  @BeforeMethod
  public void setUp() throws Exception {
    System.out.println("[TestGrid] QrImagePaymentTest v3 (install-time image injection, no tg:cameraInjection)");
    String appiumUrl = environmentOrDefault("APPIUM_SERVER_URL", APPIUM_URL_DEFAULT);
    URL serverUrl = new URL(appiumUrl);
    testGridExecution = !isLoopbackHost(serverUrl.getHost());
    String testGridUserToken = "";
    String testGridSessionCookie = "";
    String testGridDeviceId = "";
    String testGridDeviceUdid = "";
    String apiBase = environmentOrDefault("TESTGRID_API_BASE_URL", TESTGRID_API_BASE_DEFAULT)
        .replaceAll("/+$", "");


    if (testGridExecution) {
      testGridUserToken = requiredEnvironmentVariable("TESTGRID_USER_TOKEN");
      testGridDeviceId = requiredDotEnvValue("TESTGRID_DEVICE_ID");
      System.out.println("[TestGrid] Pinning install and Appium session to device ID "
          + testGridDeviceId + " from appium-tests/.env.");
      TestGridDeviceDetails deviceDetails = getTestGridDeviceDetails(
          apiBase, testGridUserToken, testGridDeviceId);
      serverUrl = new URL(deviceDetails.appiumUrl);
      testGridDeviceUdid = deviceDetails.udid;
      System.out.println("[TestGrid] Using the device-specific Appium endpoint for device "
          + testGridDeviceId + ".");
      // Optional: the working upload flow only needs the user token.
      testGridSessionCookie = environmentOrDefault("TESTGRID_SESSION_COOKIE", "");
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
      waitForImageInjection();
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
    // On TestGrid, keep the app exactly as install/image-injection left it.
    // noReset=false makes Appium clear the app's data, which can wipe the injected image.
    capabilities.setCapability("appium:noReset", testGridExecution);


    if (testGridExecution) {
      capabilities.setCapability("tg:userToken", testGridUserToken);
      capabilities.setCapability("tg:device_id", testGridDeviceId);
      capabilities.setCapability("tg:projectName", "TGBank");
      capabilities.setCapability("tg:testName", "UPI QR payment");
      if (!testGridDeviceUdid.isEmpty()) {
        capabilities.setCapability("appium:udid", testGridDeviceUdid);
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

    if (testGridExecution) {
      Object sessionDeviceId = driver.getCapabilities().getCapability("tg:device_id");
      if (sessionDeviceId != null
          && !testGridDeviceId.equals(String.valueOf(sessionDeviceId).trim())) {
        throw new IllegalStateException(
            "TestGrid assigned device ID " + sessionDeviceId
                + " instead of the pinned TESTGRID_DEVICE_ID " + testGridDeviceId
                + ". Check the device ID in appium-tests/.env and TestGrid account access.");
      }
      System.out.println("[TestGrid] Session device ID reported by TestGrid: "
          + (sessionDeviceId == null ? "not returned" : sessionDeviceId));
      verifyLaunchedPackage(appPackage);
      // Like the working TestGridImageInjection flow, the image is already installed by
      // /api/device/install/image-injection, so tg:cameraInjection is NOT called.
    }
  }

  private void verifyLaunchedPackage(String expectedPackage) {
    String launchedPackage = driver.getCurrentPackage();
    if (!expectedPackage.equals(launchedPackage)) {
      System.out.println("[TestGrid] Expected app is not foreground; activating " + expectedPackage
          + " from " + launchedPackage + ".");
      driver.activateApp(expectedPackage);
      try {
        wait.until(ignored -> expectedPackage.equals(driver.getCurrentPackage()));
      } catch (TimeoutException exception) {
        launchedPackage = driver.getCurrentPackage();
        throw new IllegalStateException(
            "The session remained on " + launchedPackage + " after activating " + expectedPackage
                + ". Verify TESTGRID_APP_PACKAGE and TESTGRID_APP_ACTIVITY match the uploaded APK.",
            exception);
      }
      launchedPackage = driver.getCurrentPackage();
    }

    System.out.println("[TestGrid] Session launched package: " + launchedPackage
        + " (expected " + expectedPackage + ")");
    if (launchedPackage != null && !launchedPackage.equals(expectedPackage)) {
      throw new IllegalStateException(
          "The session launched " + launchedPackage + " but the image-injection build was "
              + "installed for " + expectedPackage + ". Set TESTGRID_APP_PACKAGE and "
              + "TESTGRID_APP_ACTIVITY to the applicationId/activity of the APK you upload.");
    }
  }



  @Test(timeOut = 900_000)
  public void loginScanDummyQrAndCompleteSimulatedPayment() throws Throwable {
    log("testcaseName", "UPI QR payment");
    try {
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


        wait.until(ExpectedConditions.elementToBeClickable(
            testTag("upi_open_camera_button"))).click();
        grantCameraPermissionIfPrompted();
        if (testGridExecution) {
          waitForPayeeId();
        } else {
          wait.until(ExpectedConditions.visibilityOfElementLocated(
              testTag("in_app_camera_scanner")));
          wait.until(ExpectedConditions.elementToBeClickable(
              testTag("scan_demo_merchant_1"))).click();
          expectedPayeeId = "merchant@tg";
        }
      });


      step("Review the scanned merchant and amount", () -> {
        waitForPayeeId();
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
    } catch (Throwable failure) {
      try {
        reportTestGridResult("failed", "UPI QR payment failed; see the Appium error log.");
      } catch (RuntimeException reportingFailure) {
        failure.addSuppressed(reportingFailure);
      }
      throw failure;
    }

    reportTestGridResult("passed", "UPI QR payment completed and receipt was verified.");
  }

  private void reportTestGridResult(String status, String reason) {
    if (testGridExecution) {
      ((JavascriptExecutor) driver).executeScript(
          "tg:action",
          "{\"status\":\"" + status + "\",\"case\":\"" + reason + "\"}");
    }
  }

  private void waitForPayeeId() {
    By payeeIdField = testTag("upi_id_input");
    wait.until(ExpectedConditions.visibilityOfElementLocated(payeeIdField));
    wait.until(driver -> expectedPayeeId.equals(
        driver.findElement(payeeIdField).getText().trim()));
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
    By trackLocator = testTag("upi_payment_confirmation_track");
    Dimension screen = driver.manage().window().getSize();
    for (int attempt = 0; attempt < 4; attempt++) {
      List<WebElement> tracks = driver.findElements(trackLocator);
      if (!tracks.isEmpty() && isWithinScreen(tracks.get(0), screen)) {
        break;
      }
      driver.executeScript("mobile: swipeGesture", ImmutableMap.of(
          "left", screen.getWidth() / 10,
          "top", screen.getHeight() / 4,
          "width", screen.getWidth() * 8 / 10,
          "height", screen.getHeight() / 2,
          "direction", "up",
          "percent", 0.75));
    }

    WebElement track = wait.until(ExpectedConditions.visibilityOfElementLocated(trackLocator));
    if (!isWithinScreen(track, screen)) {
      throw new IllegalStateException("Payment slider did not scroll into the visible screen area.");
    }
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

  private static boolean isWithinScreen(WebElement element, Dimension screen) {
    Rectangle bounds = element.getRect();
    return bounds.getX() >= 0
        && bounds.getY() >= 0
        && bounds.getX() + bounds.getWidth() <= screen.getWidth()
        && bounds.getY() + bounds.getHeight() <= screen.getHeight();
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
    // Same request as the working TestGridImageInjection.uploadImage():
    // user_token as a form field, no session cookie required.
    HttpPost post = new HttpPost(apiBase + "/api/image-integration");
    if (!sessionCookie.isEmpty()) {
      post.setHeader("Cookie", sessionCookie.startsWith("ci_session=")
          ? sessionCookie
          : "ci_session=" + sessionCookie);
    }
    post.setEntity(MultipartEntityBuilder.create()
        .addTextBody("user_token", userToken)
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
      System.out.println("[TestGrid] Image upload response (HTTP " + statusCode + "): "
          + responseBody);
      Matcher imageIdMatcher = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"")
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

  private TestGridDeviceDetails getTestGridDeviceDetails(
      String apiBase,
      String userToken,
      String deviceId) throws IOException {
    HttpPost post = new HttpPost(apiBase + "/devicecloud/api/GetAppiumCapabilities");
    post.setEntity(MultipartEntityBuilder.create()
        .addTextBody("user_token", userToken)
        .addTextBody("device_id", deviceId)
        .build());

    try (CloseableHttpClient client = HttpClients.createDefault();
         CloseableHttpResponse response = client.execute(post)) {
      int statusCode = response.getStatusLine().getStatusCode();
      String responseBody = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
      String responseDeviceId = jsonStringField(responseBody, "device_id");
      String appiumUrl = jsonStringField(responseBody, "appiumURL", "appium_url");
      String udid = jsonStringField(responseBody, "udid", "UDID");
      if (statusCode < 200 || statusCode >= 300
          || responseDeviceId == null
          || !deviceId.equals(responseDeviceId)
          || appiumUrl == null
          || udid == null) {
        throw new IOException("Could not resolve TestGrid Appium details for device " + deviceId
            + " (HTTP " + statusCode + "). Response: " + responseBody);
      }
      return new TestGridDeviceDetails(appiumUrl, udid);
    }
  }

  private static String jsonStringField(String json, String... fieldNames) {
    for (String fieldName : fieldNames) {
      Matcher matcher = Pattern.compile(
              "\"" + Pattern.quote(fieldName) + "\"\\s*:\\s*\"([^\"]+)\"")
          .matcher(json);
      if (matcher.find()) {
        return matcher.group(1).replace("\\/", "/");
      }
    }
    return null;
  }

  private static final class TestGridDeviceDetails {
    private final String appiumUrl;
    private final String udid;

    private TestGridDeviceDetails(String appiumUrl, String udid) {
      this.appiumUrl = appiumUrl;
      this.udid = udid;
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


  private void waitForImageInjection() throws InterruptedException {
    System.out.println("[TestGrid] Waiting 15 seconds for QR image injection to settle.");
    Thread.sleep(Duration.ofSeconds(15).toMillis());
  }
  private static String requiredEnvironmentVariable(String name) {
    String value = System.getenv(name);
    if (value == null || value.trim().isEmpty()) {
      throw new IllegalStateException("Set the required environment variable " + name + ".");
    }
    return value.trim();
  }


  private static String requiredDotEnvValue(String name) {
    Path envFile = projectRoot().resolve(Paths.get("appium-tests", ".env"));
    if (!Files.isRegularFile(envFile)) {
      throw new IllegalStateException("Set " + name + " in " + envFile + ".");
    }

    try {
      for (String line : Files.readAllLines(envFile, StandardCharsets.UTF_8)) {
        String assignment = line.trim();
        if (assignment.isEmpty() || assignment.startsWith("#")) {
          continue;
        }
        if (assignment.startsWith("export ")) {
          assignment = assignment.substring("export ".length()).trim();
        }

        int separator = assignment.indexOf('=');
        if (separator < 1 || !name.equals(assignment.substring(0, separator).trim())) {
          continue;
        }

        String value = assignment.substring(separator + 1).trim();
        if (value.length() >= 2) {
          char quote = value.charAt(0);
          if ((quote == '"' || quote == '\'') && value.charAt(value.length() - 1) == quote) {
            value = value.substring(1, value.length() - 1);
          }
        }
        if (!value.isEmpty()) {
          return value;
        }
        break;
      }
    } catch (IOException exception) {
      throw new IllegalStateException("Unable to read " + envFile, exception);
    }

    throw new IllegalStateException("Add a non-empty " + name + "=... entry to " + envFile + ".");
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
