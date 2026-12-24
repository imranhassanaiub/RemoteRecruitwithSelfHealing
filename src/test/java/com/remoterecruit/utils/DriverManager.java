package com.remoterecruit.utils;

import java.net.MalformedURLException;
import java.net.URI;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.remote.RemoteWebDriver;

import driver.SelfHealingDriver;
import utils.Env;

public class DriverManager {

	public static WebDriver driver = new SelfHealingDriver(createDriver());

	private DriverManager() {
	}

	/** In Docker, SELENIUM_REMOTE_URL points at the Chrome container. Without it, Chrome opens on this PC. */
	private static WebDriver createDriver() {
		String remoteUrl = Env.get("SELENIUM_REMOTE_URL", "");
		if (remoteUrl.isEmpty()) {
			return new ChromeDriver();
		}
		ChromeOptions options = new ChromeOptions();
		options.addArguments("--window-size=1920,1080");
		try {
			return new RemoteWebDriver(URI.create(remoteUrl).toURL(), options);
		} catch (MalformedURLException e) {
			throw new IllegalStateException("Invalid SELENIUM_REMOTE_URL: " + remoteUrl, e);
		}
	}
}
