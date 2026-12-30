package app.photoframe.tv;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Toast;

public class SlideshowActivity extends Activity {
    private SlideshowView view;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        view = new SlideshowView(this);
        view.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        setContentView(view);
    }

    @Override protected void onStart() { super.onStart(); view.start(); }
    @Override protected void onStop() { view.stop(); super.onStop(); }

    @Override public boolean onKeyDown(int key, KeyEvent e) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_RIGHT: view.step(1); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: view.step(-1); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                Toast.makeText(this, view.togglePause() ? "Пауза" : "Продолжаем", Toast.LENGTH_SHORT).show();
                return true;
            default: return super.onKeyDown(key, e);
        }
    }
}
