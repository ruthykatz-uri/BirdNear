package com.yourname.birdnear.data.remote;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Reads about birds from Wikipedia. The methods wait for the internet, so call them on a background
 * thread.
 */
public class WikipediaClient {

    /** Gets the text of a web page, or null if there is no such page. Tests bring their own. */
    public interface Fetcher {
        @Nullable
        String get(String url) throws IOException;
    }

    /** What Wikipedia says about a bird. Anything it does not have is null. */
    public static class BirdPage {
        public String textEn;
        public String textHe;
        /** The title of the Hebrew page, which is the bird's Hebrew name. */
        public String nameHe;
        public String imageUrl;
        public String imageCredit;
        public String soundUrl;
        public String soundCredit;
        /** True if some part could not be loaded, so it is worth asking again later. */
        public boolean partial;
    }

    private final Fetcher fetcher;

    public WikipediaClient() {
        this(WikipediaClient::download);
    }

    public WikipediaClient(Fetcher fetcher) {
        this.fetcher = fetcher;
    }

    /** Returns null when the English Wikipedia does not know this bird. */
    @Nullable
    public BirdPage find(String scientificName) throws IOException {
        try {
            JSONObject summary = json(rest("en", "summary", scientificName));
            if (summary == null) {
                return null;
            }
            BirdPage page = new BirdPage();
            page.textEn = text(summary, "extract");
            String title = summary.optString("title", scientificName);

            JSONObject image = summary.optJSONObject("thumbnail");
            JSONObject original = summary.optJSONObject("originalimage");
            if (image != null && original != null) {
                page.imageUrl = image.optString("source");
                String file = fileName(original.optString("source"));
                try {
                    page.imageCredit = credit(fileInfo("File:" + file));
                } catch (IOException e) {
                    // A picture is never shown without saying who made it.
                    page.imageUrl = null;
                    page.partial = true;
                }
            }

            // The text is the main thing. If another part fails, the page is still shown.
            try {
                addHebrew(page, title);
            } catch (IOException e) {
                page.partial = true;
            }
            try {
                addSound(page, title);
            } catch (IOException e) {
                page.partial = true;
            }
            return page;
        } catch (JSONException e) {
            throw new IOException("Wikipedia sent something unexpected", e);
        }
    }

    /**
     * The name of the file inside a picture's address. The address may end with "?..." and may be a
     * smaller copy, such as ".../thumb/1/12/Bird.jpg/640px-Bird.jpg".
     */
    static String fileName(String url) throws IOException {
        int question = url.indexOf('?');
        String[] parts = (question < 0 ? url : url.substring(0, question)).split("/");
        String name = parts[parts.length - 1];
        for (String part : parts) {
            if (part.equals("thumb")) {
                name = parts[parts.length - 2];
            }
        }
        return URLDecoder.decode(name.replace("+", "%2B"), "UTF-8");
    }

    private void addHebrew(BirdPage page, String title) throws IOException, JSONException {
        JSONObject answer = json(api("prop=langlinks&lllang=he&titles=" + encode(title)));
        JSONObject first = firstPage(answer);
        JSONArray links = first == null ? null : first.optJSONArray("langlinks");
        if (links == null || links.length() == 0) {
            return;
        }
        page.nameHe = links.getJSONObject(0).getString("title");
        JSONObject summary = json(rest("he", "summary", page.nameHe));
        if (summary != null) {
            page.textHe = text(summary, "extract");
        }
    }

    private void addSound(BirdPage page, String title) throws IOException, JSONException {
        JSONObject list = json(rest("en", "media-list", title));
        JSONArray items = list == null ? null : list.optJSONArray("items");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            if (!"audio".equals(item.optString("type"))) {
                continue;
            }
            JSONObject info = fileInfo(item.getString("title"));
            if (info != null) {
                page.soundUrl = text(info, "url");
                page.soundCredit = credit(info);
                return;
            }
        }
    }

    /** The address, author and licence of a picture or a sound. */
    @Nullable
    private JSONObject fileInfo(String fileTitle) throws IOException, JSONException {
        JSONObject first = firstPage(json(
                api("prop=imageinfo&iiprop=url%7Cextmetadata&titles=" + encode(fileTitle))));
        JSONArray info = first == null ? null : first.optJSONArray("imageinfo");
        return info == null ? null : info.optJSONObject(0);
    }

    /** For example "Jane Doe, CC BY-SA 4.0, Wikimedia Commons". */
    private static String credit(@Nullable JSONObject info) {
        JSONObject about = info == null ? null : info.optJSONObject("extmetadata");
        StringBuilder credit = new StringBuilder();
        for (String key : new String[] {"Artist", "LicenseShortName"}) {
            JSONObject entry = about == null ? null : about.optJSONObject(key);
            // The author is often written as a link. Only the words between the tags are wanted.
            String value = entry == null ? ""
                    : entry.optString("value").replaceAll("<[^>]*>", "").replace("&amp;", "&")
                            .replaceAll("\\s+", " ").trim();
            if (!value.isEmpty()) {
                credit.append(value).append(", ");
            }
        }
        return credit.append("Wikimedia Commons").toString();
    }

    @Nullable
    private static JSONObject firstPage(@Nullable JSONObject answer) {
        JSONObject query = answer == null ? null : answer.optJSONObject("query");
        JSONArray pages = query == null ? null : query.optJSONArray("pages");
        return pages == null ? null : pages.optJSONObject(0);
    }

    @Nullable
    private static String text(JSONObject object, String key) {
        String value = object.optString(key).trim();
        return value.isEmpty() ? null : value;
    }

    private static String rest(String language, String kind, String title) throws IOException {
        return "https://" + language + ".wikipedia.org/api/rest_v1/page/" + kind + "/"
                + encode(title.replace(' ', '_'));
    }

    private static String api(String query) {
        return "https://en.wikipedia.org/w/api.php?action=query&format=json&formatversion=2"
                + "&redirects=1&" + query;
    }

    private static String encode(String text) throws IOException {
        return URLEncoder.encode(text, "UTF-8").replace("+", "%20");
    }

    @Nullable
    private JSONObject json(String url) throws IOException, JSONException {
        String body = fetcher.get(url);
        return body == null ? null : new JSONObject(body);
    }

    @Nullable
    private static String download(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        // Wikipedia asks every app to say who it is.
        connection.setRequestProperty("User-Agent", "BirdNear/1.0 (Android bird identification app)");
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(10_000);
        try (InputStream in = connection.getInputStream()) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) {
                bytes.write(buffer, 0, count);
            }
            return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
        } catch (FileNotFoundException e) {
            return null; // The server answered "404, no such page".
        } finally {
            connection.disconnect();
        }
    }
}
