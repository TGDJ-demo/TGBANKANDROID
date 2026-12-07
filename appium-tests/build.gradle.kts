plugins {
  java
}

java {
  sourceCompatibility = JavaVersion.VERSION_11
  targetCompatibility = JavaVersion.VERSION_11
}

dependencies {
  testImplementation("io.appium:java-client:9.5.0")
  testImplementation("org.testng:testng:7.11.0")
  testImplementation("org.apache.httpcomponents:httpclient:4.5.14")
  testImplementation("org.apache.httpcomponents:httpmime:4.5.14")
}

tasks.test {
  useTestNG()
}
