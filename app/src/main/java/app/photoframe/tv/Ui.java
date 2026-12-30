package app.photoframe.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

final class Ui {
    static final int BG = 0xFF141A22;

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(c, 56), dp(c, 28), dp(c, 56), dp(c, 28));
        l.setBackgroundColor(BG);
        return l;
    }

    static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setPadding(0, dp(c, 4), 0, dp(c, 4));
        return t;
    }

    static Button button(Context c, String s, Runnable r) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setPadding(dp(c, 18), 0, dp(c, 18), 0);
        b.setStateListAnimator(null);
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused}, round(c, 0xFFFFC56B));
        d.addState(new int[]{}, round(c, 0xFF232D3A));
        b.setBackground(d);
        b.setTextColor(Color.WHITE);
        b.setOnFocusChangeListener((v, f) -> b.setTextColor(f ? 0xFF141A22 : Color.WHITE));
        b.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(c, 44));
        p.topMargin = dp(c, 7);
        b.setLayoutParams(p);
        return b;
    }

    private static GradientDrawable round(Context c, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, 10));
        return g;
    }

    static void qr(ImageView view, String content) {
        try {
            BitMatrix m = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 600, 600);
            int[] px = new int[600 * 600];
            for (int y = 0; y < 600; y++) for (int x = 0; x < 600; x++) px[y * 600 + x] = m.get(x, y) ? Color.BLACK : Color.WHITE;
            view.setImageBitmap(Bitmap.createBitmap(px, 600, 600, Bitmap.Config.ARGB_8888));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
