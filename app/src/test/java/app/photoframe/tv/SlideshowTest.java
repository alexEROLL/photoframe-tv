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

public class SlideshowTest extends BaseTest {
    @Test public void slideshowIsEndless() throws Exception {
        for (int i = 0; i < 12; i++) {
            byte[] d = i % 2 == 0 ? jpeg(900, 1600, 0xFF000000 | i * 9999) : jpeg(1600, 900, 0xFF000000 | i * 99999);
            store.save(new ByteArrayInputStream(d), store.fileFor("p" + i));
        }
        store.save(new ByteArrayInputStream("broken".getBytes()), store.fileFor("broken"));
        SlideshowView v = new SlideshowView(Robolectric.buildActivity(Activity.class).setup().get());
        shot(v, "blank");
        v.start();
        for (int round = 0; round < 3; round++) {
            Set<File> seen = new HashSet<>();
            for (int i = 0; i < 12; i++) {
                seen.add(shown(v));
                if (round == 0 && i < 4) { ShadowLooper.shadowMainLooper().idleFor(3, TimeUnit.SECONDS); shot(v, "slide" + i); }
                ShadowLooper.shadowMainLooper().idleFor(round == 0 && i < 4 ? 12 : 15, TimeUnit.SECONDS);
            }
            // The damaged file is skipped and shifts round borders by at most one photo.
            assertTrue("round " + round + ": " + seen.size(), seen.size() >= 11);
        }
        v.stop();
    }
}
