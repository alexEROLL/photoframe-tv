package app.photoframe.tv;

import android.service.dreams.DreamService;

/** System screensaver entry point. Any remote button closes it. */
public class PhotoDream extends DreamService {
    private SlideshowView view;

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        view = new SlideshowView(this);
        setContentView(view);
    }

    @Override public void onDreamingStarted() { super.onDreamingStarted(); view.start(); }
    @Override public void onDreamingStopped() { view.stop(); super.onDreamingStopped(); }
}
