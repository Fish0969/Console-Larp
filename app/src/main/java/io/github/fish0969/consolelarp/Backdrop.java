package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.PixelFormat;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import java.io.File;
import java.io.IOException;
import java.util.Scanner;
import java.util.concurrent.Executor;

/** The wallpaper of the user behind a menu: a picture or a GIF. The computer puts it on the TV, and makes a big GIF small before. */
final class Backdrop extends ViewGroup {

    /** What the computer wrote into the file "wallpaper": the name of the picture, how dark, and how high. */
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
                if (!line.matches("wallpaper\\.(jpg|png|gif) \\d{1,2} -?\\d{1,3}")) return null;
                String[] words = line.split(" ");
                File file = new File(folder, words[0]);
                return file.isFile() ? new Wish(line, file, Integer.parseInt(words[1]), Integer.parseInt(words[2])) : null;
            } catch (IOException e) {
                Log.w("ConsoleLarp", "The wallpaper cannot be read", e);
                return null;
            }
        }

        /** The next picture gets the same name, so its time and size say whether it is another one. */
        String key() {
            return file.getName() + file.lastModified() + " " + file.length();
        }
    }

    interface Answer {
        /** @param state "loading", "ok" or "failed". The computer waits for these words */
        void tell(Wish wish, String state);
    }

    private final ImageView picture;
    /** Makes the wallpaper darker, or brighter behind a white menu, so that the words can be read. */
    private final View veil;
    private final Executor loader;
    private final Answer answer;
    private Wish wish;
    /** The picture that is loaded, the one that is seen already, and the one that this TV cannot show. */
    private String loaded = "", seen = "", broken = "";
    private int wide = 16, high = 9;

    Backdrop(Context context, Executor loader, Answer answer) {
        super(context);
        this.loader = loader;
        this.answer = answer;
        picture = new ImageView(context);
        picture.setScaleType(ImageView.ScaleType.FIT_XY);
        veil = new View(context);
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
        requestLayout();
        if (wish.key().equals(seen)) {
            lift();
        } else {
            answer.tell(wish, "loading");
            if (!wish.key().equals(loaded)) load();
        }
        return true;
    }

    private void load() {
        unload();
        veil.animate().cancel();
        veil.setAlpha(1);
        String key = loaded = wish.key();
        File file = wish.file;
        loader.execute(() -> {
            Drawable found = decode(file);
            post(() -> {
                if (key.equals(loaded)) arrive(found);
            });
        });
    }

    private void arrive(Drawable found) {
        if (found == null) {
            broken = loaded;
            show(wish, false);
            return;
        }
        wide = found.getIntrinsicWidth();
        high = found.getIntrinsicHeight();
        seen = loaded;
        picture.setImageDrawable(found);
        // Behind pictures with holes, there is nothing else under them
        setBackgroundColor(found.getOpacity() == PixelFormat.OPAQUE ? 0 : 0xFF303030);
        if (Build.VERSION.SDK_INT >= 28 && found instanceof AnimatedImageDrawable) {
            ((AnimatedImageDrawable) found).setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);
            ((AnimatedImageDrawable) found).start();
        }
        requestLayout();
        lift();
    }

    private void lift() {
        veil.animate().alpha(wish.dark / 100f).setDuration(400);
        answer.tell(wish, "ok");
    }

    private void unload() {
        picture.setImageDrawable(null);
        loaded = seen = "";
    }

    /** @return null when it is not a picture. Before Android 9 a GIF stands still */
    private Drawable decode(File file) {
        if (Build.VERSION.SDK_INT >= 28 && file.getName().endsWith(".gif")) {
            try {
                return ImageDecoder.decodeDrawable(ImageDecoder.createSource(file));
            } catch (IOException e) {
                Log.w("ConsoleLarp", "The GIF cannot be shown", e);
                return null;
            }
        }
        // In about the size of the screen, a photo of a camera would need too much memory
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (options.outWidth / options.inSampleSize > 2880 || options.outHeight / options.inSampleSize > 2880) options.inSampleSize *= 2;
        Bitmap bitmap = BitmapFactory.decodeFile(file.getPath(), options);
        return bitmap == null ? null : new BitmapDrawable(getResources(), bitmap);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        veil.layout(0, 0, right - left, bottom - top);
        float[] place = Motion.cover(wide, high, right - left, bottom - top, wish == null ? 0 : wish.height);
        picture.layout(Math.round(place[0]), Math.round(place[1]), Math.round(place[0] + place[2]), Math.round(place[1] + place[3]));
    }
}
