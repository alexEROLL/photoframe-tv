package app.photoframe.tv;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Receives photos from a phone on the home network. Runs only while its screen is open. */
final class UploadServer {
    interface Listener { void changed(int received, int failed); }
    private static final long MAX_BODY = 80L << 20;

    /** Unguessable path: only someone who sees the QR code can upload. */
    final String key = new BigInteger(80, new SecureRandom()).toString(36);
    private final ServerSocket socket;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final PhotoStore store;
    private final Listener listener;
    private int received, failed;

    UploadServer(PhotoStore store, Listener listener) throws IOException {
        this.store = store;
        this.listener = listener;
        socket = new ServerSocket(0);
        new Thread(this::accept).start();
    }

    int port() { return socket.getLocalPort(); }

    void close() {
        try { socket.close(); } catch (IOException ignored) { }
        pool.shutdownNow();
    }

    private void accept() {
        while (!socket.isClosed()) {
            try {
                Socket s = socket.accept();
                pool.execute(() -> { try (Socket c = s) { c.setSoTimeout(30000); handle(c); } catch (Exception ignored) { } });
            } catch (Exception e) { if (socket.isClosed()) return; }
        }
    }

    private void handle(Socket s) throws Exception {
        InputStream in = new BufferedInputStream(s.getInputStream());
        OutputStream out = s.getOutputStream();
        String[] req = line(in).split(" ");
        long length = -1;
        for (String h; !(h = line(in)).isEmpty(); )
            if (h.toLowerCase().startsWith("content-length:")) length = Long.parseLong(h.substring(15).trim());
        if (req.length < 2 || !req[1].equals("/" + key)) { reply(out, "404 Not Found", "Not found"); return; }
        if (req[0].equals("GET")) { reply(out, "200 OK", PAGE); return; }
        if (!req[0].equals("POST") || length <= 0 || length > MAX_BODY) { reply(out, "400 Bad Request", "Bad request"); return; }

        File tmp = null;
        try {
            store.requireSpace();
            tmp = store.temp();
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            try (OutputStream f = new FileOutputStream(tmp)) {
                byte[] buf = new byte[65536];
                for (long left = length; left > 0; ) {
                    int n = in.read(buf, 0, (int) Math.min(buf.length, left));
                    if (n < 0) throw new IOException("Обрыв связи");
                    f.write(buf, 0, n);
                    md.update(buf, 0, n);
                    left -= n;
                }
            }
            // One at a time: decoding several large originals at once can exhaust TV memory.
            synchronized (this) { store.importOriginal(tmp, new BigInteger(1, md.digest()).toString(16)); }
            count(true);
            reply(out, "200 OK", "ok");
        } catch (Exception | OutOfMemoryError e) {
            count(false);
            reply(out, "422 Unprocessable Entity", "error");
        } finally { if (tmp != null) tmp.delete(); }
    }

    private synchronized void count(boolean ok) {
        if (ok) received++; else failed++;
        listener.changed(received, failed);
    }

    private static String line(InputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int c; (c = in.read()) != '\n'; ) {
            if (c < 0 || b.length() > 8192) throw new IOException("Bad request");
            if (c != '\r') b.append((char) c);
        }
        return b.toString();
    }

    private static void reply(OutputStream out, String status, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        out.write(("HTTP/1.1 " + status + "\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + b.length
                + "\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        out.write(b);
        out.flush();
    }

    private static final String PAGE = "<!DOCTYPE html><html lang=ru><meta charset=utf-8>"
            + "<meta name=viewport content='width=device-width,initial-scale=1'><title>Фоторамка</title>"
            + "<style>body{font:18px system-ui;background:#141a22;color:#fff;margin:0;padding:32px 20px;text-align:center}"
            + "label{display:block;background:#ffc56b;color:#141a22;padding:20px;border-radius:14px;font-weight:600;margin:28px 0}"
            + "input{position:absolute;opacity:0;width:1px;height:1px}</style><h1>Фоторамка</h1>"
            + "<p>Выберите фотографии, и они появятся на телевизоре. Не закрывайте страницу до конца загрузки.</p>"
            + "<label>Выбрать фотографии<input id=f type=file accept='image/*' multiple></label><p id=s role=status></p>"
            + "<script>f.onchange=async()=>{const a=[...f.files];f.disabled=true;let ok=0,bad=0;"
            + "for(const x of a){s.textContent='Отправляем '+(ok+bad+1)+' из '+a.length;"
            + "try{(await fetch(location.pathname,{method:'POST',body:x})).ok?ok++:bad++}catch(e){bad++}}"
            + "s.textContent='Готово: '+ok+(bad?', не удалось: '+bad:'');f.value='';f.disabled=false}</script></html>";
}
