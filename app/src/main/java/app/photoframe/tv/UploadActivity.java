package app.photoframe.tv;

import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.os.Bundle;
import java.net.Inet4Address;

public class UploadActivity extends QrActivity {
    private UploadServer server;

    @Override String title() { return "Загрузка с телефона"; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String ip = address();
        if (ip == null) { status("Телевизор не подключён к домашней сети."); return; }
        try {
            server = new UploadServer(new PhotoStore(this), (ok, bad) -> {
                status("Получено: " + ok + (bad > 0 ? "\nНе удалось прочитать: " + bad : ""));
                if (ok > 0) offerStart();
            });
            String url = "http://" + ip + ":" + server.port() + "/" + server.key;
            info.setText("Наведите камеру телефона на код. Телефон должен быть в той же сети Wi‑Fi.\n" + url);
            Ui.qr(code, url);
            status("Ждём фотографии…");
        } catch (Exception e) { status("Ошибка: " + e.getMessage()); }
    }

    private String address() {
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        LinkProperties lp = cm.getLinkProperties(cm.getActiveNetwork());
        if (lp != null) for (LinkAddress a : lp.getLinkAddresses())
            if (a.getAddress() instanceof Inet4Address) return a.getAddress().getHostAddress();
        return null;
    }

    @Override protected void onDestroy() {
        if (server != null) server.close();
        super.onDestroy();
    }
}
