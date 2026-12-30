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

public class ScreensTest extends BaseTest {
    @Test public void screens() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(a.findViewById(android.R.id.content), "main");
        QrActivity q = Robolectric.buildActivity(UploadActivity.class).setup().get();
        q.info.setText("Наведите камеру телефона на код. Телефон должен быть в той же сети Wi‑Fi.\nhttp://192.168.1.20:40123/abcdefgh");
        Ui.qr(q.code, "http://192.168.1.20:40123/abcdefgh");
        q.status.setText("Получено: 12\nНе удалось прочитать: 1");
        q.offerStart();
        shot(q.findViewById(android.R.id.content), "upload");
    }
}
