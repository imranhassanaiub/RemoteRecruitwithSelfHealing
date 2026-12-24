package healer;

import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.openqa.selenium.By;
import utils.XPathUtils;

import java.util.concurrent.TimeUnit;

public class OpenAIHealer {

    private static final String OPENAI_URL =
            "https://api.openai.com/v1/chat/completions";

    private static final int MAX_DOM_CHARS = 100_000;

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

        // Fail early with a clear message (also catches the masked placeholder key)
        if (apiKey == null || apiKey.trim().length() < 20) {
            throw new IllegalStateException(
                    "No valid OpenAI key. Set the OPENAI_API_KEY environment variable.");
        }

        String dom = cleanDom(pageSource);

        JSONObject body = new JSONObject();
        body.put("model", "gpt-5-mini");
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
                .url(OPENAI_URL)
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(
                        body.toString(),
                        MediaType.parse("application/json")))
                .build();

        try (Response response = client.newCall(request).execute()) {

            if (!response.isSuccessful()) {
                throw new RuntimeException("OpenAI error: HTTP " + response.code()
                        + " " + response.body().string());
            }

            String raw =
                    new JSONObject(response.body().string())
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

    /** Drops everything useless for locating elements, so the real markup fits in the prompt. */
    static String cleanDom(String pageSource) {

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
        if (dom.length() > MAX_DOM_CHARS) {
            System.out.println("WARNING: page too large, HTML sent to AI was truncated");
            dom = dom.substring(0, MAX_DOM_CHARS);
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


