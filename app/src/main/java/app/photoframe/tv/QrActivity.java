package app.photoframe.tv;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared screen: title, QR code, status line. */
abstract class QrActivity extends Activity {
    LinearLayout root;
    TextView info, status;
    ImageView code;

    abstract String title();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root = Ui.column(this);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = Ui.text(this, title(), 28, Color.WHITE);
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
        setContentView(root);
    }

    void status(String s) { runOnUiThread(() -> status.setText(s)); }
}
