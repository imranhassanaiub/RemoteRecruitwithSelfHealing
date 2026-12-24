package driver;

import healer.OpenAIHealer;
import org.openqa.selenium.*;
import org.openqa.selenium.interactions.Interactive;
import org.openqa.selenium.interactions.Sequence;
import org.openqa.selenium.support.ui.WebDriverWait;
import utils.ConfigReader;
import utils.XPathUtils;

import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Drop-in WebDriver that repairs broken XPaths. Because it IS a WebDriver, both
 * driver.findElement(...) and WebDriverWait / ExpectedConditions go through healing.
 */
public class SelfHealingDriver
		implements WebDriver, JavascriptExecutor, TakesScreenshot, Interactive, WrapsDriver {

	private static final Duration FIND_TIMEOUT = Duration.ofSeconds(10);

	private final WebDriver driver;
	private final boolean healingEnabled;
	private final OpenAIHealer healer;

	/** Broken locator -> healed locator, so each broken XPath is sent to the AI only once. */
	private final Map<By, By> healedLocators = new HashMap<>();

	public SelfHealingDriver(WebDriver driver) {
		this.driver = driver;
		this.healingEnabled = ConfigReader.isHealingEnabled();
		this.healer = new OpenAIHealer(ConfigReader.getOpenAIKey());
	}

	@Override
	public WebElement findElement(By locator) {
		try {
			// Wait first: a slow page is not a broken locator
			return new WebDriverWait(driver, FIND_TIMEOUT).until(d -> findNow(locator));
		} catch (TimeoutException e) {
			NoSuchElementException notFound =
					new NoSuchElementException("Element not found: " + locator, e);

			if (!healingEnabled) {
				throw notFound;
			}
			// AI healing ONLY for XPath
			if (!locator.toString().startsWith("By.xpath:")) {
				System.out.println("Skipping AI healing (non-XPath): " + locator);
				throw notFound;
			}
			return heal(locator);
		}
	}

	/** The original locator always wins; a previously healed one is the fallback. */
	private WebElement findNow(By locator) {
		try {
			return driver.findElement(locator);
		} catch (NoSuchElementException e) {
			By healed = healedLocators.get(locator);
			if (healed == null) {
				throw e;
			}
			return driver.findElement(healed);
		}
	}

	private WebElement heal(By locator) {
		System.out.println("Broken XPath: " + locator);
		try {
			By healed = healer.heal(XPathUtils.extractXPath(locator), driver.getPageSource());

			List<WebElement> matches = driver.findElements(healed);
			if (matches.isEmpty()) {
				throw new NoSuchElementException("Healed XPath matches nothing: " + healed);
			}
			if (matches.size() > 1) {
				System.out.println("WARNING: healed XPath matches " + matches.size()
						+ " elements, using the first: " + healed);
			}

			healedLocators.put(locator, healed);
			System.out.println("Healed: " + locator + "  ->  " + healed);
			return matches.get(0);

		} catch (RuntimeException e) {
			// Print it: an enclosing WebDriverWait would otherwise hide the real reason
			System.out.println("Healing FAILED for " + locator + ": " + e.getMessage());
			// NoSuchElementException is what WebDriver callers and waits expect
			throw new NoSuchElementException(
					"Element not found and healing failed: " + locator, e);
		}
	}

	/** Not healed: an empty list is a valid result here. */
	@Override
	public List<WebElement> findElements(By locator) {
		return driver.findElements(locator);
	}

	// ---- plain delegation ----

	@Override
	public WebDriver getWrappedDriver() {
		return driver;
	}

	@Override
	public void get(String url) {
		driver.get(url);
	}

	@Override
	public String getCurrentUrl() {
		return driver.getCurrentUrl();
	}

	@Override
	public String getTitle() {
		return driver.getTitle();
	}

	@Override
	public String getPageSource() {
		return driver.getPageSource();
	}

	@Override
	public void close() {
		driver.close();
	}

	@Override
	public void quit() {
		driver.quit();
	}

	@Override
	public Set<String> getWindowHandles() {
		return driver.getWindowHandles();
	}

	@Override
	public String getWindowHandle() {
		return driver.getWindowHandle();
	}

	@Override
	public TargetLocator switchTo() {
		return driver.switchTo();
	}

	@Override
	public Navigation navigate() {
		return driver.navigate();
	}

	@Override
	public Options manage() {
		return driver.manage();
	}

	@Override
	public Object executeScript(String script, Object... args) {
		return ((JavascriptExecutor) driver).executeScript(script, args);
	}

	@Override
	public Object executeAsyncScript(String script, Object... args) {
		return ((JavascriptExecutor) driver).executeAsyncScript(script, args);
	}

	@Override
	public <X> X getScreenshotAs(OutputType<X> target) {
		return ((TakesScreenshot) driver).getScreenshotAs(target);
	}

	@Override
	public void perform(Collection<Sequence> actions) {
		((Interactive) driver).perform(actions);
	}

	@Override
	public void resetInputState() {
		((Interactive) driver).resetInputState();
	}
}
