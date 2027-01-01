package app.photoframe.tv;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Named photo groups. Each group is a folder; its name and on/off state live in preferences. */
final class Library {
    static final class Group {
        final String id;
        String name;
        boolean on;
        Group(String id, String name, boolean on) { this.id = id; this.name = name; this.on = on; }
    }

    private final File root;
    private final SharedPreferences prefs;

    Library(Context c) {
        root = new File(c.getFilesDir(), "photos");
        root.mkdirs();
        prefs = c.getSharedPreferences("groups", Context.MODE_PRIVATE);
        adoptLoosePhotos();
    }

    /** Before 1.4 all photos lay directly in the root folder. */
    private void adoptLoosePhotos() {
        File[] loose = root.listFiles((d, n) -> n.endsWith(".jpg"));
        if (loose == null || loose.length == 0) return;
        List<Group> all = groups();
        Group target = all.isEmpty() ? create("Мои фото") : all.get(0);
        File dir = new File(root, target.id);
        for (File f : loose) f.renameTo(new File(dir, f.getName()));
    }

    List<Group> groups() {
        List<Group> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString("list", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new Group(o.getString("id"), o.getString("name"), o.getBoolean("on")));
            }
        } catch (JSONException e) { throw new IllegalStateException(e); }
        return out;
    }

    private void write(List<Group> groups) {
        JSONArray a = new JSONArray();
        try {
            for (Group g : groups) a.put(new JSONObject().put("id", g.id).put("name", g.name).put("on", g.on));
        } catch (JSONException e) { throw new IllegalStateException(e); }
        prefs.edit().putString("list", a.toString()).commit();
    }

    Group create(String name) {
        List<Group> all = groups();
        int n = 1;
        while (new File(root, "g" + n).exists()) n++;
        Group g = new Group("g" + n, name, true);
        new File(root, g.id).mkdirs();
        all.add(g);
        write(all);
        return g;
    }

    Group find(String id) {
        for (Group g : groups()) if (g.id.equals(id)) return g;
        return null;
    }

    void rename(String id, String name) {
        List<Group> all = groups();
        for (Group g : all) if (g.id.equals(id)) g.name = name;
        write(all);
    }

    void setOn(String id, boolean on) {
        List<Group> all = groups();
        for (Group g : all) if (g.id.equals(id)) g.on = on;
        write(all);
    }

    void showOnly(String id) {
        List<Group> all = groups();
        for (Group g : all) g.on = g.id.equals(id);
        write(all);
    }

    void delete(String id) {
        List<Group> all = groups();
        if (!all.removeIf(g -> g.id.equals(id))) return;
        write(all);
        File dir = new File(root, id);
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) f.delete();
        dir.delete();
    }

    PhotoStore store(String id) { return new PhotoStore(new File(root, id)); }

    /** Photos of all switched-on groups; one that belongs to several groups is listed once. */
    List<File> active() {
        Map<String, File> unique = new HashMap<>();
        for (Group g : groups()) if (g.on) for (File f : store(g.id).list()) unique.putIfAbsent(f.getName(), f);
        List<File> out = new ArrayList<>(unique.values());
        PhotoStore.sort(out);
        return out;
    }

    /** The same photo already saved in any group, or null. */
    File existing(String fileName) {
        for (Group g : groups()) {
            File f = new File(new File(root, g.id), fileName);
            if (f.exists()) return f;
        }
        return null;
    }

    /** Removes leftovers of transfers that were cut off, e.g. by a power loss. */
    void tidy() {
        long old = System.currentTimeMillis() - 3600_000;
        List<File> dirs = new ArrayList<>();
        dirs.add(root);
        for (Group g : groups()) dirs.add(new File(root, g.id));
        for (File d : dirs) {
            File[] tmp = d.listFiles((x, n) -> n.endsWith(".tmp"));
            if (tmp != null) for (File f : tmp) if (f.lastModified() < old) f.delete();
        }
    }
}
