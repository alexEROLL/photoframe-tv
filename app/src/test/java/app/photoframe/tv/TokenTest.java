package app.photoframe.tv;

import static org.junit.Assert.*;
import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;

public class TokenTest extends BaseTest {
    @Test public void phoneHandsOverToken() throws Exception {
        AtomicReference<String> got = new AtomicReference<>();
        TokenServer s = new TokenServer(new Prefs(org.robolectric.RuntimeEnvironment.getApplication()).lanKey(), t -> { got.set(t); if (t.equals("bad")) throw new Exception("no"); return "https://photos.google.com/x"; });
        String u = "http://127.0.0.1:" + s.port() + "/";
        assertEquals(200, post(u + s.key, "ya29.a0-B_c".getBytes()));
        assertEquals("ya29.a0-B_c", got.get());
        assertEquals(502, post(u + s.key, "bad".getBytes()));
        assertEquals(400, post(u + s.key, "x\r\nEvil: 1".getBytes()));
        assertEquals(400, post(u + s.key, new byte[9000]));
        assertEquals(404, post(u + "guess", "ya29".getBytes()));
        assertTrue(s.key, s.key.matches("[a-z0-9]{8,24}"));
        s.close();
        new File("build/shots").mkdirs();
        Files.write(new File("build/shots/tv-page.html").toPath(), TokenServer.PAGE.getBytes("UTF-8"));
    }
}
