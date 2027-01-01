package app.photoframe.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.View;
import java.io.File;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Endless slideshow used by both the app and the system screensaver. */
final class SlideshowView extends View {
    private static final long FADE = 1500;

    private static final class Slide {
        Bitmap photo, backdrop;
        long shownAt;
        boolean zoomIn;
        int corner;
    }

    private final Prefs prefs;
    private final Library library;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Runnable advance = () -> load(1);
    private ExecutorService loader;
    private List<File> queue = Collections.emptyList();
    private int index = -1, shown = 0;
    private Slide current, previous;
    private boolean running, paused, loading, empty;
    private final long interval;
    private final boolean motion, clock, crop;

    SlideshowView(Context c) {
        super(c);
        prefs = new Prefs(c);
        library = new Library(c);
        interval = prefs.interval() * 1000L;
        motion = prefs.motion();
        clock = prefs.clock();
        crop = prefs.crop();
        setBackgroundColor(Color.BLACK);
        setKeepScreenOn(true);
        text.setColor(Color.WHITE);
        text.setShadowLayer(8, 0, 2, 0xAA000000);
    }

    void start() {
        if (running) return;
        running = true;
        loader = Executors.newSingleThreadExecutor();
        load(1);
    }

    void stop() {
        running = false;
        loading = false;
        main.removeCallbacksAndMessages(null);
        if (loader != null) loader.shutdownNow();
    }

    boolean togglePause() {
        paused = !paused;
        main.removeCallbacks(advance);
        if (!paused) main.postDelayed(advance, interval);
        return paused;
    }

    void step(int dir) { load(dir); }

    private void load(int dir) {
        if (!running || loading) return;
        loading = true;
        main.removeCallbacks(advance);
        final int w = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        final int h = getHeight() > 0 ? getHeight() : getResources().getDisplayMetrics().heightPixels;
        loader.execute(() -> {
            Slide s = null;
            // A damaged file is skipped, at most one full round.
            int attempts = Math.max(1, library.active().size());
            for (int i = 0; i < attempts && s == null; i++) {
                File f = pick(dir);
                if (f == null) break;
                try { s = prepare(f, w, h); } catch (Exception | OutOfMemoryError ignored) { }
            }
            final Slide ready = s;
            main.post(() -> show(ready));
        });
    }

    /** Runs only on the loader thread. Every photo is shown once before any repeats. */
    private File pick(int dir) {
        index += dir;
        if (index < 0) index = Math.max(0, queue.size() - 1);
        if (index >= queue.size()) {
            File last = queue.isEmpty() ? null : queue.get(queue.size() - 1);
            queue = library.active();
            if (prefs.shuffle()) {
                Collections.shuffle(queue);
                if (queue.size() > 1 && queue.get(0).equals(last)) Collections.swap(queue, 0, queue.size() - 1);
            }
            index = 0;
        }
        return queue.isEmpty() ? null : queue.get(index);
    }

    private Slide prepare(File f, int w, int h) throws Exception {
        Slide s = new Slide();
        s.photo = PhotoStore.decode(f, PhotoStore.MAX_W, PhotoStore.MAX_H);
        // Shrinking then enlarging in steps is a cheap blur for the area around portrait photos.
        Bitmap tiny = Bitmap.createScaledBitmap(s.photo, 24, Math.max(1, 24 * s.photo.getHeight() / s.photo.getWidth()), true);
        Bitmap mid = Bitmap.createScaledBitmap(tiny, tiny.getWidth() * 4, tiny.getHeight() * 4, true);
        s.backdrop = Bitmap.createScaledBitmap(mid, mid.getWidth() * 4, mid.getHeight() * 4, true);
        s.photo.prepareToDraw();
        s.backdrop.prepareToDraw();
        return s;
    }

    private void show(Slide s) {
        if (!running) return;
        loading = false;
        empty = s == null;
        if (s == null) {
            main.postDelayed(advance, 5000);
        } else {
            previous = current;
            current = s;
            s.shownAt = SystemClock.uptimeMillis();
            s.zoomIn = shown % 2 == 0;
            // The clock changes corner with each photo: static text wears an OLED panel.
            s.corner = shown++ % 4;
            if (!paused) main.postDelayed(advance, interval);
        }
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (current == null) {
            if (empty) {
                text.setTextAlign(Paint.Align.CENTER);
                text.setTextSize(getHeight() / 24f);
                c.drawText("Нет фото для показа. Добавьте их или включите группу в «Фоторамке».", getWidth() / 2f, getHeight() / 2f, text);
            }
            return;
        }
        long age = SystemClock.uptimeMillis() - current.shownAt;
        float fade = Math.min(1f, age / (float) FADE);
        if (previous != null && fade < 1f) drawSlide(c, previous, 255);
        else previous = null;
        drawSlide(c, current, Math.round(255 * fade));
        if (clock) drawClock(c);
        if (motion || fade < 1f) postInvalidateOnAnimation();
        else if (clock) postInvalidateDelayed(1000);
    }

    private void drawSlide(Canvas c, Slide s, int alpha) {
        float w = getWidth(), h = getHeight();
        float bw = s.photo.getWidth(), bh = s.photo.getHeight();
        float cover = Math.max(w / bw, h / bh), fit = Math.min(w / bw, h / bh);
        // Photos close to the screen shape fill it; others keep their full frame.
        boolean fill = crop || cover / fit < 1.2f;
        float zoom = 1f;
        if (motion) {
            float t = Math.min(1f, (SystemClock.uptimeMillis() - s.shownAt) / (float) (interval + FADE * 2));
            zoom = 1f + 0.08f * (s.zoomIn ? t : 1f - t);
        }
        if (!fill) {
            place(s.backdrop, w, h, Math.max(w / s.backdrop.getWidth(), h / s.backdrop.getHeight()) * 1.1f);
            paint.setAlpha(alpha);
            c.drawBitmap(s.backdrop, null, rect, paint);
            c.drawColor(Color.argb(alpha * 110 / 255, 0, 0, 0));
        }
        // A framed photo only shrinks from its full size, so its edges are never cut.
        place(s.photo, w, h, fill ? cover * zoom : fit * zoom / (motion ? 1.08f : 1f));
        paint.setAlpha(alpha);
        c.drawBitmap(s.photo, null, rect, paint);
    }

    private void place(Bitmap b, float w, float h, float scale) {
        float dw = b.getWidth() * scale, dh = b.getHeight() * scale;
        rect.set((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2);
    }

    private void drawClock(Canvas c) {
        Date now = new Date();
        float size = getHeight() / 13f, m = getHeight() / 16f;
        boolean right = current.corner == 1 || current.corner == 2, top = current.corner >= 2;
        float x = right ? getWidth() - m : m;
        float y = top ? m + size : getHeight() - m - size * 0.6f;
        text.setTextAlign(right ? Paint.Align.RIGHT : Paint.Align.LEFT);
        text.setAlpha(210);
        text.setTextSize(size);
        c.drawText(DateFormat.getTimeFormat(getContext()).format(now), x, y, text);
        text.setTextSize(size * 0.4f);
        c.drawText(DateFormat.format("EEEE, d MMMM", now).toString(), x, y + size * 0.6f, text);
        text.setAlpha(255);
    }
}
