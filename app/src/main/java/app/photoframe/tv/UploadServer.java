package app.photoframe.tv;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.security.MessageDigest;

/** Receives photos picked on a phone. */
final class UploadServer extends LanServer {
    interface Listener { void changed(int received, int failed); }

    private final PhotoStore store;
    private final Listener listener;
    private int received, failed;

    UploadServer(String key, PhotoStore store, Listener listener) throws IOException {
        super(key, 47801, 80L << 20);
        this.store = store;
        this.listener = listener;
        start();
    }

    @Override String page() { return PAGE; }

    @Override void post(InputStream in, long length, OutputStream out) throws Exception {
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
