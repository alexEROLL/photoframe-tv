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

public class UploadTest extends BaseTest {
    @Test public void uploadFromPhone() throws Exception {
        UploadServer s = new UploadServer(store, (a, b) -> { });
        String u = "http://127.0.0.1:" + s.port() + "/";
        HttpURLConnection g = (HttpURLConnection) new URL(u + s.key).openConnection(Proxy.NO_PROXY);
        assertEquals(200, g.getResponseCode());
        byte[] pic = jpeg(4000, 3000, 0xFFB0523A);
        assertEquals(200, post(u + s.key, pic));
        assertEquals(200, post(u + s.key, pic));
        assertEquals("duplicates are stored once", 1, store.count());
        assertEquals(422, post(u + s.key, "not a photo".getBytes()));
        assertEquals(404, post(u + "wrong", pic));
        assertEquals(1, store.count());
        Bitmap saved = BitmapFactory.decodeFile(store.list().get(0).getPath());
        assertEquals(1728, saved.getWidth());
        assertEquals(1296, saved.getHeight());
        assertEquals("no temp files left", 1, new File(RuntimeEnvironment.getApplication().getFilesDir(), "photos").list().length);
        s.close();
    }
}
