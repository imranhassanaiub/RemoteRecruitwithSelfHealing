package healer;

import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.openqa.selenium.By;
import utils.ConfigReader;
import utils.XPathUtils;

import java.util.concurrent.TimeUnit;

/** Works with any OpenAI-compatible provider (Groq, OpenAI, ...); see config.properties. */
public class OpenAIHealer {

    private static final int MAX_RATE_LIMIT_WAIT_SECONDS = 65;

    private final OkHttpClient client;
    private final String apiKey;

    public OpenAIHealer(String apiKey) {
        this.apiKey = apiKey;

        this.client = new OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build();
    }

    public By heal(String brokenXpath, String pageSource) {

        if (apiKey == null || apiKey.isEmpty()) {
            throw new IllegalStateException("No AI key. Set the "
                    + ConfigReader.getAiKeyEnv() + " environment variable.");
        }

        String dom = cleanDom(pageSource, ConfigReader.getAiMaxHtmlChars());

        JSONObject body = new JSONObject();
        body.put("model", ConfigReader.getAiModel());
        // No "temperature": gpt-5 models reject any non-default value with HTTP 400

        JSONArray messages = new JSONArray();

        messages.put(new JSONObject()
                .put("role", "system")
                .put("content",
                        "You are a senior Selenium automation expert. " +
                        "Return ONLY a valid XPath. No explanation."));

        messages.put(new JSONObject()
                .put("role", "user")
                .put("content", buildPrompt(brokenXpath, dom)));

        body.put("messages", messages);

        Request request = new Request.Builder()
                .url(ConfigReader.getAiUrl())
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(
                        body.toString(),
                        MediaType.parse("application/json")))
                .build();

        try {
            String raw =
                    new JSONObject(send(request))
                            .getJSONArray("choices")
                            .getJSONObject(0)
                            .getJSONObject("message")
                            .getString("content");

            String xpath = XPathUtils.sanitizeXPath(raw);

            return By.xpath(xpath);

        } catch (Exception e) {
            throw new RuntimeException("AI healing failed: " + e.getMessage(), e);
        }
    }

    /** Sends the request; if rate limited, waits as long as the provider asks and retries once. */
    private String send(Request request) throws Exception {

        for (int attempt = 1; ; attempt++) {

            long waitSeconds;

            try (Response response = client.newCall(request).execute()) {

                String text = response.body().string();
                if (response.isSuccessful()) {
                    return text;
                }

                waitSeconds = retryAfterSeconds(response.header("retry-after"));
                if (response.code() != 429 || attempt > 1
                        || waitSeconds > MAX_RATE_LIMIT_WAIT_SECONDS) {
                    throw new RuntimeException("AI provider error: HTTP "
                            + response.code() + " " + text);
                }
            }

            System.out.println("AI rate limit reached, retrying in " + waitSeconds + "s");
            Thread.sleep(waitSeconds * 1000);
        }
    }

    private static long retryAfterSeconds(String header) {
        try {
            return (long) Math.ceil(Double.parseDouble(header)) + 1;
        } catch (RuntimeException e) { // header missing or not a number
            return 30;
        }
    }

    /** Drops everything useless for locating elements, so the real markup fits in the prompt. */
    static String cleanDom(String pageSource, int maxChars) {

        Document doc = Jsoup.parse(pageSource);
        doc.outputSettings().prettyPrint(false);
        doc.select("script, style, noscript, link, meta, svg, template").remove();

        for (Element el : doc.select("[style], [src], [srcset]")) {
            el.removeAttr("style").removeAttr("src").removeAttr("srcset");
        }
        // Never send typed values (emails, passwords) to the AI
        for (Element el : doc.select("input:not([type=submit]):not([type=button])")) {
            el.removeAttr("value");
        }
        doc.select("textarea").empty();

        String dom = doc.body().outerHtml();
        if (dom.length() > maxChars) {
            // CSS classes are usually the bulk of the markup and the least stable locator
            doc.select("[class]").removeAttr("class");
            dom = doc.body().outerHtml();
        }
        if (dom.length() > maxChars) {
            System.out.println("WARNING: page too large, HTML sent to AI was truncated");
            dom = dom.substring(0, maxChars);
        }
        return dom;
    }

    private String buildPrompt(String brokenXpath, String dom) {

        StringBuilder sb = new StringBuilder();

        sb.append("Broken XPath:\n")
          .append(brokenXpath)
          .append("\n\nHTML Page Source:\n")
          .append(dom)
          .append("\n\nTask:\n")
          .append("- Identify the intended element\n")
          .append("- Generate the most stable XPath, matching exactly one element\n")
          .append("- Prefer id, name, type, aria-label, placeholder or visible text\n")
          .append("- Avoid positional paths: script, style and svg tags were removed from this HTML\n")
          .append("- Return ONLY XPath\n");

        return sb.toString();
    }
}


