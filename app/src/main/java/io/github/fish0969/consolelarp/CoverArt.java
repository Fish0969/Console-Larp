package io.github.fish0969.consolelarp;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/** The living background of CoverMenu: the picture of an app under moving silk, or big shapes that float over blue. */
final class CoverArt {

    // Looks: change these freely
    /** The blue of the first page: where the light is, and the far corners. */
    private static final int LIGHT_BLUE = 0xFF3A78FF, BLUE = 0xFF1636C8, DEEP_BLUE = 0xFF0A1466;
    /** The colour when an app has none, because it is black and white. */
    private static final int PLAIN = 0xFF2450C8;
    /** The sheets of silk: how steep (down, sideways), how bent, where, and how bright. */
    private static final float[][] SHEETS = {
            {1.3f, 0.8f, 0.45f, 0.2f, 0.5f}, {1.9f, 0.5f, 0.57f, 1.7f, 0.42f}, {2.7f, 1.4f, 0.69f, 3.1f, 0.3f}
    };
    /**
     * The shapes that float, from far to near: which one of SOLIDS, how far from the middle of the screen, how high,
     * how big, how much it is turned, how clear it is, and how far it floats.
     */
    private static final float[][] FLOATING = {
            {1, 560, 150, 150, 20, 0.5f, 14}, {3, -330, 345, 120, -30, 0.55f, 16}, {0, 40, 215, 130, 12, 0.6f, 18},
            {2, 690, 560, 470, -14, 0.9f, 22}, {4, 130, 770, 420, 10, 0.9f, 20}, {1, 330, 420, 400, -16, 1, 30},
            {0, -110, 480, 250, 14, 1, 34}, {3, 800, 330, 260, 24, 1, 38}
    };
    /** How many dots of light are in the air. */
    private static final int DUST = 16;

    /** How big the pictures are that are stretched over the screen. */
    private static final int WIDE = 384, HIGH = 216;
    private static final int SOLID = 480;

    /** The picture of an app: how high it is, and how round its corners are. */
    private static final int CARD = 400, ROUND = 22;

    /** What belongs to one app: its colours for the whole screen, and its picture as a card. */
    static final class Look {
        private final Bitmap colours, picture;

        Look(Bitmap colours, Bitmap picture) {
            this.colours = colours;
            this.picture = picture;
        }
    }

    /** A soft light, only its shape: the colour comes from the paint. */
    final Bitmap glow = drawGlow().extractAlpha();
    private final Bitmap silk = drawSilk(), shade = drawShade();
    private final Bitmap[] solids = {
            drawSolid(1, 0, 0.42f, 0.18f, 0xFF4E78F0, 0xFFB4C8FF), drawSolid(0.62f, 38, 0.6f, 0.18f, 0xFF2A4AC8, 0xFF5E86F2),
            drawSolid(0.62f, 24, 0.5f, 0.22f, 0xFF1C36A4, 0xFF3F6BEE), drawPill(), drawRing()
    };
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();

    private final Look blue = new Look(drawBlue(), null);
    private Look look = blue, before = blue;
    /** How far the new look has come, and how much the shapes are there, from 0 to 1. */
    private float seen = 1, floating = 1;

    /** Changes softly to another app, or to the blue with the shapes when it is null. */
    void show(Look next) {
        before = look;
        look = next == null ? blue : next;
        seen = before == look ? 1 : 0;
    }

    boolean isReady() {
        return seen == 1;
    }

    /** @return whether it still changes */
    boolean animate(float seconds) {
        seen = Math.min(1, seen + seconds * 2);
        floating = Math.max(0, Math.min(1, floating + (look == blue ? seconds : -seconds) * 2));
        return seen < 1 || floating > 0 && floating < 1;
    }

    /**
     * @param aside from 0 to 1: the shapes make place while the cards are used
     * @param left  where the picture of the app may begin, right of its name
     * @param clear less than 1 when something lies over it, then the picture goes away
     */
    void draw(Canvas canvas, float width, long now, float aside, float left, float clear) {
        float time = now % 3_600_000 / 1000f;
        float x = wave(time, 41, 0), y = wave(time, 29, 1);
        if (seen < 1) drawColours(canvas, before, width, x, y, 1);
        drawColours(canvas, look, width, x, y, soft(seen));

        // Two sheets of silk that pass each other, so the light is never twice the same
        see(1 - 0.35f * floating);
        put(canvas, silk, -90 + 90 * x, -60 + 55 * y, width + 90 + 90 * x, 1140 + 55 * y);
        see(0.5f - 0.2f * floating);
        put(canvas, silk, width + 200 + 160 * y, -120 + 100 * x, -200 + 160 * y, 1240 + 100 * x);

        if (floating > 0) drawFloating(canvas, width, time, soft(floating), aside);
        drawDust(canvas, width, time);
        see(1 - 0.4f * floating);
        put(canvas, shade, 0, 0, width, 1080);
        // Over everything, so the colours of the app stay as they are
        if (seen < 0.5f) drawPicture(canvas, before, width, time, left, clear * (1 - 2 * seen));
        else drawPicture(canvas, look, width, time, left, clear * (2 * seen - 1));
    }

    private void drawColours(Canvas canvas, Look one, float width, float x, float y, float alpha) {
        see(alpha);
        put(canvas, one.colours, -60 + 60 * x, -40 + 40 * y, width + 60 + 60 * x, 1120 + 40 * y);
    }

    /** The card with the picture floats over its shadow, and breathes a bit: it comes nearer and goes away again. */
    private void drawPicture(Canvas canvas, Look one, float width, float time, float left, float alpha) {
        if (one.picture == null || alpha <= 0) return;
        float shape = one.picture.getHeight() / (float) one.picture.getWidth();
        float wide = Math.min(width - left - 120, CARD / shape) * (0.98f + 0.02f * wave(time, 31, 1)), high = wide * shape;
        float x = (left + width - 60) / 2 + 16 * wave(time, 37, 0) + 50 * (1 - alpha), y = 500 + 12 * wave(time, 23, 2);
        paint.setColor(Menu.fade(0xD0000410, alpha));
        put(canvas, glow, x - wide * 0.8f, y - high * 0.62f, x + wide * 0.8f, y + high * 0.98f);
        see(alpha);
        put(canvas, one.picture, x - wide / 2, y - high / 2, x + wide / 2, y + high / 2);
    }

    private void drawFloating(Canvas canvas, float width, float time, float alpha, float aside) {
        for (int i = 0; i < FLOATING.length; i++) {
            float[] one = FLOATING[i];
            float size = one[3], far = one[6];
            canvas.save();
            canvas.translate(width / 2 + one[1] + far * wave(time, 19 + 3 * i, i) + far * 2 * aside,
                    one[2] + far * 0.8f * wave(time, 15 + 2 * i, i * 2) - far * aside);
            canvas.rotate(one[4] + 9 * wave(time, 27 + 2 * i, i));
            see(alpha * one[5]);
            put(canvas, solids[(int) one[0]], -size / 2, -size / 2, size / 2, size / 2);
            canvas.restore();
        }
    }

    /** Small lights that rise slowly. Everything about them comes from their number. */
    private void drawDust(Canvas canvas, float width, float time) {
        for (int i = 0; i < DUST; i++) {
            float way = part(i * 0.618f + time / (34 + i % 5 * 9));
            float x = width * part(i * 0.379f) + 50 * wave(time, 13 + i % 4 * 3, i), y = 1080 * (1.05f - 1.1f * way);
            float size = 5 + i % 4 * 5;
            see((0.16f + 0.3f * part(i * 0.271f)) * (float) Math.sin(Math.PI * way));
            put(canvas, glow, x - size, y - size, x + size, y + size);
        }
    }

    /** Goes up and down between -1 and 1, once in so many seconds. */
    private static float wave(float time, float seconds, float start) {
        return (float) Math.sin(time * 2 * Math.PI / seconds + start * 1.7);
    }

    private static float part(float number) {
        return number - (float) Math.floor(number);
    }

    static float soft(float amount) {
        float a = Math.max(0, Math.min(1, amount));
        return a * a * (3 - 2 * a);
    }

    private void see(float alpha) {
        paint.setColor(Menu.fade(Color.WHITE, alpha));
    }

    private void put(Canvas canvas, Bitmap picture, float left, float top, float right, float bottom) {
        box.set(left, top, right, bottom);
        canvas.drawBitmap(picture, null, box, paint);
    }

    // ---- The look of an app, made when it is chosen ----

    static Look lookOf(Bitmap picture) {
        // The corners of icons are often empty, so look further inside
        int cut = Menu.isBanner(picture) ? 0 : picture.getHeight() / 5;
        Bitmap part = Bitmap.createBitmap(picture, cut, cut, picture.getWidth() - 2 * cut, picture.getHeight() - 2 * cut);
        part = Bitmap.createScaledBitmap(part, 128, 72, true);
        part = Bitmap.createScaledBitmap(part, 48, 27, true);
        return new Look(stretch(colour(Bitmap.createScaledBitmap(part, 16, 9, true), part)), card(picture));
    }

    /** Step by step, that is softer than all at once. */
    private static Bitmap stretch(Bitmap small) {
        for (int size = 32; size <= 256; size *= 2) small = Bitmap.createScaledBitmap(small, size, size * 9 / 16, true);
        return small;
    }

    /** The whole picture of the app. A wide one gets round corners and a thin line of light, icons have their own shape. */
    private static Bitmap card(Bitmap picture) {
        Bitmap big = Bitmap.createScaledBitmap(picture, CARD * picture.getWidth() / picture.getHeight(), CARD, true);
        if (!Menu.isBanner(picture)) return big;
        Bitmap card = Bitmap.createBitmap(big.getWidth(), CARD, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(card);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(big, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(1, 1, big.getWidth() - 1, CARD - 1, ROUND, ROUND, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setShader(new LinearGradient(0, 0, 0, CARD, 0x80FFFFFF, 0x24FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(2, 2, big.getWidth() - 2, CARD - 2, ROUND - 1, ROUND - 1, paint);
        return card;
    }

    /**
     * Makes the few pixels of an app rich: everything grey or white gets the main colour, darker and lighter.
     *
     * @param part the same picture with more pixels, where a small sign in a strong colour is not lost yet
     */
    private static Bitmap colour(Bitmap small, Bitmap part) {
        int[] all = new int[16 * 9], more = new int[part.getWidth() * part.getHeight()];
        small.getPixels(all, 0, 16, 0, 0, 16, 9);
        part.getPixels(more, 0, part.getWidth(), 0, 0, part.getWidth(), part.getHeight());
        float[] main = new float[3], hsv = new float[3];
        float sum = 4;
        for (int shift = 0; shift < 3; shift++) main[shift] = sum * (PLAIN >> shift * 8 & 255);
        for (int c : more) {
            Color.colorToHSV(c, hsv);
            float strong = hsv[1] * hsv[1] * hsv[2] * hsv[2];
            sum += strong;
            for (int i = 0; i < 3; i++) main[i] += strong * (c >> i * 8 & 255);
        }
        Color.colorToHSV(Color.rgb((int) (main[2] / sum), (int) (main[1] / sum), (int) (main[0] / sum)), hsv);
        float hue = hsv[0];
        hsv[1] = Math.max(0.72f, Math.min(1, hsv[1] * 1.15f));
        // Nearly the same hue, or a green app gets a blue corner
        hsv[2] = 0.6f;
        hsv[0] = (hue + 352) % 360;
        int dark = Color.HSVToColor(hsv);
        hsv[2] = 0.95f;
        hsv[0] = (hue + 6) % 360;
        int light = Color.HSVToColor(hsv);
        for (int i = 0; i < all.length; i++) {
            Color.colorToHSV(all[i], hsv);
            float own = 0.5f * Math.min(1, hsv[1] * 1.4f), side = 0.5f + 0.5f * (float) Math.sin(i % 16 * 0.42 + i / 16 * 0.28 - 1.2);
            all[i] = mix(mix(dark, light, side), all[i], own);
        }
        return picture(all, 16, 9);
    }

    private static int mix(int from, int to, float amount) {
        int out = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) {
            out |= (int) Menu.mix(from >> shift & 255, to >> shift & 255, amount) << shift;
        }
        return out;
    }

    private static Bitmap picture(int[] pixels, int wide, int high) {
        Bitmap bitmap = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(pixels, 0, wide, 0, 0, wide, high);
        return bitmap;
    }

    // ---- Pictures that are made once ----

    private static Bitmap drawBlue() {
        int[] all = new int[16 * 9];
        for (int i = 0; i < all.length; i++) {
            float x = i % 16 / 15f, y = i / 16 / 8f;
            float light = (float) Math.exp(-(x - 0.3f) * (x - 0.3f) / 0.09 - (y - 0.36f) * (y - 0.36f) / 0.1);
            all[i] = mix(mix(BLUE, DEEP_BLUE, soft(0.75f * x + 0.7f * y - 0.35f)), LIGHT_BLUE, 0.75f * light);
        }
        return stretch(picture(all, 16, 9));
    }

    /** Light and shadow of silk: black where it is dark, and a bit of white where the light is strong. */
    private static Bitmap drawSilk() {
        int[] pixels = new int[WIDE * HIGH];
        int random = 1;
        for (int i = 0; i < pixels.length; i++) {
            float x = (i % WIDE + 0.5f) / HIGH, y = (i / WIDE + 0.5f) / HIGH;
            double bend = 0.8 * Math.sin(x * 1.7 + y * 1.1) + 0.35 * Math.sin(x * 4.1 - y * 3.1 + 1);
            double bright = 0.42 + 0.8 * Math.exp(-(x - 1.2) * (x - 1.2) / 0.4 - (y - 0.45) * (y - 0.45) / 0.2);
            for (float[] sheet : SHEETS) {
                double away = sheet[0] * y - sheet[1] * x + bend * sheet[2] + sheet[3];
                float inside = (float) (away - Math.floor(away));
                bright += sheet[4] * Math.exp(-3.2 * inside) * soft(inside / 0.08f);
            }
            // A bit of chance before rounding, so that dark parts never show steps
            random = random * 1664525 + 1013904223;
            float chance = (random >>> 16) / 65536f;
            pixels[i] = bright > 1 ? (int) Math.min(255, (bright - 1) * 100 + chance) << 24 | 0xFFFFFF
                    : (int) ((1 - bright) * 235 + chance) << 24;
        }
        return picture(pixels, WIDE, HIGH);
    }

    /** Dark where the words are: on the left, and at the upper and the lower edge. */
    private static Bitmap drawShade() {
        int[] pixels = new int[WIDE * HIGH / 4];
        int random = 1;
        for (int i = 0; i < pixels.length; i++) {
            float x = (i % (WIDE / 2) + 0.5f) / (WIDE / 2), y = (i / (WIDE / 2) + 0.5f) / (HIGH / 2);
            float clear = Menu.mix(0.22f, 1, soft(x / 0.55f)) * Menu.mix(0.45f, 1, soft(y / 0.35f)) * Menu.mix(0.2f, 1, soft((1 - y) / 0.4f));
            random = random * 1664525 + 1013904223;
            pixels[i] = (int) ((1 - clear) * 254 + (random >>> 16) / 65536f) << 24;
        }
        return picture(pixels, WIDE / 2, HIGH / 2);
    }

    /**
     * A thick plate with round corners and edges that is seen from the side: many layers from the bottom to the top.
     *
     * @param corner 1 for a disc
     * @param turn   how it lies, in degrees
     * @param flat   1 when it is seen from above, less from the side
     * @param thick  as a part of the picture
     */
    private static Bitmap drawSolid(float corner, float turn, float flat, float thick, int top, int side) {
        float half = SOLID * 0.36f, middle = SOLID / 2f, high = SOLID * thick, round = high * 0.42f;
        Bitmap bitmap = Bitmap.createBitmap(SOLID, SOLID, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int dark = mix(side, 0xFF060B30, 0.82f);
        Shader wall = new LinearGradient(middle - 1.25f * half, 0, middle + 1.25f * half, 0,
                new int[]{mix(side, dark, 0.5f), side, mix(side, dark, 0.55f), dark, mix(side, dark, 0.75f), mix(side, dark, 0.3f), dark},
                new float[]{0, 0.16f, 0.36f, 0.6f, 0.78f, 0.92f, 1}, Shader.TileMode.CLAMP);
        Shader roof = new LinearGradient(0, middle - half * flat, SOLID, middle + half * flat,
                new int[]{mix(top, Color.WHITE, 0.3f), top, mix(top, 0xFF040824, 0.5f)}, new float[]{0.1f, 0.5f, 0.95f}, Shader.TileMode.CLAMP);
        Shader shine = new LinearGradient(0, 0, SOLID, SOLID * 0.6f, 0xFFFFFFFF, 0x28FFFFFF, Shader.TileMode.CLAMP);
        Path path = new Path();
        Matrix lay = new Matrix();
        for (float up = 0; up <= high; ) {
            // At the lower and the upper edge every layer is a bit smaller, like a quarter of a circle
            float bend = Math.max(0, 1 - Math.min(up, high - up) / round), size = half - round * 0.8f * (1 - (float) Math.sqrt(1 - bend * bend));
            path.rewind();
            path.addRoundRect(-size, -size, size, size, corner * size, corner * size, Path.Direction.CW);
            lay.reset();
            lay.postRotate(turn);
            lay.postScale(1.25f, 1.25f * flat);
            lay.postTranslate(middle, middle + high / 2 - up);
            path.transform(lay);
            layer(canvas, path, paint, wall, 1);
            boolean upper = bend > 0 && up > high / 2;
            if (upper) {
                // From the wall to the roof, and the light is where it bends
                float over = (float) (Math.asin(bend) * 2 / Math.PI);
                layer(canvas, path, paint, roof, over);
                layer(canvas, path, paint, shine, 0.4f * (float) Math.pow(Math.sin(over * Math.PI), 2));
            }
            // Only the bent edge that is seen needs thin layers
            up += upper ? 1 : 4;
        }
        layer(canvas, path, paint, roof, 1);
        bitmap.setHasMipMap(true);
        return bitmap;
    }

    private static void layer(Canvas canvas, Path path, Paint paint, Shader colours, float alpha) {
        paint.setShader(colours);
        paint.setAlpha((int) (255 * alpha));
        canvas.drawPath(path, paint);
    }

    private static Bitmap drawPill() {
        Bitmap bitmap = Bitmap.createBitmap(SOLID, SOLID, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float middle = SOLID / 2f, half = SOLID * 0.17f, end = SOLID * 0.46f;
        paint.setShader(new LinearGradient(0, middle - half, 0, middle + half,
                new int[]{0xFF7FA2FF, 0xFFD4E0FF, 0xFF5A83F0, 0xFF1E3AA8, 0xFF0C1756, 0xFF223E9E},
                new float[]{0, 0.18f, 0.42f, 0.66f, 0.88f, 1}, Shader.TileMode.CLAMP));
        new Canvas(bitmap).drawRoundRect(middle - end, middle - half, middle + end, middle + half, half, half, paint);
        bitmap.setHasMipMap(true);
        return bitmap;
    }

    /** A thick ring that lies on its side, like a tyre: thinner and lighter layer on layer. */
    private static Bitmap drawRing() {
        Bitmap bitmap = Bitmap.createBitmap(SOLID, SOLID, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        float middle = SOLID / 2f, wide = SOLID * 0.36f, high = SOLID * 0.17f, thick = SOLID * 0.19f;
        for (int i = 0; i <= 24; i++) {
            float up = i / 24f;
            paint.setStrokeWidth(thick * (float) Math.sqrt(1 - up * up * 0.98f));
            paint.setShader(new LinearGradient(middle - wide, 0, middle + wide, 0,
                    new int[]{mix(0xFF1B3190, 0xFFA9C1FF, up), mix(0xFF0B1550, 0xFF3C66E8, up), mix(0xFF060C34, 0xFF1D3CB4, up)}, null, Shader.TileMode.CLAMP));
            float y = middle - up * thick * 0.24f;
            canvas.drawOval(middle - wide, y - high, middle + wide, y + high, paint);
        }
        bitmap.setHasMipMap(true);
        return bitmap;
    }

    private static Bitmap drawGlow() {
        Bitmap bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        Menu.cover(new Canvas(bitmap), 64, 64, new RadialGradient(32, 32, 32, new int[]{0xFFFFFFFF, 0x80FFFFFF, 0x26FFFFFF, 0x00FFFFFF},
                new float[]{0, 0.35f, 0.7f, 1}, Shader.TileMode.CLAMP), null);
        return bitmap;
    }
}
