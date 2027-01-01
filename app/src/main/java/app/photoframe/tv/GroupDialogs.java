package app.photoframe.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputFilter;
import android.text.InputType;
import android.widget.EditText;
import java.util.List;
import java.util.function.Consumer;

final class GroupDialogs {
    private static final String[] IDEAS = {"Семья", "Дети", "Отпуск", "Друзья", "Избранное"};
    private static final String CUSTOM = "Своё название…";

    /** Asks where new photos should go. */
    static void choose(Activity a, Library lib, Consumer<Library.Group> done) {
        List<Library.Group> all = lib.groups();
        if (all.isEmpty()) { create(a, lib, done); return; }
        String[] items = new String[all.size() + 1];
        for (int i = 0; i < all.size(); i++) items[i] = all.get(i).name;
        items[all.size()] = "+ Новая группа";
        new AlertDialog.Builder(a).setTitle("В какую группу добавить?").setItems(items, (d, i) -> {
            if (i < all.size()) done.accept(all.get(i)); else create(a, lib, done);
        }).show();
    }

    /** Ready-made names save typing with the remote. */
    static void create(Activity a, Library lib, Consumer<Library.Group> done) {
        List<String> names = new java.util.ArrayList<>(java.util.Arrays.asList(IDEAS));
        for (Library.Group g : lib.groups()) names.remove(g.name);
        names.add(CUSTOM);
        new AlertDialog.Builder(a).setTitle("Название новой группы").setItems(names.toArray(new String[0]), (d, i) -> {
            String n = names.get(i);
            if (n.equals(CUSTOM)) ask(a, "Название новой группы", "", s -> done.accept(lib.create(s)));
            else done.accept(lib.create(n));
        }).show();
    }

    static void ask(Activity a, String title, String value, Consumer<String> done) {
        EditText e = new EditText(a);
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(30)});
        e.setText(value);
        e.setSelection(e.length());
        new AlertDialog.Builder(a).setTitle(title).setView(e).setNegativeButton("Отмена", null)
                .setPositiveButton("Готово", (d, w) -> {
                    String s = e.getText().toString().trim();
                    if (!s.isEmpty()) done.accept(s);
                }).show();
    }
}
