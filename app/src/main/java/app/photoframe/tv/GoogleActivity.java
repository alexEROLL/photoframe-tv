package app.photoframe.tv;

import android.os.Bundle;
import android.view.View;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/** One QR code: the phone signs in to Google, hands the TV a token, then opens the photo picker. */
public class GoogleActivity extends QrActivity {
    /** Google only returns sign-ins to public https pages, so a static page (docs/) relays them to the TV. */
    static final String SIGN_IN = "https://alexeroll.github.io/photoframe-tv/";
    private volatile boolean closed;
    private boolean downloading;
    private Thread worker;
    private TokenServer server;

    @Override String title() { return "Google Фото"; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (group == null) { finish(); return; }
        String ip = address();
        if (ip == null) { status("Телевизор не подключён к домашней сети."); return; }
        try {
            server = new TokenServer(new Prefs(this).lanKey(), this::begin);
            info.setText("Наведите камеру телефона на код, войдите в Google и отметьте фотографии.\n"
                    + "Если уже сканировали его раньше, просто откройте сохранённую страницу на телефоне. Нужен тот же Wi‑Fi.");
            Ui.qr(code, SIGN_IN + "#" + ip + ":" + server.port() + "/" + server.key);
            status("Ждём вход с телефона…");
        } catch (IOException e) { status("Ошибка: " + e.getMessage()); }
    }

    /** Called on a server thread. A repeated scan replaces the earlier picking session. */
    private synchronized String begin(String token) throws Exception {
        if (closed || downloading) throw new IOException("телевизор уже загружает фотографии");
        status("Вход выполнен. Открываем Google Фото на телефоне…");
        PickerApi api = new PickerApi("https://photospicker.googleapis.com", token);
        PickerApi.Session s;
        try { s = api.create(); }
        catch (Exception e) { status("Ошибка: " + e.getMessage()); throw e; }
        if (worker != null) worker.interrupt();
        worker = new Thread(() -> await(api, s));
        worker.start();
        return s.uri;
    }

    private void await(PickerApi api, PickerApi.Session s) {
        try {
            status("Отметьте фотографии на телефоне и нажмите «Готово»…");
            int failures = 0;
            while (!s.ready) {
                Thread.sleep(s.pollMs);
                try { s = api.get(s.id); failures = 0; }
                catch (PickerApi.HttpError e) { throw e; }
                catch (IOException e) { if (++failures > 10) throw e; }
            }
            synchronized (this) {
                if (closed || Thread.interrupted()) return;
                downloading = true;
            }
            runOnUiThread(() -> { code.setVisibility(View.GONE); info.setText("Не выключайте телевизор до конца загрузки."); });
            download(api, s.id);
            try { api.delete(s.id); } catch (Exception ignored) { }
        } catch (InterruptedException ignored) {
        } catch (Exception e) { status("Ошибка: " + e.getMessage()); }
    }

    private void download(PickerApi api, String session) throws Exception {
        PhotoStore store = library.store(group.id);
        AtomicInteger done = new AtomicInteger(), failed = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(4);
        int videos = 0;
        String next = null;
        try {
            do {
                // Download links are short-lived, so each page is fetched only when it is needed.
                PickerApi.Page p = api.page(session, next);
                videos += p.videos;
                List<Future<?>> jobs = new ArrayList<>();
                for (PickerApi.Item it : p.photos) jobs.add(pool.submit(() -> {
                    if (closed) return;
                    if (!store.fileFor(it.id).exists() && !fetch(api, it, store, library)) { failed.incrementAndGet(); return; }
                    status("Загружено: " + done.incrementAndGet());
                }));
                for (Future<?> j : jobs) j.get();
                store.requireSpace();
                next = p.next;
            } while (next != null && !closed);
        } finally { pool.shutdownNow(); }
        String s = "Готово! Загружено: " + done.get();
        if (failed.get() > 0) s += "\nНе загрузилось: " + failed.get() + ". Выберите их ещё раз.";
        if (videos > 0) s += "\nВидео пропущены: " + videos;
        status(s);
        if (done.get() > 0) offerStart();
    }

    private static boolean fetch(PickerApi api, PickerApi.Item it, PhotoStore store, Library library) {
        for (int i = 0; i < 3; i++) {
            try {
                File target = store.fileFor(it.id), copy = library.existing(target.getName());
                if (copy == null) api.download(it, store);
                else try (InputStream in = new FileInputStream(copy)) { store.save(in, target); }
                return true;
            }
            catch (Exception e) {
                try { Thread.sleep(1000L << i); } catch (InterruptedException x) { return false; }
            }
        }
        return false;
    }

    @Override protected void onDestroy() {
        closed = true;
        if (server != null) server.close();
        if (worker != null) worker.interrupt();
        super.onDestroy();
    }
}
