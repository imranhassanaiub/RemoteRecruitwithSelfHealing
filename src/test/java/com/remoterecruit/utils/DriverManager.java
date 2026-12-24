package com.remoterecruit.utils;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;

import driver.SelfHealingDriver;

public class DriverManager {

	public static WebDriver driver = new SelfHealingDriver(new ChromeDriver());
	
	private DriverManager() {
	}
}
