package app.photoframe.tv;

import static org.junit.Assert.*;
import android.app.Activity;
import android.graphics.*;
import android.os.Looper;
import android.view.View;
import okhttp3.mockwebserver.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowLooper;

public class PickerTest extends BaseTest {
    @Test public void pickerFlow() throws Exception {
        MockWebServer h = new MockWebServer();
        List<String> seen = Collections.synchronizedList(new ArrayList<>());
        byte[] pic = jpeg(800, 600, Color.RED);
        h.setDispatcher(new Dispatcher() {
            @Override public MockResponse dispatch(RecordedRequest x) {
                String r = x.getMethod() + " " + x.getPath();
                seen.add(r);
                MockResponse m = new MockResponse();
                if (!"Bearer T".equals(x.getHeader("Authorization"))) return m.setResponseCode(401).setBody("{\"error\":{\"message\":\"bad token\"}}");
                if (r.contains("pageToken=P2")) return m.setBody("{\"mediaItems\":[{\"id\":\"c\",\"type\":\"VIDEO\",\"mediaFile\":{\"baseUrl\":\"x\"}}]}");
                if (r.contains("/v1/mediaItems")) return m.setBody("{\"nextPageToken\":\"P2\",\"mediaItems\":[{\"id\":\"a\",\"type\":\"PHOTO\",\"mediaFile\":{\"baseUrl\":\"" + h.url("/img") + "\"}}]}");
                if (r.contains("/img")) return m.setBody(new okio.Buffer().write(pic));
                return m.setBody("{\"id\":\"S\",\"pickerUri\":\"https://photos.google.com/x\",\"mediaItemsSet\":true,\"pollingConfig\":{\"pollInterval\":\"3.5s\"}}");
            }
        });
        h.start();
        String base = "http://127.0.0.1:" + h.getPort();
        PickerApi api = new PickerApi(base, "T");
        PickerApi.Session s = api.create();
        assertTrue(s.ready); assertEquals(3500, s.pollMs);
        PickerApi.Page p = api.page(s.id, null);
        api.download(p.photos.get(0), store);
        assertEquals(1, store.count());
        PickerApi.Page p2 = api.page(s.id, p.next);
        assertEquals(1, p2.videos); assertNull(p2.next);
        assertTrue(seen.toString(), seen.contains("GET /img=w2304-h1296"));
        api.token = "old";
        try { api.create(); fail(); } catch (PickerApi.HttpError e) { assertEquals(401, e.code); assertTrue(e.getMessage().contains("bad token")); }
        h.shutdown();
    }
}
