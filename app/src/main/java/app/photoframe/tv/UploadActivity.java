package app.photoframe.tv;

import android.os.Bundle;

public class UploadActivity extends QrActivity {
    private UploadServer server;

    @Override String title() { return "Загрузка с телефона"; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (group == null) { finish(); return; }
        String ip = address();
        if (ip == null) { status("Телевизор не подключён к домашней сети."); return; }
        try {
            server = new UploadServer(new Prefs(this).lanKey(), library.store(group.id), (ok, bad) -> {
                status("Получено: " + ok + (bad > 0 ? "\nНе удалось прочитать: " + bad : ""));
                if (ok > 0) offerStart();
            });
            String url = "http://" + ip + ":" + server.port() + "/" + server.key;
            info.setText("Наведите камеру телефона на код. Телефон должен быть в той же сети Wi‑Fi.\n" + url);
            Ui.qr(code, url);
            status("Ждём фотографии…");
        } catch (Exception e) { status("Ошибка: " + e.getMessage()); }
    }

    @Override protected void onDestroy() {
        if (server != null) server.close();
        super.onDestroy();
    }
}
