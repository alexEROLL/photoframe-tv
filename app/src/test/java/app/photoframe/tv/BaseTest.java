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

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 29, qualifiers = "ru-w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public abstract class BaseTest {
    Library library;
    PhotoStore store;
    @Before public void setUp() { library = new Library(RuntimeEnvironment.getApplication()); store = library.store(library.create("Тест").id); }

    static byte[] jpeg(int w, int h, int color) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, 0, w, h, color, 0xFFF4D9A0, Shader.TileMode.CLAMP));
        c.drawPaint(p);
        p.setShader(null); p.setColor(0xFF2F5D7C);
        c.drawCircle(w / 2f, h / 2f, Math.min(w, h) / 4f, p);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, 90, o);
        return o.toByteArray();
    }

    static int post(String url, byte[] body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(Proxy.NO_PROXY);
        c.setDoOutput(true); c.setFixedLengthStreamingMode(body.length);
        c.getOutputStream().write(body);
        return c.getResponseCode();
    }

    static void shot(View v, String name) throws Exception {
        v.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1920, 1080);
        Bitmap b = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        new File("build/shots").mkdirs();
        try (OutputStream o = new FileOutputStream("build/shots/" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    static File shown(SlideshowView v) throws Exception {
        for (int i = 0; i < 200; i++) {
            Thread.sleep(20); ShadowLooper.shadowMainLooper().idle();
            java.lang.reflect.Field l = SlideshowView.class.getDeclaredField("loading"); l.setAccessible(true);
            if (!l.getBoolean(v)) break;
        }
        java.lang.reflect.Field q = SlideshowView.class.getDeclaredField("queue"), ix = SlideshowView.class.getDeclaredField("index");
        q.setAccessible(true); ix.setAccessible(true);
        return (File) ((List<?>) q.get(v)).get(ix.getInt(v));
    }

}
