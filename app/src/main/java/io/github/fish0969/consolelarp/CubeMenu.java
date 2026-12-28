package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/**
 * A black screen with a ring of small lights beside a list of words. Behind every word is a grey room,
 * where the apps are solid blocks and the chosen one turns in a soft light.
 */
final class CubeMenu extends Menu {

    // Looks: change these freely
    private static final int WORD = 0xFF6E6E6E, CHOSEN_WORD = 0xFF43C0FF, WORD_GLOW = 0xFF0A5C94;
    private static final int TITLE = 0xFFBEBEBC, TITLE_EDGE = 0xA0303030, NAME = 0xFFEAEA1E, NAME_EDGE = 0x90202008;
    private static final int HINT = 0xFFD0D0D0, DISC = 0xFF2B2B2E, OK = 0xFFA3A6EE, BACK = 0xFFE07474, TRAIL = 0xFF4A50C0;
    // The first page, measured from the middle of the screen
    private static final float RING_X = -124, RING = 180, LIGHT = 64, LIST_X = 269, LIST_Y = 565, WORD_SIZE = 70, WORD_GAP = 77;
    private static final int LIGHTS = 7, PLACES = 8; // one place in the ring stays empty
    // The room between the two black bars
    private static final float TOP = 135, BOTTOM = 944, SIDE = 90, TITLE_Y = 189, SMALL_Y = 243;
    private static final float TITLE_SIZE = 54, SMALL_SIZE = 38, NAME_SIZE = 50, HINT_SIZE = 50, HINT_Y = 1004;
    // The blocks: how high, how deep a wide one is, how much bigger the chosen one gets, and up to three alone
    private static final float HIGH = 184, FLAT = 62, GROW = 0.18f, FEW = 1.3f, GAP_X = 336, GAP_Y = 298, FIRST_Y = 446;
    private static final int ROWS = 2;
    /** How far the chosen one turns, how long that takes, and how much every block is seen from above. */
    private static final float SWING = 0.62f, SWING_MS = 1500, ABOVE = 0.4f;

    /** The corners of the room: top left, top right, bottom left, bottom right. */
    private static final int[] ROOM = {0xFF919191, 0xFF38382F, 0xFF6A6A6A, 0xFF1D1D15};

    /** The names of the lists on the first page. */
    private final List<String> words = new ArrayList<>();
    private final Map<Apps.Item, Bitmap> colours = new HashMap<>();
    private final Map<String, Integer> pages;

    private final PorterDuffXfermode light = new PorterDuffXfermode(PorterDuff.Mode.ADD);
    private final Bitmap lamp = drawGlow(new int[]{0xFFD2DEE8, 0xFF9CB2C2, 0xFF3C5C72, 0xFF162E3E, 0xFF0A1822, 0xFF050B11, 0xFF020508, Color.BLACK});
    private final Bitmap spot = drawGlow(new int[]{0xFFFFFFFF, 0xE8FFFFFF, 0xA0FFFFFC, 0x54FFFFF8, 0x24FFFFF4, 0x0CFFFFF0, 0});
    private final Bitmap fog = drawGlow(new int[]{0x4818143A, 0x40181338, 0x2C140F2E, 0x120C0920, 0});
    private final Bitmap room = drawRoom(), veil = drawVeil(room), glass = drawGlass();
    private final Matrix matrix = new Matrix();
    private final float[] values = {0, 0, 0, 0, 0, 0, 0, 0, 1};

    private boolean inside;
    /** From 0 on the first page to 1 in the room. */
    private float depth;
    /** How far every block of every list has grown, and the first row on the screen. */
    private float[][] grown = {};
    private int firstRow;
    private float scroll;
    /** The list that just slides out, or -1, and how many rows it is ahead of the new one. */
    private int leaving = -1;
    private float ahead;

    /** What is written at the top, made again when something else is chosen. */
    private Apps.Item written;
    private float writtenWidth;
    private String[] name = {};
    private String count = "";

    CubeMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        text.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        text.setLetterSpacing(0.08f);
        pages = loadPageIcons();
    }

    // ---- What is where ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        if (columns.isEmpty()) return;
        List<List<Apps.Item>> kinds = Apps.byKind(columns), loaded = new ArrayList<>();
        // Apps first, the settings pages of the home list after them
        kinds.get(Apps.HOME).sort(Comparator.comparing(item -> item.about != null));
        words.clear();
        colours.clear();
        for (int kind = 0; kind < kinds.size(); kind++) {
            List<Apps.Item> items = kinds.get(kind);
            if (items.isEmpty()) continue;
            loaded.add(items);
            words.add(getContext().getString(Apps.NAMES[kind]));
            for (Apps.Item item : items) {
                if (item.about == null) colours.computeIfAbsent(item, app -> coloursOf(app.picture.bitmap));
            }
        }
        setLines(loaded, 0, stayOn);
        grown = new float[loaded.size()][];
        for (int i = 0; i < grown.length; i++) grown[i] = new float[loaded.get(i).size()];
        // When the app is gone, this is another list than before
        if (!chosenId().equals(stayOn)) inside = false;
        showLine();
    }

    /** The blocks of another list start where they belong, without moving there. */
    private void showLine() {
        Arrays.fill(grown[line], 0);
        grown[line][place[line]] = 1;
        firstRow = firstRow();
        scroll = firstRow;
        leaving = -1;
        written = null; // an app can be in two lists
    }

    private int rows(int list) {
        return (lines.get(list).size() - 1) / inRow() + 1;
    }

    /** The room does not move further than it has to, and never past the last row. */
    private int firstRow() {
        return Math.min(Math.max(0, rows(line) - ROWS), Motion.firstSeen(firstRow, place[line] / inRow(), ROWS));
    }

    /** How many blocks are beside each other. */
    private int inRow() {
        return Math.max(1, (int) ((width() - 2 * SIDE + 40) / GAP_X));
    }

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        if (!inside) {
            if (x > 0) enter(true);
            else move(y, 0);
            return;
        }
        int inRow = inRow(), here = place[line], row = here / inRow;
        if (x < 0 && here % inRow == 0) enter(false);
        else if (y != 0 && (row + y < 0 || row + y >= rows(line))) goOn(y, here % inRow);
        else if (x <= 0 || here % inRow < inRow - 1) move(0, x + y * inRow);
    }

    /** Below the last row comes the next list, and above the first row the one before. */
    private void goOn(int step, int column) {
        int next = line + step, before = line;
        float row = scroll;
        if (next < 0 || next >= lines.size()) return;
        place[next] = step > 0 ? column : (lines.get(next).size() - 1) / inRow() * inRow() + column;
        move(step, 0);
        showLine();
        // One slides out while the other comes in
        scroll -= step * (ROWS + 0.6f);
        leaving = before;
        ahead = row - scroll;
    }

    private void enter(boolean in) {
        inside = in;
        if (in) showLine();
        changed();
    }

    @Override
    void press() {
        if (inside) super.press();
        else if (!lines.isEmpty()) enter(true);
    }

    @Override
    boolean back() {
        if (!inside) return false;
        enter(false);
        return true;
    }

    @Override
    String spoken() {
        return inside ? chosen().name : words.get(line);
    }

    // ---- Drawing ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        depth = Motion.approach(depth, inside ? 1 : 0, seconds * 0.6f);
        moving |= depth != (inside ? 1 : 0);
        if (!inside) return moving;
        for (int i = 0; i < grown.length; i++) {
            for (int j = 0; j < grown[i].length; j++) {
                int goal = i == line && j == place[i] ? 1 : 0;
                grown[i][j] = Motion.approach(grown[i][j], goal, seconds * 0.7f);
                moving |= grown[i][j] != goal;
            }
        }
        firstRow = firstRow();
        scroll = Motion.approach(scroll, firstRow, seconds * 0.8f);
        if (scroll == firstRow) leaving = -1;
        return moving || scroll != firstRow;
    }

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        fill(Color.BLACK);
        canvas.drawRect(0, 0, width, 1080, paint);
        if (depth < 0.5f) {
            drawRing(canvas, width / 2 + RING_X, now / 1000.0);
            if (!lines.isEmpty()) drawWords(canvas, width / 2 + LIST_X);
        } else {
            drawRoom(canvas, width, now);
        }
        // One page goes through black into the other
        fill(fade(Color.BLACK, 1 - Math.abs(2 * depth - 1)));
        canvas.drawRect(0, 0, width, 1080, paint);
        drawHints(canvas, width / 2);
    }

    /** A circle that leans and turns in space. Where it was before is still seen as faint ribbons. */
    private void drawRing(Canvas canvas, float x, double seconds) {
        fill(Color.WHITE);
        drawInto(canvas, fog, x - 250, 300, x + 350, 900);
        for (int i = 2; i >= 0; i--) {
            double before = seconds - i * 1.8;
            float high = RING * high(before);
            canvas.save();
            canvas.translate(x, 540);
            canvas.rotate(axis(before));
            box.set(-RING, -high, RING, high);
            // Thin lines on wide ones have soft edges
            for (int wide = 22; wide > 0; wide -= 6) {
                stroke(fade(TRAIL, 0.024f - 0.004f * i), wide);
                canvas.drawOval(box, paint);
            }
            canvas.restore();
        }
        paint.setXfermode(light);
        for (int i = 0; i < LIGHTS; i++) {
            // The tail is the same light a moment ago
            for (int j = 2; j <= 8; j++) drawLight(canvas, x, seconds - j * 0.17, i, LIGHT * 0.55f, 0.09f - 0.01f * j);
            drawLight(canvas, x, seconds, i, LIGHT, 1);
        }
        paint.setXfermode(null);
    }

    private void drawLight(Canvas canvas, float x, double seconds, int index, float size, float alpha) {
        double axis = Math.toRadians(axis(seconds)), turn = turn(seconds, index);
        double along = RING * Math.cos(turn), across = RING * high(seconds) * Math.sin(turn);
        float lightX = x + (float) (along * Math.cos(axis) - across * Math.sin(axis));
        float lightY = 540 + (float) (along * Math.sin(axis) + across * Math.cos(axis));
        // Those at the back are a bit smaller, and all are a bit higher than wide
        float high = size * (1.06f + 0.28f * (float) Math.sin(turn) * (1 - high(seconds))), wide = high * 0.88f;
        fill(fade(Color.WHITE, alpha));
        drawInto(canvas, lamp, lightX - wide, lightY - high, lightX + wide, lightY + high);
    }

    /** Where a light is on the circle. */
    private static double turn(double seconds, int index) {
        return (seconds * 0.42 + index * 2 * Math.PI / PLACES) % (2 * Math.PI);
    }

    /** How round the circle looks: 1 from the front, less when it leans away. */
    private static float high(double seconds) {
        return (float) Math.cos(0.5 + 0.45 * Math.sin(seconds * 0.4));
    }

    private static float axis(double seconds) {
        return (float) (-55 + 40 * Math.sin(seconds * 0.27));
    }

    private void drawWords(Canvas canvas, float x) {
        text.setTextSize(WORD_SIZE);
        text.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < words.size(); i++) {
            float away = i - linePosition, alpha = 1 - 0.19f * Math.abs(away), chosen = close(i, linePosition);
            if (alpha <= 0) continue;
            text.setColor(fade(WORD, alpha));
            if (chosen < 1) canvas.drawText(words.get(i), x, LIST_Y + away * WORD_GAP, text);
            if (chosen == 0) continue;
            text.setColor(fade(CHOSEN_WORD, chosen));
            text.setShadowLayer(14, 0, 0, WORD_GLOW);
            canvas.drawText(words.get(i), x, LIST_Y + away * WORD_GAP, text);
            text.clearShadowLayer();
        }
    }

    private void drawRoom(Canvas canvas, float width, long now) {
        fill(Color.WHITE);
        drawInto(canvas, room, 0, TOP, width, BOTTOM);
        canvas.save();
        canvas.clipRect(0, TOP, width, BOTTOM);
        if (leaving >= 0) drawBlocks(canvas, width, now, leaving, scroll + ahead);
        drawBlocks(canvas, width, now, line, scroll);
        canvas.restore();
        // Rows that go up disappear softly before they reach the letters
        if (scroll != firstRow) {
            fill(Color.WHITE);
            drawInto(canvas, veil, 0, TOP, width, TOP + (BOTTOM - TOP) * veil.getHeight() / room.getHeight());
        }
        drawTitle(canvas, width);
    }

    /** @param first the row at the top, in between while moving */
    private void drawBlocks(Canvas canvas, float width, long now, int list, float first) {
        List<Apps.Item> items = lines.get(list);
        int inRow = inRow(), many = items.size(), chosen = place[list];
        float middle = (Math.min(inRow, many) - 1) / 2f, size = many <= 3 ? FEW : 1;
        float swing = (float) Math.sin(now % (long) (SWING_MS * 2 * Math.PI) / SWING_MS);
        // The chosen one last, because it is in front
        for (int i = 0; i <= many; i++) {
            if (i == chosen) continue;
            int index = i == many ? chosen : i;
            float row = index / inRow - first, x = width / 2 + (index % inRow - middle) * GAP_X * size;
            float y = FIRST_Y + row * GAP_Y + (many <= inRow ? GAP_Y / 2 : 0);
            // Above that the letters would be on it
            if (y <= FIRST_Y - GAP_Y * size || y > BOTTOM + 200) continue;
            float big = grown[list][index];
            canvas.save();
            canvas.translate(x, y);
            canvas.scale(size * (1 + GROW * big), size * (1 + GROW * big));
            // Blocks at the side are seen from the side
            drawBlock(canvas, items.get(index), mix((index % inRow - middle) * 0.13f, swing * SWING, big), ABOVE + 0.05f * row);
            canvas.restore();
            if (big == 0) continue;
            fill(fade(Color.WHITE, (0.6f + 0.07f * swing) * big));
            paint.setXfermode(light);
            float lightX = x + swing * 22, lightY = y + HIGH * size * 0.45f;
            drawInto(canvas, spot, lightX - 150, lightY - 150, lightX + 150, lightY + 150);
            paint.setXfermode(null);
        }
    }

    /**
     * A solid block, seen from far away: every face is a flat picture that is only pulled into a slanted shape.
     *
     * @param turned how far it is turned to the side, and
     * @param above  how far it is seen from above, both in radians
     */
    private void drawBlock(Canvas canvas, Apps.Item item, float turned, float above) {
        Bitmap picture = item.picture.bitmap;
        boolean flat = item.about == null && isBanner(picture);
        float high = flat ? HIGH * 0.84f : HIGH, wide = flat ? high * picture.getWidth() / picture.getHeight() : high;
        float deep = flat ? FLAT : high;
        float sin = (float) Math.sin(turned), cos = (float) Math.cos(turned);
        float up = (float) Math.sin(above), down = (float) Math.cos(above);
        // Where one step to the right, down and to the front goes on the screen
        float rightX = cos, rightY = -sin * up, frontX = sin, frontY = cos * up;

        float side = sin > 0 ? 1 : -1;
        drawFace(canvas, item, !flat, 0.5f - 0.2f * Math.abs(sin), deep, high, -side * rightX * wide / 2, -side * rightY * wide / 2,
                side * frontX, side * frontY, 0, down);
        drawFace(canvas, item, !flat, 0.3f, wide, deep, 0, -down * high / 2, rightX, rightY, frontX, frontY);
        drawFace(canvas, item, true, 0.32f * Math.abs(sin), wide, high, frontX * deep / 2, frontY * deep / 2, rightX, rightY, 0, down);
    }

    /**
     * @param full  with the picture, or only with its colours
     * @param shade how dark it is, from 0 to 1
     * @param x     and y are the middle, the last four say where one step to its right and one step down go
     */
    private void drawFace(Canvas canvas, Apps.Item item, boolean full, float shade, float wide, float high, float x, float y,
                          float rightX, float rightY, float downX, float downY) {
        values[0] = rightX;
        values[1] = downX;
        values[2] = x;
        values[3] = rightY;
        values[4] = downY;
        values[5] = y;
        matrix.setValues(values);
        canvas.save();
        canvas.concat(matrix);
        // A bit bigger, so that no line is seen between two faces
        float right = wide / 2 + 0.6f, bottom = high / 2 + 0.6f;
        fill(Color.WHITE);
        if (item.about != null) {
            drawInto(canvas, glass, -right, -bottom, right, bottom);
            drawIcon(canvas, pages.get(item.id), 0, 0, high * 0.6f, 0xFFEAF4FF);
        } else {
            drawInto(canvas, colours.get(item), -right, -bottom, right, bottom);
            if (full) drawInto(canvas, item.picture.bitmap, -right, -bottom, right, bottom);
        }
        fill(fade(Color.BLACK, shade));
        canvas.drawRect(-right, -bottom, right, bottom, paint);
        canvas.restore();
    }

    /** The list at the top left, and what is chosen at the top right. */
    private void drawTitle(Canvas canvas, float width) {
        if (chosen() != written || width != writtenWidth) write(width);
        text.setTextAlign(Paint.Align.LEFT);
        drawOutlined(canvas, words.get(line), SIDE, TITLE_Y, TITLE_SIZE, TITLE, TITLE_EDGE);
        drawOutlined(canvas, count, SIDE, SMALL_Y, SMALL_SIZE, TITLE, TITLE_EDGE);
        text.setTextAlign(Paint.Align.RIGHT);
        for (int i = 0; i < name.length; i++) {
            boolean about = i == 1 && written.about != null;
            drawOutlined(canvas, name[i], width - SIDE, TITLE_Y + i * (SMALL_Y - TITLE_Y),
                    about ? SMALL_SIZE * 0.84f : NAME_SIZE, about ? TITLE : NAME, about ? TITLE_EDGE : NAME_EDGE);
        }
    }

    private void drawOutlined(Canvas canvas, String words, float x, float y, float size, int colour, int edge) {
        text.setTextSize(size);
        text.setStyle(Paint.Style.STROKE);
        text.setStrokeWidth(5);
        text.setColor(edge);
        canvas.drawText(words, x, y, text);
        text.setStyle(Paint.Style.FILL);
        text.setColor(colour);
        canvas.drawText(words, x, y, text);
    }

    /** A long name gets a second line, a settings page its sentence. */
    private void write(float width) {
        written = chosen();
        writtenWidth = width;
        int many = lines.get(line).size();
        count = many == 1 ? getContext().getString(R.string.item_one) : getContext().getString(R.string.items, many);
        float wide = width - 2 * SIDE - 520;
        text.setTextSize(NAME_SIZE);
        name = new String[]{shorten(written.name, wide), written.about};
        if (written.about != null) return;
        int end = written.name.length();
        while (end > 0 && text.measureText(written.name.substring(0, end)) > wide) end = written.name.lastIndexOf(' ', end - 1);
        name = end <= 0 || end == written.name.length() ? new String[]{name[0]}
                : new String[]{written.name.substring(0, end), shorten(written.name.substring(end + 1), wide)};
    }

    /** What the buttons do, and the time. x is the middle of the screen. */
    private void drawHints(Canvas canvas, float x) {
        fill(DISC);
        canvas.drawCircle(x - 237, HINT_Y - 17, 30, paint);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(27);
        text.setColor(OK);
        canvas.drawText(getContext().getString(R.string.ok), x - 236, HINT_Y - 7, text);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(HINT_SIZE);
        text.setColor(HINT);
        canvas.drawText(getContext().getString(R.string.enter), x - 188, HINT_Y, text);
        canvas.drawText(clock(), Math.min(x + 510, 2 * x - 40 - text.measureText(clock())), HINT_Y, text);
        if (depth == 0) return;

        fill(fade(DISC, depth));
        canvas.drawCircle(x + 63, HINT_Y - 17, 30, paint);
        stroke(fade(BACK, depth), 4);
        canvas.drawLine(x + 49, HINT_Y - 17, x + 78, HINT_Y - 17, paint);
        canvas.drawLine(x + 49, HINT_Y - 17, x + 60, HINT_Y - 28, paint);
        canvas.drawLine(x + 49, HINT_Y - 17, x + 60, HINT_Y - 6, paint);
        text.setColor(fade(HINT, depth));
        canvas.drawText(getContext().getString(R.string.back), x + 112, HINT_Y, text);
    }

    // ---- Soft pictures, made once because they are the same in every frame ----

    /** @param colours from the middle to the edge */
    private static Bitmap drawGlow(int[] colours) {
        Bitmap bitmap = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 128, 128, new RadialGradient(64, 64, 64, colours, null, Shader.TileMode.CLAMP), null);
        return bitmap;
    }

    /** Every point is rounded up or down by chance, because so few shades would be seen as stripes. */
    private static Bitmap drawRoom() {
        int wide = 480, high = 202;
        int[] points = new int[wide * high];
        Random random = new Random(1);
        for (int i = 0; i < points.length; i++) {
            float x = i % wide / (float) wide, y = i / wide / (float) high, chance = random.nextFloat();
            points[i] = 0xFF;
            for (int shift = 16; shift >= 0; shift -= 8) {
                float top = mix(ROOM[0] >> shift & 0xFF, ROOM[1] >> shift & 0xFF, x);
                float bottom = mix(ROOM[2] >> shift & 0xFF, ROOM[3] >> shift & 0xFF, x);
                points[i] = points[i] << 8 | (int) (mix(top, bottom, y) + chance);
            }
        }
        Bitmap bitmap = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(points, 0, wide, 0, 0, wide, high);
        return bitmap;
    }

    /** The upper part of the room, which ends softly. */
    private static Bitmap drawVeil(Bitmap room) {
        Bitmap bitmap = Bitmap.createBitmap(room.getWidth(), 38, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawBitmap(room, 0, 0, null);
        cover(canvas, room.getWidth(), 38, new LinearGradient(0, 35, 0, 38, Color.BLACK, 0, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN);
        return bitmap;
    }

    /** Dark blue glass with a bright edge, for the settings pages. */
    private static Bitmap drawGlass() {
        Bitmap bitmap = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        cover(canvas, 128, 128, new LinearGradient(0, 0, 90, 128, new int[]{0xFF44709E, 0xFF20406E, 0xFF122850, 0xFF1C3C70},
                null, Shader.TileMode.CLAMP), null);
        Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(4);
        edge.setColor(0x506FA8E0);
        canvas.drawRect(2, 2, 126, 126, edge);
        return bitmap;
    }
}
