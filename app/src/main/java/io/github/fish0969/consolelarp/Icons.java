package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;

import java.util.HashMap;
import java.util.Map;

/** Makes the flat white icons look like glass. The icons are from Phosphor Icons, see assets/licenses. */
final class Icons {

    /** In the order of the columns in Apps. */
    static final int[] COLUMNS = {R.drawable.icon_home, R.drawable.icon_settings, R.drawable.icon_photos,
            R.drawable.icon_music, R.drawable.icon_video, R.drawable.icon_games, R.drawable.icon_network,
            R.drawable.icon_apps};

    // Tinted glass, from top to bottom. The first two digits say how solid it is
    private static final int[] COLUMN_GLASS = {0xCC90C6D6, 0xCC7FBDCF, 0xD892C8D8};
    // The small wrench of the settings pages is in the upper part, so that is thinner
    private static final int[] PAGE_GLASS = {0xB078ACCB, 0xB06CA5C9, 0xDC78AED0};

    private static final Map<Integer, Picture> MADE = new HashMap<>();

    /** Making one is slow, so each is made only once. */
    static synchronized Picture load(Context context, int icon) {
        return MADE.computeIfAbsent(icon, id -> make(context, id, PAGE_GLASS));
    }

    static Picture column(Context context, int kind) {
        return make(context, COLUMNS[kind], COLUMN_GLASS);
    }

    private static Picture make(Context context, int icon, int[] colours) {
        Bitmap shape = BitmapFactory.decodeResource(context.getResources(), icon);
        int width = shape.getWidth(), height = shape.getHeight();
        Bitmap glass = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(glass);
        canvas.drawBitmap(shape, 0, 0, null);

        Paint paint = new Paint();
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        paint.setShader(new LinearGradient(0, height * 0.1f, 0, height * 0.9f,
                colours, new float[]{0, 0.4f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);

        // Light on the upper edges and shade on the lower ones make it look thick
        canvas.drawBitmap(edge(shape, height / 60f, 0x70FFFFFF), 0, 0, null);
        canvas.drawBitmap(edge(shape, -height / 60f, 0x40205070), 0, 0, null);
        return new Picture(glass);
    }

    /** What is left of a shape when the same shape is cut out of it a bit further down or up. */
    private static Bitmap edge(Bitmap shape, float down, int colour) {
        Bitmap edge = Bitmap.createBitmap(shape.getWidth(), shape.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(edge);
        canvas.drawBitmap(shape, 0, 0, null);
        Paint cut = new Paint(Paint.FILTER_BITMAP_FLAG);
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        canvas.drawBitmap(shape, 0, down, cut);
        canvas.drawColor(colour, PorterDuff.Mode.SRC_IN);
        return edge;
    }

    private Icons() {
    }
}
