package app.photoframe.tv;

import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One folder of photos in private app storage, so the slideshow never depends on the network. */
final class PhotoStore {
    /** 20% above the 1080p UI surface: leaves room for the slow zoom. */
    static final int MAX_W = 2304, MAX_H = 1296;
    private static final long KEEP_FREE = 500L << 20;
    private final File dir;

    PhotoStore(File dir) {
        this.dir = dir;
        dir.mkdirs();
    }

    List<File> list() {
        List<File> out = new ArrayList<>();
        File[] all = dir.listFiles();
        if (all != null) for (File f : all) if (f.getName().endsWith(".jpg")) out.add(f);
        sort(out);
        return out;
    }

    /** Oldest first. Times are read once: a file changing mid-sort would break the comparison. */
    static void sort(List<File> files) {
        Map<File, Long> time = new HashMap<>();
        for (File f : files) time.put(f, f.lastModified());
        files.sort(Comparator.comparing(time::get));
    }

    int count() { return list().size(); }

    File fileFor(String id) { return new File(dir, sha1(id.getBytes()) + ".jpg"); }

    File temp() throws IOException { return File.createTempFile("incoming", ".tmp", dir); }

    void requireSpace() throws IOException {
        if (dir.getUsableSpace() < KEEP_FREE) throw new IOException("На телевизоре заканчивается память");
    }

    /** Saves a stream atomically, so an interrupted download never leaves half a photo. */
    void save(InputStream in, File target) throws IOException {
        requireSpace();
        File tmp = temp();
        try {
            try (OutputStream out = new FileOutputStream(tmp)) { copy(in, out); }
            if (!tmp.renameTo(target)) throw new IOException("Не удалось сохранить файл");
        } finally { tmp.delete(); }
    }

    /** Re-encodes an uploaded original to screen size; throws if it is not an image. */
    void importOriginal(File original, String id) throws IOException {
        requireSpace();
        File target = fileFor(id);
        if (target.exists()) return;
        Bitmap b = decode(original, MAX_W, MAX_H);
        File tmp = temp();
        try {
            try (OutputStream out = new FileOutputStream(tmp)) {
                if (!b.compress(Bitmap.CompressFormat.JPEG, 90, out)) throw new IOException("Ошибка сжатия");
            }
            if (!tmp.renameTo(target)) throw new IOException("Не удалось сохранить файл");
        } finally { tmp.delete(); b.recycle(); }
    }

    /** Decodes to fit within the box, never enlarging. ImageDecoder applies EXIF rotation itself. */
    static Bitmap decode(File f, int maxW, int maxH) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(f), (d, info, src) -> {
            int w = info.getSize().getWidth(), h = info.getSize().getHeight();
            float s = Math.min(1f, Math.min(maxW / (float) w, maxH / (float) h));
            d.setTargetSize(Math.max(1, Math.round(w * s)), Math.max(1, Math.round(h * s)));
            d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
    }

    static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[65536];
        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    }

    static String sha1(byte[] data) {
        try {
            return String.format("%040x", new BigInteger(1, MessageDigest.getInstance("SHA-1").digest(data)));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
