package app.photoframe.tv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.net.Inet4Address;

/** Shared screen: title, QR code, status line. */
abstract class QrActivity extends Activity {
    LinearLayout root;
    TextView info, status;
    ImageView code;
    Library library;
    Library.Group group;
    private Button start;

    abstract String title();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        library = new Library(this);
        group = library.find(getIntent().getStringExtra("group"));
        root = Ui.column(this);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = Ui.text(this, title() + (group == null ? "" : " → " + group.name), 28, Color.WHITE);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        info = Ui.text(this, "", 17, 0xFFB8C2CF);
        info.setGravity(Gravity.CENTER);
        root.addView(info);
        code = new ImageView(this);
        int s = Ui.dp(this, 230);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(s, s);
        p.topMargin = p.bottomMargin = Ui.dp(this, 14);
        root.addView(code, p);
        status = Ui.text(this, "", 20, 0xFFFFC56B);
        status.setGravity(Gravity.CENTER);
        root.addView(status);
        start = Ui.button(this, "Начать показ", () -> {
            startActivity(new Intent(this, SlideshowActivity.class));
            finish();
        });
        start.setGravity(Gravity.CENTER);
        start.getLayoutParams().width = Ui.dp(this, 300);
        start.setVisibility(View.GONE);
        root.addView(start);
        setContentView(root);
    }

    /** Offers the next step once at least one photo has arrived. */
    void offerStart() {
        runOnUiThread(() -> {
            if (start.getVisibility() == View.VISIBLE) return;
            start.setVisibility(View.VISIBLE);
            start.requestFocus();
        });
    }

    void status(String s) { runOnUiThread(() -> status.setText(s)); }

    /** The TV address on the home network, or null when offline. */
    String address() {
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        LinkProperties lp = cm.getLinkProperties(cm.getActiveNetwork());
        if (lp != null) for (LinkAddress a : lp.getLinkAddresses())
            if (a.getAddress() instanceof Inet4Address) return a.getAddress().getHostAddress();
        return null;
    }
}
