package org.example.tests;

import com.codeborne.selenide.Configuration;
import com.codeborne.selenide.Selenide;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.openqa.selenium.chrome.ChromeOptions;

import java.util.HashMap;
import java.util.Map;

public abstract class BaseTest {

    @BeforeAll
    static void setup() {
        Configuration.baseUrl = System.getProperty("selenide.baseUrl", "https://www.saucedemo.com");
        Configuration.browser = System.getProperty("selenide.browser", "chrome");
        Configuration.browserVersion = System.getProperty("selenide.browserVersion", "128.0");
        Configuration.browserSize = "1920x1080";
        Configuration.timeout = 10_000;
        Configuration.headless = Boolean.parseBoolean(System.getProperty("selenide.headless", "false"));

        ChromeOptions options = new ChromeOptions();
        options.addArguments("--no-sandbox", "--disable-dev-shm-usage", "--disable-gpu");

        Map<String, Object> prefs = new HashMap<>();
        prefs.put("credentials_enable_service", false);
        prefs.put("profile.password_manager_enabled", false);
        prefs.put("profile.password_manager_leak_detection", false);
        options.setExperimentalOption("prefs", prefs);

        String remote = System.getProperty("selenide.remote");
        if (remote != null && !remote.isBlank()) {
            Configuration.remote = remote;
            options.setCapability("selenoid:options", Map.of(
                    "enableVNC", true,
                    "enableVideo", false,
                    "name", "jenkins-" + System.getenv().getOrDefault("BUILD_NUMBER", "local")
            ));
        }

        Configuration.browserCapabilities = options;
    }

    @AfterEach
    void tearDown() {
        Selenide.closeWebDriver();
    }
}