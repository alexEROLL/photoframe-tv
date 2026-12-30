package app.photoframe.tv;

import android.accounts.Account;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import com.google.android.gms.auth.GoogleAuthUtil;
import com.google.android.gms.auth.UserRecoverableAuthException;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.auth.api.identity.ClearTokenRequest;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.Scope;
import com.google.android.gms.tasks.Tasks;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/** Signs in with the TV's Google account, shows the picker QR code, downloads what was chosen. */
public class GoogleActivity extends QrActivity {
    private static final int CONSENT = 1, CLASSIC = 2, RECOVER = 3;
    private String firstError = "";
    private Account account;
    private volatile boolean closed;
    private boolean retried;
    private Thread worker;

    @Override String title() { return "Google Фото"; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        authorize();
    }

    private void authorize() {
        status("Подключаемся к аккаунту Google…");
        AuthorizationRequest req = AuthorizationRequest.builder()
                .setRequestedScopes(Collections.singletonList(new Scope(PickerApi.SCOPE))).build();
        Identity.getAuthorizationClient(this).authorize(req)
                .addOnSuccessListener(this::authorized)
                .addOnFailureListener(e -> authFailed(e));
    }

    private void authorized(AuthorizationResult r) {
        if (closed) return;
        if (r.hasResolution()) {
            try {
                startIntentSenderForResult(r.getPendingIntent().getIntentSender(), CONSENT, null, 0, 0, 0);
            } catch (Exception e) { authFailed(e); }
        } else if (r.getAccessToken() == null) {
            status("Google не выдал доступ. Попробуйте ещё раз.");
        } else {
            String token = r.getAccessToken();
            worker = new Thread(() -> run(token));
            worker.start();
        }
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == CONSENT) {
            try {
                // Parsed even when cancelled: that is where Google puts the real reason.
                authorized(Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(data));
            } catch (Exception e) { authFailed(e); }
        } else if (code == CLASSIC) {
            try {
                account = GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException.class).getAccount();
                fetchToken();
            } catch (Exception e) { bothFailed(e); }
        } else if (code == RECOVER) {
            if (result == Activity.RESULT_OK) fetchToken();
            else bothFailed(new Exception("доступ к фото не разрешён"));
        }
    }

    /** Some TVs close the newer consent window at once, so the older sign-in screen is tried next. */
    private void authFailed(Exception e) {
        if (closed) return;
        if (!firstError.isEmpty()) { bothFailed(e); return; }
        firstError = describe(e);
        status("Пробуем другой способ входа…");
        GoogleSignInOptions options = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail().requestScopes(new Scope(PickerApi.SCOPE)).build();
        GoogleSignInClient client = GoogleSignIn.getClient(this, options);
        client.signOut().addOnCompleteListener(t -> {
            if (closed) return;
            try { startActivityForResult(client.getSignInIntent(), CLASSIC); }
            catch (Exception x) { bothFailed(x); }
        });
    }

    private void fetchToken() {
        status("Получаем доступ к Google Фото…");
        worker = new Thread(() -> {
            try {
                String token = GoogleAuthUtil.getToken(this, account, "oauth2:" + PickerApi.SCOPE);
                run(token);
            } catch (UserRecoverableAuthException e) {
                runOnUiThread(() -> {
                    if (closed) return;
                    if (e.getIntent() == null) bothFailed(e);
                    else startActivityForResult(e.getIntent(), RECOVER);
                });
            } catch (Exception e) { bothFailed(e); }
        });
        worker.start();
    }

    private void bothFailed(Exception e) {
        status("Не удалось войти в Google.\nСпособ 1: " + firstError + "\nСпособ 2: " + describe(e)
                + "\nПришлите фото этого экрана.");
    }

    private static String describe(Exception e) {
        if (e instanceof ApiException) {
            int c = ((ApiException) e).getStatusCode();
            String hint = c == 10 ? " (ключ в Google Cloud не найден или ещё не заработал)"
                    : c == 7 ? " (нет связи с Google)"
                    : c == 16 || c == 12501 ? " (вход отменён или закрыт Google)" : "";
            return "код " + c + hint + ", " + e.getMessage();
        }
        return e.getClass().getSimpleName() + ", " + e.getMessage();
    }

    private void run(String token) {
        PickerApi api = new PickerApi("https://photospicker.googleapis.com", token);
        try {
            PickerApi.Session s;
            try { s = api.create(); }
            catch (PickerApi.HttpError e) {
                if (e.code != 401 || retried) throw e;
                // Play Services can hand out a cached token that has already expired.
                retried = true;
                Tasks.await(Identity.getAuthorizationClient(this)
                        .clearToken(ClearTokenRequest.builder().setToken(token).build()));
                runOnUiThread(() -> { if (!closed) authorize(); });
                return;
            }
            final String uri = s.uri;
            runOnUiThread(() -> {
                info.setText("Наведите камеру телефона на код, отметьте фотографии и нажмите «Готово».\n"
                        + "На телефоне должен быть тот же аккаунт Google.");
                Ui.qr(code, uri);
            });
            status("Ждём ваш выбор…");
            int failures = 0;
            while (!closed && !s.ready) {
                Thread.sleep(s.pollMs);
                try { s = api.get(s.id); failures = 0; }
                catch (PickerApi.HttpError e) { throw e; }
                catch (java.io.IOException e) { if (++failures > 10) throw e; }
            }
            if (closed) return;
            runOnUiThread(() -> { code.setVisibility(android.view.View.GONE); info.setText("Не выключайте телевизор до конца загрузки."); });
            download(api, s.id);
            try { api.delete(s.id); } catch (Exception ignored) { }
        } catch (InterruptedException ignored) {
        } catch (Exception e) { status("Ошибка: " + e.getMessage()); }
    }

    private void download(PickerApi api, String session) throws Exception {
        PhotoStore store = new PhotoStore(this);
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
                    if (!store.fileFor(it.id).exists() && !fetch(api, it, store)) { failed.incrementAndGet(); return; }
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

    private static boolean fetch(PickerApi api, PickerApi.Item it, PhotoStore store) {
        for (int i = 0; i < 3; i++) {
            try { api.download(it, store); return true; }
            catch (Exception e) {
                try { Thread.sleep(1000L << i); } catch (InterruptedException x) { return false; }
            }
        }
        return false;
    }

    @Override protected void onDestroy() {
        closed = true;
        if (worker != null) worker.interrupt();
        super.onDestroy();
    }
}
