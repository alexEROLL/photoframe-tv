package app.photoframe.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.util.List;

/** Lists the groups; OK opens the actions for one of them. */
public class GroupsActivity extends Activity {
    private Library lib;
    private LinearLayout root;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        lib = new Library(this);
        root = Ui.column(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.addView(root);
        setContentView(sv);
    }

    @Override protected void onResume() { super.onResume(); refresh(0); }

    private void refresh(int focus) {
        root.removeAllViews();
        root.addView(Ui.text(this, "Группы фотографий", 28, Color.WHITE));
        root.addView(Ui.text(this, "Показываются фото из всех включённых групп.", 17, 0xFFB8C2CF));
        List<Library.Group> all = lib.groups();
        for (int i = 0; i < all.size(); i++) {
            Library.Group g = all.get(i);
            int at = i;
            Button b = Ui.button(this, (g.on ? "✓  " : "–  ") + g.name + "  ·  " + lib.store(g.id).count()
                    + " фото  ·  " + (g.on ? "показываем" : "не показываем"), () -> actions(g, at));
            root.addView(b);
            if (i == Math.min(focus, all.size() - 1)) b.requestFocus();
        }
        Button add = Ui.button(this, "+  Новая группа", () -> GroupDialogs.create(this, lib, g -> refresh(all.size())));
        root.addView(add);
        if (all.isEmpty()) add.requestFocus();
    }

    private void actions(Library.Group g, int at) {
        String[] items = {g.on ? "Не показывать" : "Показывать", "Показывать только эту группу", "Переименовать", "Удалить группу и её фото"};
        new AlertDialog.Builder(this).setTitle(g.name).setItems(items, (d, i) -> {
            if (i == 0) { lib.setOn(g.id, !g.on); refresh(at); }
            else if (i == 1) { lib.showOnly(g.id); refresh(at); }
            else if (i == 2) GroupDialogs.ask(this, "Новое название", g.name, s -> { lib.rename(g.id, s); refresh(at); });
            else new AlertDialog.Builder(this)
                    .setMessage("Удалить группу «" + g.name + "» и её фото с телевизора? В Google Фото и на телефоне они останутся.")
                    .setPositiveButton("Удалить", (x, w) -> { lib.delete(g.id); refresh(at); })
                    .setNegativeButton("Отмена", null).show();
        }).show();
    }
}
