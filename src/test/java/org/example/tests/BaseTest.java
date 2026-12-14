package org.example.tests;

import com.codeborne.selenide.Configuration;
import com.codeborne.selenide.Selenide;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;

import java.util.List;
import java.util.Map;

public abstract class BaseTest {

    @BeforeAll
    static void setup() {
        Configuration.baseUrl = "https://www.saucedemo.com";
        Configuration.browser = System.getProperty("selenide.browser", "chrome");
        Configuration.browserVersion = System.getProperty("selenide.browserVersion", "128.0");
        Configuration.browserSize = "1920x1080";
        Configuration.timeout = 30000;
        Configuration.headless = Boolean.parseBoolean(System.getProperty("selenide.headless", "false"));

        String remote = System.getProperty("selenide.remote");
        if (remote != null && !remote.isBlank()) {
            Configuration.remote = remote;
            Configuration.browserCapabilities.setCapability("selenoid:options", Map.of(
                    "enableVNC", true,
                    "enableVideo", false,
                    "name", "jenkins-" + System.getenv().getOrDefault("BUILD_NUMBER", "local")
            ));
        } else {
            Configuration.browserCapabilities.setCapability("goog:chromeOptions",
                    Map.of("args", List.of(
                            "--no-sandbox",
                            "--disable-dev-shm-usage",
                            "--disable-gpu",
                            "--ignore-certificate-errors",
                            "--allow-running-insecure-content"
                    )));
        }
    }

    @AfterEach
    void tearDown() {
        Selenide.clearBrowserCookies();
        Selenide.clearBrowserLocalStorage();
        Selenide.closeWebDriver();
    }
}