package app.photoframe.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

public class MainActivity extends Activity {
    private Prefs prefs;
    private Library library;
    private TextView count;
    private Button groups, interval, shuffle, motion, clock, crop;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        library = new Library(this);
        library.tidy();
        LinearLayout root = Ui.column(this);
        root.addView(Ui.text(this, "Фоторамка", 30, Color.WHITE));
        count = Ui.text(this, "", 17, 0xFFB8C2CF);
        root.addView(count);

        LinearLayout cols = new LinearLayout(this);
        LinearLayout left = new LinearLayout(this), right = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        right.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.rightMargin = Ui.dp(this, 28);
        cols.addView(left, lp);
        cols.addView(right, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(cols);

        left.addView(Ui.text(this, "Фотографии", 15, 0xFFFFC56B));
        Button start = Ui.button(this, "Начать показ", () -> open(SlideshowActivity.class));
        left.addView(start);
        left.addView(Ui.button(this, "Добавить из Google Фото", () -> add(GoogleActivity.class)));
        left.addView(Ui.button(this, "Добавить с телефона по Wi‑Fi", () -> add(UploadActivity.class)));
        left.addView(groups = Ui.button(this, "", () -> open(GroupsActivity.class)));
        left.addView(Ui.button(this, "Сделать заставкой телевизора", this::screensaver));

        right.addView(Ui.text(this, "Настройки показа", 15, 0xFFFFC56B));
        right.addView(interval = Ui.button(this, "", () -> { prefs.nextInterval(); refresh(); }));
        right.addView(shuffle = Ui.button(this, "", () -> { prefs.toggle("shuffle", prefs.shuffle()); refresh(); }));
        right.addView(motion = Ui.button(this, "", () -> { prefs.toggle("motion", prefs.motion()); refresh(); }));
        right.addView(clock = Ui.button(this, "", () -> { prefs.toggle("clock", prefs.clock()); refresh(); }));
        right.addView(crop = Ui.button(this, "", () -> { prefs.toggle("crop", prefs.crop()); refresh(); }));

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.addView(root);
        setContentView(sv);
        start.requestFocus();
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        List<Library.Group> all = library.groups();
        int on = 0;
        for (Library.Group g : all) if (g.on) on++;
        count.setText("Фотографий в показе: " + library.active().size());
        groups.setText(all.isEmpty() ? "Группы" : "Группы: показываем " + on + " из " + all.size());
        interval.setText("Время показа: " + prefs.intervalLabel());
        shuffle.setText("Порядок: " + (prefs.shuffle() ? "случайный" : "по очереди"));
        motion.setText("Плавное движение: " + (prefs.motion() ? "да" : "нет"));
        clock.setText("Часы и дата: " + (prefs.clock() ? "да" : "нет"));
        crop.setText("Вертикальные фото: " + (prefs.crop() ? "на весь экран" : "целиком"));
    }

    private void open(Class<?> c) { startActivity(new Intent(this, c)); }

    private void add(Class<?> c) {
        GroupDialogs.choose(this, library, g -> startActivity(new Intent(this, c).putExtra("group", g.id)));
    }

    private void screensaver() {
        try {
            startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS));
        } catch (Exception e) {
            new AlertDialog.Builder(this).setTitle("Откройте настройки вручную")
                    .setMessage("Настройки → Настройки устройства → Заставка → Фоторамка.\n\nЕсли такого пункта нет, выполните через ADB:\n"
                            + "settings put secure screensaver_components " + getPackageName() + "/" + PhotoDream.class.getName())
                    .setPositiveButton("Понятно", null).show();
        }
    }
}
