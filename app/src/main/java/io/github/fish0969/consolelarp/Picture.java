package io.github.fish0969.consolelarp;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;

/** A picture with a blurred copy of its shape, which is drawn under it as a shadow and a glow. */
final class Picture {

    private static final Paint PAINT = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final RectF BOX = new RectF();

    final Bitmap bitmap;
    private final Bitmap blurred;
    private final int[] offset = new int[2];

    /** Slow because of the blur, so it is made once and not while drawing. */
    Picture(Bitmap bitmap) {
        this.bitmap = bitmap;
        Paint blur = new Paint();
        blur.setMaskFilter(new BlurMaskFilter(bitmap.getHeight() / 11f, BlurMaskFilter.Blur.NORMAL));
        blurred = bitmap.extractAlpha(blur, offset);
        // Pictures are drawn much smaller than they are, and would flicker without this
        bitmap.setHasMipMap(true);
    }

    /** x and y are the middle. Alpha and glow go from 0 to 1, tint can be null. Only for the main thread. */
    void draw(Canvas canvas, float x, float y, float height, float alpha, float glow, ColorFilter tint) {
        float scale = height / bitmap.getHeight();
        float left = x - bitmap.getWidth() * scale / 2, top = y - height / 2;
        float blurLeft = left + offset[0] * scale, blurTop = top + offset[1] * scale;

        BOX.set(blurLeft, blurTop, blurLeft + blurred.getWidth() * scale, blurTop + blurred.getHeight() * scale);
        if (glow > 0) {
            PAINT.setColor(Color.argb((int) (255 * alpha * glow), 255, 255, 255));
            canvas.drawBitmap(blurred, null, BOX, PAINT);
        }
        BOX.offset(0, height * 0.05f);
        PAINT.setColor(Color.argb((int) (70 * alpha), 10, 5, 30));
        canvas.drawBitmap(blurred, null, BOX, PAINT);

        BOX.set(left, top, left + bitmap.getWidth() * scale, top + height);
        PAINT.setColor(Color.argb((int) (255 * alpha), 255, 255, 255));
        PAINT.setColorFilter(tint);
        canvas.drawBitmap(bitmap, null, BOX, PAINT);
        PAINT.setColorFilter(null);
    }
}
