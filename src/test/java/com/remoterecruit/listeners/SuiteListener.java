package com.remoterecruit.listeners;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.testng.ISuite;
import org.testng.ISuiteListener;
import org.testng.ITestListener;
import org.testng.ITestResult;

import com.remoterecruit.utils.DriverManager;

/** Saves a screenshot when a test fails and closes the browser when the suite ends. */
public class SuiteListener implements ITestListener, ISuiteListener {

	@Override
	public void onTestFailure(ITestResult result) {
		try {
			byte[] png = ((TakesScreenshot) DriverManager.driver).getScreenshotAs(OutputType.BYTES);
			Path folder = Files.createDirectories(Paths.get("target", "screenshots"));
			Files.write(folder.resolve(result.getName() + ".png"), png);
		} catch (Exception | LinkageError e) {
			// LinkageError: the browser never started
			System.out.println("No screenshot for " + result.getName() + ": " + e);
		}
	}

	@Override
	public void onFinish(ISuite suite) {
		try {
			DriverManager.driver.quit();
		} catch (Exception | LinkageError e) {
			System.out.println("Browser was not closed: " + e);
		}
	}
}
