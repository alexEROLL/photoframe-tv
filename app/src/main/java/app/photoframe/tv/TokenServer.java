package app.photoframe.tv;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Receives the short-lived Google access token from the phone and answers with the picker address. */
final class TokenServer extends LanServer {
    interface Handler { String pickerFor(String token) throws Exception; }
    private final Handler handler;

    TokenServer(String key, Handler handler) throws IOException {
        super(key, 47800, 8192);
        this.handler = handler;
        start();
    }

    @Override String page() { return PAGE; }

    @Override void post(InputStream in, long length, OutputStream out) throws Exception {
        byte[] b = new byte[(int) length];
        for (int n = 0, r; n < b.length; n += r) if ((r = in.read(b, n, b.length - n)) < 0) return;
        String token = new String(b, StandardCharsets.US_ASCII);
        // Anything else could smuggle extra lines into the Authorization header.
        if (!token.matches("[A-Za-z0-9._~+/=-]+")) { reply(out, "400 Bad Request", "Bad token"); return; }
        try { reply(out, "200 OK", handler.pickerFor(token)); }
        catch (Exception e) { reply(out, "502 Bad Gateway", String.valueOf(e.getMessage())); }
    }

    static final String PAGE = "<!DOCTYPE html><html lang=ru><meta charset=utf-8>"
            + "<meta name=viewport content='width=device-width,initial-scale=1'><title>Фоторамка</title>"
            + "<style>body{font:18px system-ui;background:#141a22;color:#fff;margin:0;padding:32px 20px;text-align:center}</style>"
            + "<h1>Фоторамка</h1><p id=s role=status>Соединяемся с телевизором…</p><script>(async()=>{"
            + "const t=new URLSearchParams(location.hash.slice(1)).get('access_token');"
            + "history.replaceState(null,'',location.pathname);"
            + "if(!t){s.textContent='Отсканируйте код на телевизоре ещё раз.';return}"
            + "try{const r=await fetch(location.pathname,{method:'POST',body:t}),b=await r.text();"
            + "if(r.ok&&b.startsWith('https://')){s.textContent='Открываем Google Фото…';location.replace(b)}"
            + "else s.textContent='Ошибка: '+b}catch(e){s.textContent='Телевизор не отвечает. Отсканируйте код ещё раз.'}"
            + "})()</script></html>";
}
