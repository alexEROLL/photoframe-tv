package app.photoframe.tv;

import static org.junit.Assert.*;
import java.io.*;
import java.nio.file.Files;
import org.junit.Test;
import org.robolectric.RuntimeEnvironment;

public class LibraryTest extends BaseTest {
    private static void put(PhotoStore s, String id) throws Exception { s.save(new ByteArrayInputStream(new byte[]{1}), s.fileFor(id)); }

    @Test public void groupsControlTheShow() throws Exception {
        Library.Group b = library.create("Отпуск");
        put(store, "x"); put(store, "y"); put(library.store(b.id), "y"); put(library.store(b.id), "z");
        assertEquals("shared photo counts once", 3, library.active().size());
        library.setOn(b.id, false);
        assertEquals(2, library.active().size());
        library.showOnly(b.id);
        assertEquals(2, library.active().size());
        library.rename(b.id, "Море");
        assertEquals("Море", new Library(RuntimeEnvironment.getApplication()).find(b.id).name);
        assertNotNull(library.existing(store.fileFor("x").getName()));
        library.delete(b.id);
        assertEquals("other group is off", 0, library.active().size());
        assertEquals("its photos survive", 2, store.count());
    }

    @Test public void photosFromOlderVersionsAreKept() throws Exception {
        for (Library.Group g : library.groups()) library.delete(g.id);
        File root = new File(RuntimeEnvironment.getApplication().getFilesDir(), "photos");
        for (int i = 0; i < 7; i++) Files.write(new File(root, i + ".jpg").toPath(), new byte[]{1});
        Library l = new Library(RuntimeEnvironment.getApplication());
        assertEquals("Мои фото", l.groups().get(0).name);
        assertEquals(7, l.active().size());
        assertEquals(1, new Library(RuntimeEnvironment.getApplication()).groups().size());
    }
}
