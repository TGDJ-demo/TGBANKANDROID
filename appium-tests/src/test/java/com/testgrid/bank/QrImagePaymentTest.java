package com.testgrid.bank;

import io.appium.java_client.AppiumBy;
import io.appium.java_client.AppiumClientConfig;
import io.appium.java_client.android.AndroidDriver;
import org.apache.http.HttpEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.mime.MultipartEntityBuilder;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.DesiredCapabilities;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.SkipException;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.io.IOException;
import java.net.URLEncoder;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class QrImagePaymentTest {
  private static final String APP_PACKAGE = "com.testgrid.bank";
  private static final String APP_ACTIVITY = "com.testgrid.bank.MainActivity";
  private static final String APPIUM_URL_DEFAULT =
      "https://poc19.testgrid.io/quantumgrid/wd/hub";
  private static final String API_BASE_DEFAULT = "https://poc19.testgrid.io";
  private static final String QR_IMAGE_DEFAULT =
      "/Users/testgrid/Downloads/tgbank_qr_bluebottle.png";
  private static final int SESSION_CREATION_ATTEMPTS = 2;
  private static final long SESSION_RETRY_DELAY_MILLIS = 15_000L;

  private AndroidDriver driver;
  private WebDriverWait wait;
  private String apiBaseUrl;
  private String userToken;
  private String sessionCookie;
  private String appUrl;
  private Path qrImage;

  @BeforeClass
  public void setUp() throws Exception {
    List<String> missing = new ArrayList<>();
    userToken = requiredEnvironmentVariable("TESTGRID_USER_TOKEN", missing);
    sessionCookie = requiredEnvironmentVariable("TESTGRID_SESSION_COOKIE", missing);

    qrImage = configuredPath("TESTGRID_QR_IMAGE_PATH", Paths.get(QR_IMAGE_DEFAULT));

    if (!Files.isRegularFile(qrImage) || !Files.isReadable(qrImage)) {
      missing.add("TESTGRID_QR_IMAGE_PATH (readable QR image)");
    }
    if (!missing.isEmpty()) {
      throw new SkipException("Set required TestGrid test inputs: " + String.join(", ", missing));
    }

    String appiumUrl = environmentOrDefault("APPIUM_SERVER_URL", APPIUM_URL_DEFAULT);
    apiBaseUrl = environmentOrDefault("TESTGRID_API_BASE_URL", API_BASE_DEFAULT);
    String projectName = environmentOrDefault("TESTGRID_PROJECT_NAME", "DJAppGrid2026");
    appUrl = environmentOrDefault("TESTGRID_APP_URL", "");

    DesiredCapabilities capabilities = new DesiredCapabilities();
    capabilities.setCapability("platformName", "Android");
    capabilities.setCapability("tg:userToken", userToken);
    capabilities.setCapability("tg:projectName", projectName);
    capabilities.setCapability("tg:testName", "TGBankQrPayment-" + System.currentTimeMillis());
    capabilities.setCapability("tg:queue", true);
    capabilities.setCapability("tg:queueTimeout", 1800);
    capabilities.setCapability("tg:enableCameraInjection", true);
    capabilities.setCapability("appium:automationName", "UiAutomator2");
    capabilities.setCapability("appium:uiautomator2ServerLaunchTimeout", "90000");
    capabilities.setCapability("appium:appPackage", APP_PACKAGE);
    capabilities.setCapability("appium:appActivity", APP_ACTIVITY);
    if (!appUrl.isEmpty()) {
      capabilities.setCapability("appium:app", appUrl);
    }
    capabilities.setCapability("appium:autoGrantPermissions", true);
    capabilities.setCapability("appium:noReset", false);

    driver = createDriverWithAvailabilityRetry(appiumUrl, capabilities);
    wait = new WebDriverWait(driver, Duration.ofSeconds(60));

    String launchedPackage = driver.getCurrentPackage();
    if (!APP_PACKAGE.equals(launchedPackage)) {
      throw new IllegalStateException(
          "Wrong app package launched on TestGrid. Expected " + APP_PACKAGE
              + " but got " + launchedPackage
              + ". Rebuild/upload the current TGBank APK (or set TESTGRID_APP_URL to that APK).");
    }
  }

  private AndroidDriver createDriverWithAvailabilityRetry(
      String appiumUrl,
      DesiredCapabilities capabilities) throws Exception {
    AppiumClientConfig clientConfig = AppiumClientConfig.defaultConfig()
        .baseUrl(new URL(appiumUrl))
        .readTimeout(Duration.ofMinutes(11));

    for (int attempt = 1; attempt <= SESSION_CREATION_ATTEMPTS; attempt++) {
      long attemptStarted = System.nanoTime();
      try {
        return new AndroidDriver(clientConfig, capabilities);
      } catch (RuntimeException exception) {
        boolean failedImmediately =
            System.nanoTime() - attemptStarted < Duration.ofSeconds(30).toNanos();
        if (!isDeviceAvailabilityFailure(exception)
            || !failedImmediately
            || attempt == SESSION_CREATION_ATTEMPTS) {
          throw sessionCreationFailure(exception);
        }
        System.err.println(
            "TestGrid reported no free matching device; retrying session creation once.");
        Thread.sleep(SESSION_RETRY_DELAY_MILLIS);
      }
    }
    throw new IllegalStateException("TestGrid session creation ended without a driver.");
  }

  private static boolean isDeviceAvailabilityFailure(RuntimeException exception) {
    String message = exception.getMessage();
    return message != null && message.contains("device_availability_denied");
  }

  private IllegalStateException sessionCreationFailure(RuntimeException exception) {
    String message = exception.getMessage();
    if (message != null) {
      message = message.replace(userToken, "[REDACTED]")
          .replaceAll("(?i)(tg:userToken\\s*:\\s*)[^,}]+", "$1[REDACTED]");
      if (!appUrl.isEmpty()) {
        message = message.replace(appUrl, "[REDACTED]");
      }
    }
    String diagnosis = message != null && message.contains("device_availability_denied")
        ? " TestGrid did not allocate a free matching device after one retry. Check the device pool for an available Android 13+ device with camera injection support and the app installed."
        : "";
    return new IllegalStateException(
        "TestGrid Appium session creation failed: "
            + exception.getClass().getSimpleName()
            + diagnosis
            + (message == null ? "" : ": " + message));
  }

  @Test(timeOut = 900_000)
  public void scansInjectedQrAndCompletesPaymentWithTransactionId() throws Exception {
    WebElement usernameInput = wait.until(ExpectedConditions.visibilityOfElementLocated(
        AppiumBy.id("login_username_input")));
    usernameInput.click();
    usernameInput.clear();
    usernameInput.sendKeys("Sanjay G");
    assertEquals(
        usernameInput.getText().trim(),
        "Sanjay G",
        "Username field must contain Sanjay G before login.");

    WebElement pinInput = wait.until(ExpectedConditions.visibilityOfElementLocated(
        AppiumBy.id("login_pin_input")));
    pinInput.click();
    pinInput.clear();
    pinInput.sendKeys("1234");
    driver.hideKeyboard();
    wait.until(ExpectedConditions.elementToBeClickable(AppiumBy.id("login_submit_button"))).click();
    wait.until(ExpectedConditions.visibilityOfElementLocated(AppiumBy.id("home_screen_content")));
    assertEquals(driver.findElement(AppiumBy.id("home_user_name")).getText(), "Sanjay G");

    wait.until(ExpectedConditions.elementToBeClickable(AppiumBy.id("nav_payments"))).click();
    wait.until(ExpectedConditions.visibilityOfElementLocated(AppiumBy.id("upi_pay_id_tab")));
    wait.until(ExpectedConditions.elementToBeClickable(AppiumBy.id("upi_scan_pay_tab"))).click();
    wait.until(ExpectedConditions.visibilityOfElementLocated(AppiumBy.id("upi_scanner_card")));
    String imageId = uploadImageForInjection();
    wait.until(ExpectedConditions.elementToBeClickable(AppiumBy.id("upi_open_camera_button"))).click();
    wait.until(ExpectedConditions.visibilityOfElementLocated(AppiumBy.id("in_app_camera_scanner")));
    wait.until(ExpectedConditions.visibilityOfElementLocated(AppiumBy.id("camera_scanner_reticle")));
    assertTrue(
        driver.findElements(AppiumBy.id("camera_permission_button")).isEmpty(),
        "The real camera scanner is waiting for camera permission.");
    assertTrue(
        driver.findElements(AppiumBy.id("camera_retry_button")).isEmpty(),
        "The real camera scanner failed to initialize.");
    ((JavascriptExecutor) driver).executeScript(
        "tg:cameraInjection",
        Map.of("ImageId", imageId));

    try {
      wait.until(ExpectedConditions.visibilityOfElementLocated(
          AppiumBy.id("upi_payment_confirmation_control")));
    } catch (org.openqa.selenium.TimeoutException e) {
      throw new AssertionError(
          "QR image injection completed, but the app did not leave the camera and show UPI payment review. "
              + "The scanner must decode camera frames and return the QR payee/amount before payment.",
          e);
    }

    String scannedUpiId = driver.findElement(AppiumBy.id("upi_id_input")).getText().trim();
    assertTrue(scannedUpiId.contains("@"), "Scanned QR must populate a valid UPI payee ID.");
    String scannedAmount = driver.findElement(AppiumBy.id("upi_amount_input")).getText().trim();
    assertTrue(!scannedAmount.isEmpty(), "Scanned QR must include an amount for this payment journey.");
    assertTrue(Double.parseDouble(scannedAmount) > 0.0, "Scanned QR amount must be greater than zero.");

    swipeToPay();
    wait.until(ExpectedConditions.visibilityOfElementLocated(AppiumBy.id("payment_security_dialog")));
    for (String digit : new String[] {"1", "2", "3", "4"}) {
      wait.until(ExpectedConditions.elementToBeClickable(
          AppiumBy.id("keypad_btn_" + digit))).click();
    }

    wait.until(ExpectedConditions.visibilityOfElementLocated(AppiumBy.id("upi_success_card")));
    wait.until(ExpectedConditions.visibilityOfElementLocated(AppiumBy.id("upi_success_title")));
    assertEquals(driver.findElement(AppiumBy.id("upi_success_title")).getText(), "Payment Successful");
    wait.until(ExpectedConditions.visibilityOfElementLocated(AppiumBy.id("upi_success_checkmark")));
    assertEquals(driver.findElement(AppiumBy.id("upi_success_status")).getText(), "Completed (Simulated)");

    String transactionId = driver.findElement(AppiumBy.id("upi_success_tx_id")).getText().trim();
    assertFalse(transactionId.isEmpty(), "The successful payment receipt must include a transaction ID.");
    System.out.println("UPI payment succeeded. Transaction ID: " + transactionId);
  }

  private void swipeToPay() {
    WebElement track = wait.until(ExpectedConditions.visibilityOfElementLocated(
        AppiumBy.id("upi_payment_confirmation_track")));
    WebElement thumb = wait.until(ExpectedConditions.visibilityOfElementLocated(
        AppiumBy.id("upi_payment_confirmation_thumb")));
    Rectangle trackBounds = track.getRect();
    Rectangle thumbBounds = thumb.getRect();

    driver.executeScript("mobile: dragGesture", Map.of(
        "startX", thumbBounds.getX() + thumbBounds.getWidth() / 2,
        "startY", thumbBounds.getY() + thumbBounds.getHeight() / 2,
        "endX", trackBounds.getX() + trackBounds.getWidth() - thumbBounds.getWidth() / 2,
        "endY", thumbBounds.getY() + thumbBounds.getHeight() / 2));
  }

  private String uploadImageForInjection() throws IOException {
    String endpoint = apiBaseUrl.replaceAll("/+$", "")
        + "/api/image-integration?user_token="
        + URLEncoder.encode(userToken, StandardCharsets.UTF_8);
    HttpPost post = new HttpPost(endpoint);
    post.setHeader("Cookie", sessionCookie);

    HttpEntity multipart = MultipartEntityBuilder.create()
        .addBinaryBody(
            "image",
            qrImage.toFile(),
            ContentType.IMAGE_PNG,
            qrImage.getFileName().toString())
        .build();
    post.setEntity(multipart);

    try (CloseableHttpClient client = HttpClients.createDefault();
         CloseableHttpResponse response = client.execute(post)) {
      int statusCode = response.getStatusLine().getStatusCode();
      if (statusCode < 200 || statusCode >= 300) {
        throw new IOException("HTTP " + statusCode);
      }
      String responseBody = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
      if (!Pattern.compile("\"success\"\\s*:\\s*true").matcher(responseBody).find()) {
        throw new IOException("The response did not report success.");
      }
      Matcher imageIdMatcher = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"").matcher(responseBody);
      if (!imageIdMatcher.find()) {
        throw new IOException("The response did not contain an image ID.");
      }
      return imageIdMatcher.group(1);
    } catch (IOException exception) {
      throw new IOException(
          "TestGrid image-injection upload failed: " + exception.getMessage());
    }
  }

  private static String requiredEnvironmentVariable(String name, List<String> missing) {
    String value = System.getenv(name);
    if (value == null || value.trim().isEmpty()) {
      missing.add(name);
      return "";
    }
    return value.trim();
  }

  private static String environmentOrDefault(String name, String defaultValue) {
    String value = System.getenv(name);
    return value == null || value.trim().isEmpty() ? defaultValue : value.trim();
  }

  private static Path configuredPath(String environmentVariable, Path defaultPath) {
    String configured = System.getenv(environmentVariable);
    return configured == null || configured.trim().isEmpty()
        ? defaultPath.toAbsolutePath().normalize()
        : Paths.get(configured.trim()).toAbsolutePath().normalize();
  }

  @AfterClass(alwaysRun = true)
  public void tearDown() {
    if (driver != null) {
      driver.quit();
    }
  }
}
