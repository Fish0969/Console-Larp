package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.util.Log;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import java.io.File;
import java.io.IOException;
import java.util.Scanner;
import java.util.concurrent.Executor;

/** The wallpaper of the user behind a menu: a film without its sound, or a picture. The computer puts it on the TV. */
final class Backdrop extends ViewGroup implements SurfaceHolder.Callback {

    /** What the computer wrote into the file "wallpaper": the name of the film or picture, how dark, and how high. */
    static final class Wish {
        final String line;
        final File file;
        final int dark, height;

        private Wish(String line, File file, int dark, int height) {
            this.line = line;
            this.file = file;
            this.dark = dark;
            this.height = height;
        }

        /** @return null when there is no wallpaper, or when it is written down in a way we do not know */
        static Wish read(File folder) {
            File note = new File(folder, "wallpaper");
            if (folder == null || !note.isFile()) return null;
            try (Scanner text = new Scanner(note, "UTF-8")) {
                String line = text.hasNextLine() ? text.nextLine().trim() : "";
                if (!line.matches("wallpaper\\.\\w{3,4} \\d{1,2} -?\\d{1,3}")) return null;
                String[] words = line.split(" ");
                File file = new File(folder, words[0]);
                return file.isFile() ? new Wish(line, file, Integer.parseInt(words[1]), Integer.parseInt(words[2])) : null;
            } catch (IOException e) {
                Log.w("ConsoleLarp", "The wallpaper cannot be read", e);
                return null;
            }
        }

        boolean isPicture() {
            return file.getName().matches(".*\\.(jpe?g|png)");
        }

        /** The next film gets the same name, so its time and size say whether it is another one. */
        String key() {
            return file.getName() + file.lastModified() + " " + file.length();
        }
    }

    interface Answer {
        /** @param state "loading", "ok" or "failed". The computer waits for these words */
        void tell(Wish wish, String state);
    }

    private final SurfaceView film;
    private final ImageView picture;
    /** Makes the wallpaper darker, or brighter behind a white menu, so that the words can be read. */
    private final View veil;
    private final Executor loader;
    private final Answer answer;
    private MediaPlayer player;
    private Wish wish;
    /** The film or picture that is loaded, the one that is seen already, and the one that this TV cannot show. */
    private String loaded = "", seen = "", broken = "";
    private boolean hasSurface;
    private int wide = 16, high = 9;

    Backdrop(Context context, Executor loader, Answer answer) {
        super(context);
        this.loader = loader;
        this.answer = answer;
        film = new SurfaceView(context);
        film.getHolder().addCallback(this);
        picture = new ImageView(context);
        picture.setScaleType(ImageView.ScaleType.FIT_XY);
        veil = new View(context);
        addView(film);
        addView(picture);
        addView(veil);
        setVisibility(GONE);
    }

    /**
     * @param wish   what to show, or null for nothing
     * @param bright whether the menu is a white one
     * @return whether there is something to see
     */
    boolean show(Wish wish, boolean bright) {
        boolean works = wish != null && !wish.key().equals(broken);
        this.wish = works ? wish : null;
        setVisibility(works ? VISIBLE : GONE);
        if (!works) {
            unload();
            if (wish != null) answer.tell(wish, "failed");
            return false;
        }
        veil.setBackgroundColor(bright ? Color.WHITE : Color.BLACK);
        film.setVisibility(wish.isPicture() ? GONE : VISIBLE);
        picture.setVisibility(wish.isPicture() ? VISIBLE : GONE);
        requestLayout();
        if (wish.key().equals(seen)) {
            lift();
        } else {
            answer.tell(wish, "loading");
            if (!wish.key().equals(loaded)) unload();
            load();
        }
        return true;
    }

    private void load() {
        if (wish == null || !loaded.isEmpty()) return;
        veil.animate().cancel();
        veil.setAlpha(1);
        String key = wish.key();
        if (wish.isPicture()) {
            loaded = key;
            File file = wish.file;
            loader.execute(() -> {
                Bitmap bitmap = decode(file);
                post(() -> {
                    if (!key.equals(loaded)) return;
                    if (bitmap == null) {
                        fail(null);
                        return;
                    }
                    picture.setImageBitmap(bitmap);
                    arrive(bitmap.getWidth(), bitmap.getHeight());
                });
            });
        } else if (hasSurface) {
            loaded = key;
            play();
        }
    }

    private void play() {
        MediaPlayer mine = player = new MediaPlayer();
        mine.setOnPreparedListener(player -> {
            player.setVolume(0, 0);
            player.setLooping(true);
            player.start();
        });
        mine.setOnInfoListener((player, what, extra) -> {
            if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) arrive(player.getVideoWidth(), player.getVideoHeight());
            // Some TVs go on with only the sound when a film is too much for them
            else if (what == MediaPlayer.MEDIA_INFO_VIDEO_NOT_PLAYING) post(() -> fail(mine));
            return true;
        });
        mine.setOnErrorListener((player, what, extra) -> {
            Log.w("ConsoleLarp", "The wallpaper does not play: " + what + ", " + extra);
            // Not from inside of its own call
            post(() -> fail(mine));
            return true;
        });
        try {
            mine.setDisplay(film.getHolder());
            mine.setDataSource(wish.file.getPath());
            mine.prepareAsync();
        } catch (IOException | IllegalStateException e) {
            Log.w("ConsoleLarp", "The wallpaper does not open", e);
            post(() -> fail(mine));
        }
    }

    /** The first picture is there. A film may say this again when it starts from its beginning. */
    private void arrive(int wide, int high) {
        if (wish == null || wide <= 0 || high <= 0 || seen.equals(loaded)) return;
        this.wide = wide;
        this.high = high;
        seen = loaded;
        requestLayout();
        lift();
    }

    private void lift() {
        veil.animate().alpha(wish.dark / 100f).setDuration(400);
        answer.tell(wish, "ok");
    }

    /** @param which the player that has a problem, it may be an old one meanwhile, or null for a picture */
    private void fail(MediaPlayer which) {
        if (wish == null || loaded.isEmpty() || which != player) return;
        broken = loaded;
        show(wish, false);
    }

    private void unload() {
        if (player != null) player.release();
        player = null;
        picture.setImageBitmap(null);
        loaded = seen = "";
    }

    /** In about the size of the screen, a photo of a camera would need too much memory. */
    private static Bitmap decode(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (options.outWidth / options.inSampleSize > 2880 || options.outHeight / options.inSampleSize > 2880) options.inSampleSize *= 2;
        return BitmapFactory.decodeFile(file.getPath(), options);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        veil.layout(0, 0, right - left, bottom - top);
        float[] place = Motion.cover(wide, high, right - left, bottom - top, wish == null ? 0 : wish.height);
        for (View view : new View[]{film, picture}) {
            view.layout(Math.round(place[0]), Math.round(place[1]), Math.round(place[0] + place[2]), Math.round(place[1] + place[3]));
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        hasSurface = true;
        load();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int wide, int high) {
    }

    /** Also when an app covers the menu. Many TVs can play only one film at a time, so it has to stop then. */
    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        hasSurface = false;
        if (player != null) unload();
    }
}
