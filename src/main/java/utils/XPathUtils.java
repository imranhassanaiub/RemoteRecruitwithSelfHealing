package utils;

import org.openqa.selenium.By;

public class XPathUtils {

    public static String extractXPath(By locator) {

        String value = locator.toString();

        if (!value.startsWith("By.xpath:")) {
            throw new IllegalArgumentException(
                    "AI healing supports XPath only");
        }

        return value.replace("By.xpath: ", "").trim();
    }

    public static String sanitizeXPath(String aiResponse) {

        if (aiResponse == null || aiResponse.trim().isEmpty()) {
            throw new RuntimeException("AI returned empty XPath");
        }

        // Models often add ```xpath fences, quotes, or an "XPath:" prefix
        for (String line : aiResponse.split("\\R")) {

            String xpath = line.replace("`", "").trim();
            xpath = xpath.replaceFirst("(?i)^xpath\\s*[=:]\\s*", "");

            if (xpath.length() > 1
                    && (xpath.startsWith("\"") && xpath.endsWith("\"")
                    || xpath.startsWith("'") && xpath.endsWith("'"))) {
                xpath = xpath.substring(1, xpath.length() - 1).trim();
            }

            if (xpath.startsWith("/") || xpath.startsWith("(/")) {
                return xpath;
            }
        }

        throw new RuntimeException("Invalid XPath returned by AI: " + aiResponse);
    }
}


