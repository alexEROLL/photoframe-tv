package app.photoframe.tv;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Minimal Google Photos Picker API client. */
final class PickerApi {
    static final String SCOPE = "https://www.googleapis.com/auth/photospicker.mediaitems.readonly";

    static final class HttpError extends IOException {
        final int code;
        HttpError(int code, String body) { super("Google ответил ошибкой " + code + ": " + body); this.code = code; }
    }
    static final class Session { String id, uri; boolean ready; long pollMs = 5000; }
    static final class Item { String id, url; }
    static final class Page { final List<Item> photos = new ArrayList<>(); String next; int videos; }

    private final String base;
    volatile String token;

    PickerApi(String base, String token) { this.base = base; this.token = token; }

    Session create() throws IOException, JSONException { return session(call("POST", "/v1/sessions", "{}")); }
    Session get(String id) throws IOException, JSONException { return session(call("GET", "/v1/sessions/" + id, null)); }
    void delete(String id) throws IOException { call("DELETE", "/v1/sessions/" + id, null); }

    Page page(String session, String pageToken) throws IOException, JSONException {
        String q = "/v1/mediaItems?pageSize=100&sessionId=" + URLEncoder.encode(session, "UTF-8");
        if (pageToken != null) q += "&pageToken=" + URLEncoder.encode(pageToken, "UTF-8");
        JSONObject o = new JSONObject(call("GET", q, null));
        Page p = new Page();
        p.next = o.optString("nextPageToken", "");
        if (p.next.isEmpty()) p.next = null;
        JSONArray a = o.optJSONArray("mediaItems");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject m = a.getJSONObject(i);
            if ("VIDEO".equals(m.optString("type"))) { p.videos++; continue; }
            Item it = new Item();
            it.id = m.getString("id");
            it.url = m.getJSONObject("mediaFile").getString("baseUrl");
            p.photos.add(it);
        }
        return p;
    }

    void download(Item it, PhotoStore store) throws IOException {
        HttpURLConnection c = open("GET", it.url + "=w" + PhotoStore.MAX_W + "-h" + PhotoStore.MAX_H);
        try {
            check(c);
            try (InputStream in = c.getInputStream()) { store.save(in, store.fileFor(it.id)); }
        } finally { c.disconnect(); }
    }

    private static Session session(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        Session s = new Session();
        s.id = o.getString("id");
        s.uri = o.optString("pickerUri");
        s.ready = o.optBoolean("mediaItemsSet");
        JSONObject poll = o.optJSONObject("pollingConfig");
        if (poll != null) try {
            s.pollMs = Math.max(2000, (long) (1000 * Double.parseDouble(poll.optString("pollInterval", "5s").replace("s", ""))));
        } catch (NumberFormatException ignored) { }
        return s;
    }

    private HttpURLConnection open(String method, String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("Authorization", "Bearer " + token);
        return c;
    }

    private String call(String method, String path, String body) throws IOException {
        HttpURLConnection c = open(method, base + path);
        try {
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                c.getOutputStream().write(body.getBytes("UTF-8"));
            }
            check(c);
            try (InputStream in = c.getInputStream()) { return read(in); }
        } finally { c.disconnect(); }
    }

    private static void check(HttpURLConnection c) throws IOException {
        int code = c.getResponseCode();
        if (code / 100 == 2) return;
        InputStream e = c.getErrorStream();
        String body = e == null ? "" : read(e);
        try { body = new JSONObject(body).getJSONObject("error").getString("message"); } catch (JSONException ignored) { }
        throw new HttpError(code, body.length() > 200 ? body.substring(0, 200) : body);
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        PhotoStore.copy(in, o);
        return o.toString("UTF-8");
    }
}
