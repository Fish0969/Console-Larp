package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/**
 * A night-blue screen with a big soft light and floating balls, all made of big pixels.
 * Left the kinds of apps in front of splashes of paint, right the apps of the chosen kind in small squares.
 */
final class BubbleMenu extends Menu {

    // Looks: change these freely
    /** The light and the balls: their colour in the middle, half way and at the edge. */
    private static final int[] LIGHT = {0xFF8280FF, 0xFF434396, 0xFF000120};
    /** The boxes with a text: the middle and the edge of the light in them, and the frame. */
    private static final int[] BOX_LIGHT = {0xFF2F46D6, 0xFF192678, 0xFF000008};
    private static final int FRAME = 0xFF3C48D2, SHADOW = 0xFF0C0C14, SOFT_TEXT = 0xFFC9CCFF;
    /** The paint of the splashes, in the order of the rainbow. Every splash starts with another one. */
    private static final int[] PAINT = {0xFFFF5890, 0xFFFF9048, 0xFFFFF000, 0xFF10F040, 0xFF00F0D0, 0xFF00F0FF,
            0xFF5090FF, 0xFF4030FF, 0xFFA030FF, 0xFFFF00FF};
    /** How big one pixel of the light, the balls and the splashes is. */
    private static final float PIXEL_WIDE = 4.1f, PIXEL_HIGH = 4.5f;
    /** The balls from back to front: place across the screen from 0 to 1, place from the top, how high. */
    private static final float[][] BALLS = {{0.06f, 330, 190}, {0.415f, 180, 226}, {0.479f, 270, 176}, {0.328f, 795, 128},
            {0.398f, 853, 267}, {0.93f, 610, 210}, {0.76f, 70, 130}};

    /** How long the start takes, how many blocks the white is made of, and until when it stays whole, from 0 to 1. */
    private static final float START = 1.4f, STILL_WHITE = 0.3f;
    private static final int BLOCKS_ACROSS = 20, BLOCKS_DOWN = 12;

    // The kinds on the left
    private static final float KIND_X = 460, KIND_GAP = 190, SPLASH_WIDE = 440, SPLASH_HIGH = 152;
    private static final float KIND_SIZE = 66, CHOSEN_KIND_SIZE = 84;
    private static final int KINDS_SEEN = 5;
    /** The colours of the paint go around in this many small steps, and the milliseconds for one: the chosen kind and the others. */
    private static final int COLOUR_STEPS = 2, PAINT_MS = 90, SLOW_PAINT_MS = 330;
    /** The big letters are narrow, with some air between them. */
    private static final float LETTER_WIDE = 0.9f, LETTER_GAP = 0.05f;
    // The squares on the right: two blocks beside each other
    private static final int ACROSS = 6, DOWN = 5;
    private static final float RIGHT = 60, GRID_Y = 234, SQUARE = 120, STEP = 132, BLOCK_GAP = 36;
    private static final float GRID_WIDE = ACROSS * STEP - (STEP - SQUARE) + BLOCK_GAP;
    private static final int EMPTY = 0x8C000018, EDGE = 0xFF3A44B4;
    private static final float TITLE_WIDE = 356, TITLE_Y = 92, TITLE_HIGH = 104, TITLE_SIZE = 53;
    /** The storage is shown as the blocks of a card. */
    private static final float CARD_GAP = 22, CARD_TEXT = 31;
    private static final int CARD_BLOCKS = 15;
    /** A note lies on the storage as long as it is there. */
    private static final float NOTE_WIDE = GRID_WIDE - TITLE_WIDE - CARD_GAP;
    /** How big one block of an app is, in bytes. */
    private static final long BLOCK = 8_000_000;
    /** The chosen picture hops in these steps, and sometimes a wave of hops runs over all squares. */
    private static final int[] HOPS = {0, 5, 10, 13, 10, 5, 0, 0};
    private static final int HOP_MS = 90, WAVE_MS = 5000;
    private static final float NAME_Y = 908, NAME_HIGH = 124, NAME_SIZE = 45, ABOUT_SIZE = 32;

    /** The order of the kinds, by the numbers in Apps. */
    private static final int[] ORDER = {Apps.HOME, Apps.VIDEO, Apps.GAMES, Apps.MUSIC, Apps.PHOTOS, Apps.APPS, Apps.SETTINGS};

    private final Typeface bold, normal;
    private final Paint pixels = new Paint(); // does not make big pixels soft
    private final Bitmap light = drawLight(480, 270, 0.5f, 0.5f, 0.42f, 0.56f, false);
    private final Bitmap[] balls = new Bitmap[BALLS.length];
    /** By the kind, each one again and again with other colours. */
    private final Bitmap[][] splashes = new Bitmap[Apps.NAMES.length][];
    private final Bitmap titleLight = drawBoxLight(TITLE_WIDE, TITLE_HIGH), nameLight = drawBoxLight(GRID_WIDE, NAME_HIGH);
    private final Bitmap noteLight = drawBoxLight(NOTE_WIDE, TITLE_HIGH);
    private final Bitmap cone = drawCone();

    /** Settings pages and the store have a flat icon, everything else shows its own picture. */
    private final Map<String, Integer> flat;
    private final Map<Apps.Item, Bitmap> backs = new HashMap<>();
    /** What is in lines: the kind and its name in capitals. */
    private final List<Integer> kinds = new ArrayList<>();
    private final List<String> names = new ArrayList<>();

    /** True while the squares are used, false while a kind is chosen. */
    private boolean inside;
    private float insideNow;
    /** The first row of squares on the screen, where the drawing is on its way there, and the kind it belongs to. */
    private int first, firstOf = -1;
    private float scroll;
    /** Seconds since the kind was changed: its squares come one after the other. */
    private float shown;
    private static final float SHOWN = 0.55f;
    /** Where the white frame is on its way to the chosen square. */
    private float columnNow, rowNow;
    /** The app that is written in the lower box, its kind, and the line under its name. */
    private Apps.Item described;
    private int describedLine;
    private String about, storage;
    private int usedBlocks;

    BubbleMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        bold = Typeface.createFromAsset(context.getAssets(), "selawik-bold.ttf");
        normal = Typeface.createFromAsset(context.getAssets(), "selawik-semibold.ttf");
        flat = loadPageIcons();
        pixels.setFilterBitmap(false);
        for (int i = 0; i < balls.length; i++) {
            float high = BALLS[i][2];
            balls[i] = drawLight(Math.round(high * 0.905f / PIXEL_WIDE), Math.round(high / PIXEL_HIGH), 0.39f, 0.41f, 0, 0, true);
        }
        for (int kind : ORDER) splashes[kind] = drawSplashes(kind);
    }

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        List<List<Apps.Item>> all = Apps.byKind(columns), loaded = new ArrayList<>();
        kinds.clear();
        names.clear();
        backs.clear();
        described = null;
        storage = facts.space == 0 ? null : getContext().getString(R.string.free_space, Facts.size(facts.free), Facts.size(facts.space));
        if (storage != null) usedBlocks = Math.round(CARD_BLOCKS * (1 - (float) facts.free / facts.space));
        for (int kind : ORDER) {
            if (all.get(kind).isEmpty()) continue;
            kinds.add(kind);
            names.add(getContext().getString(Apps.NAMES[kind]).toUpperCase(Locale.ENGLISH));
            loaded.add(all.get(kind));
            for (Apps.Item item : all.get(kind)) {
                if (!flat.containsKey(item.id)) backs.put(item, softColours(item.picture.bitmap, 1));
            }
        }
        if (!loaded.isEmpty()) {
            setLines(loaded, 0, stayOn);
            return;
        }
        lines = Collections.emptyList();
        inside = false;
    }

    // ---- Remote control ----

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        if (!inside) {
            if (x > 0) enter(true);
            else move(y, 0);
            return;
        }
        int column = place[line] % ACROSS, row = place[line] / ACROSS + y;
        if (column + x < 0) enter(false);
        else if (column + x < ACROSS && row >= 0 && row <= lastRow()) move(0, x + y * ACROSS);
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

    private void enter(boolean in) {
        inside = in;
        changed();
    }

    @Override
    String spoken() {
        return inside ? super.spoken() : names.get(line);
    }

    private int lastRow() {
        return (lines.get(line).size() - 1) / ACROSS;
    }

    // ---- Where things are ----

    /** On a narrow screen the kinds are closer to the left edge. */
    private static float kindX(float width) {
        return KIND_X + (width - 1920) * 0.35f;
    }

    /** The chosen kind stays in the middle, only the first and the last ones go to the edge. */
    private float kindY(float index) {
        float last = lines.size() - 1, middle = (KINDS_SEEN - 1) / 2f;
        middle = last < KINDS_SEEN ? last / 2 : Math.max(middle, Math.min(last - middle, linePosition));
        return 540 + (index - middle) * KIND_GAP;
    }

    /** The column is in between while the frame moves, also across the gap of the two blocks. */
    private static float squareX(float width, float column) {
        return width - RIGHT - GRID_WIDE + column * STEP + BLOCK_GAP * Math.max(0, Math.min(1, column - ACROSS / 2 + 1));
    }

    private float squareY(float row) {
        return GRID_Y + (row - scroll) * STEP;
    }

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        if (lines.isEmpty()) return moving;
        insideNow = Motion.approach(insideNow, inside ? 1 : 0, seconds);
        boolean other = firstOf != line;
        firstOf = line;
        first = Motion.firstSeen(other ? 0 : first, place[line] / ACROSS, DOWN);
        scroll = other ? first : Motion.approach(scroll, first, seconds);
        shown = other ? 0 : Math.min(SHOWN, shown + seconds);

        int column = place[line] % ACROSS, row = place[line] / ACROSS;
        columnNow = Motion.approach(columnNow, column, seconds);
        rowNow = Motion.approach(rowNow, row, seconds);
        return moving || shown < SHOWN || scroll != first || insideNow != (inside ? 1 : 0) || columnNow != column || rowNow != row;
    }

    // ---- Drawing ----

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        drawPixels(canvas, light, 0, 0, width, 1080);
        for (int i = 0; i < BALLS.length; i++) {
            float high = BALLS[i][2], wide = high * 0.905f;
            float x = BALLS[i][0] * width + 34 * (float) Math.sin(now / (5200.0 + 700 * i) + i * 2);
            float y = BALLS[i][1] + 26 * (float) Math.sin(now / (4300.0 + 900 * i) + i * 3);
            drawPixels(canvas, balls[i], x - wide / 2, y - high / 2, x + wide / 2, y + high / 2);
        }
        if (lines.isEmpty()) return;

        float x = kindX(width);
        for (int i = 0; i < names.size(); i++) {
            float y = kindY(i);
            if (y < -SPLASH_HIGH || y > 1080 + SPLASH_HIGH) continue;
            Bitmap[] paints = splashes[kinds.get(i)];
            drawPixels(canvas, paints[(int) (now / (i == line ? PAINT_MS : SLOW_PAINT_MS) % paints.length)], x - SPLASH_WIDE / 2, y - SPLASH_HIGH / 2, x + SPLASH_WIDE / 2, y + SPLASH_HIGH / 2);
            drawBig(canvas, names.get(i), x, y, mix(KIND_SIZE, CHOSEN_KIND_SIZE, close(i, linePosition)), 5);
        }

        float right = width - RIGHT;
        drawSquares(canvas, width, now);
        if (storage != null) drawStorage(canvas, right - GRID_WIDE);
        drawBox(canvas, titleLight, right - TITLE_WIDE, TITLE_Y, right, TITLE_Y + TITLE_HIGH);
        drawBig(canvas, names.get(line), right - TITLE_WIDE / 2, TITLE_Y + TITLE_HIGH / 2, TITLE_SIZE, 0);
        drawName(canvas, right);
        float coneX = mix(x + 40, squareX(width, columnNow) + SQUARE * 0.7f, insideNow);
        float coneY = mix(kindY(linePosition) + 14, squareY(rowNow) + SQUARE * 0.7f, insideNow);
        // Held by a hand that is never quite still
        coneX += PIXEL_WIDE * Math.round(1.4 * Math.sin(now / 700.0));
        coneY += PIXEL_HIGH * Math.round(1.4 * Math.sin(now / 480.0));
        drawPixels(canvas, cone, coneX, coneY, coneX + 17 * PIXEL_WIDE, coneY + 15 * PIXEL_HIGH);
    }

    private void drawPixels(Canvas canvas, Bitmap picture, float left, float top, float right, float bottom) {
        box.set(left, top, right, bottom);
        canvas.drawBitmap(picture, null, box, pixels);
    }

    /** Big white letters, x and y are their middle. */
    private void drawBig(Canvas canvas, String name, float x, float y, float size, float shadow) {
        text.setTypeface(bold);
        text.setTextSize(size);
        text.setTextAlign(Paint.Align.CENTER);
        text.setStyle(Paint.Style.FILL_AND_STROKE);
        text.setStrokeWidth(size * 0.03f); // a bit fatter than the font is
        text.setTextScaleX(LETTER_WIDE);
        text.setLetterSpacing(LETTER_GAP);
        y += size * 0.35f;
        if (shadow > 0) {
            text.setColor(SHADOW);
            canvas.drawText(name, x + shadow, y + shadow, text);
        }
        text.setColor(Color.WHITE);
        canvas.drawText(name, x, y, text);
        text.setStyle(Paint.Style.FILL);
        text.setTextScaleX(1);
        text.setLetterSpacing(0);
    }

    private void drawBox(Canvas canvas, Bitmap back, float left, float top, float right, float bottom) {
        drawPixels(canvas, back, left, top, right, bottom);
        stroke(FRAME, 5);
        canvas.drawRect(left, top, right, bottom, paint);
    }

    /** How much space is left, and a card with all its blocks: the used ones are painted. */
    private void drawStorage(Canvas canvas, float left) {
        text.setTypeface(normal);
        text.setTextSize(CARD_TEXT);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(Color.WHITE);
        canvas.drawText(storage, left, TITLE_Y + 36, text);
        float step = (NOTE_WIDE + 7) / CARD_BLOCKS, top = TITLE_Y + 60, bottom = TITLE_Y + TITLE_HIGH;
        for (int i = 0; i < CARD_BLOCKS; i++) {
            float x = left + i * step;
            fill(i < usedBlocks ? PAINT[i % PAINT.length] : EMPTY);
            canvas.drawRect(x, top, x + step - 7, bottom, paint);
            stroke(EDGE, 3);
            canvas.drawRect(x, top, x + step - 7, bottom, paint);
        }
    }

    /** Empty squares fill the blocks. */
    private void drawSquares(Canvas canvas, float width, long now) {
        fill(EMPTY);
        for (int block = 0; block < 2; block++) {
            float x = squareX(width, block * ACROSS / 2);
            canvas.drawRect(x, GRID_Y, x + 2 * STEP + SQUARE, GRID_Y + (DOWN - 1) * STEP + SQUARE, paint);
        }
        canvas.save();
        canvas.clipRect(0, GRID_Y - 7, width, GRID_Y + DOWN * STEP - 4);
        for (int row = (int) scroll; row < scroll + DOWN; row++) {
            for (int column = 0; column < ACROSS; column++) {
                drawSquare(canvas, row * ACROSS + column, squareX(width, column), squareY(row), now, column + row - first);
            }
        }
        if (insideNow > 0) {
            float x = squareX(width, columnNow), y = squareY(rowNow);
            stroke(fade(Color.WHITE, insideNow), 6);
            canvas.drawRect(x - 3, y - 3, x + SQUARE + 3, y + SQUARE + 3, paint);
        }
        canvas.restore();
    }

    /** @param away how far this square is from the upper left, for everything that runs over them */
    private void drawSquare(Canvas canvas, int index, float x, float y, long now, int away) {
        List<Apps.Item> items = lines.get(line);
        // The squares of another kind pop up one after the other, in a few steps
        float size = Math.min(1, (int) Math.max(0, shown * 26 - away) / 4f);
        if (index < items.size() && size > 0) {
            // Calmer while a kind is chosen
            float seen = mix(0.5f, 1, insideNow);
            Apps.Item item = items.get(index);
            Integer icon = flat.get(item.id);
            int hop = hop(now, away, inside && index == place[line]);
            // A picture that hops is a bit smaller, so it stays in its square
            float half = SQUARE / 2 * size - hop / 2f, middleX = x + SQUARE / 2, middleY = y + SQUARE / 2 - hop / 2f;
            if (icon != null) {
                drawIcon(canvas, icon, middleX, middleY, half * 1.37f, fade(Color.WHITE, seen));
            } else {
                drawPicture(canvas, item.picture.bitmap, backs.get(item), middleX - half, middleY - half, middleX + half, middleY + half, 0.7f, 0.5f);
                fill(fade(LIGHT[2], 1 - seen));
                canvas.drawRect(middleX - half, middleY - half, middleX + half, middleY + half, paint);
            }
        }
        stroke(EDGE, 3);
        canvas.drawRect(x, y, x + SQUARE, y + SQUARE, paint);
    }

    /** How high a square is just now. */
    private static int hop(long now, int away, boolean chosen) {
        long step = chosen ? now / HOP_MS % HOPS.length : now % WAVE_MS / (HOP_MS / 2) - 2 * away;
        return step < 0 || step >= HOPS.length ? 0 : HOPS[(int) step];
    }

    private void drawName(Canvas canvas, float right) {
        Apps.Item item = chosen();
        // An app can be on the first page and in its own kind
        if (item != described || line != describedLine) {
            described = item;
            describedLine = line;
            about = item.about != null ? item.about : aboutApp(facts.app(item.id));
        }
        float left = right - GRID_WIDE, middle = right - GRID_WIDE / 2;
        drawBox(canvas, nameLight, left, NAME_Y, right, NAME_Y + NAME_HIGH);
        text.setTypeface(bold);
        text.setTextSize(NAME_SIZE);
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(Color.WHITE);
        canvas.drawText(shorten(item.name, GRID_WIDE - 50), middle, NAME_Y + 56, text);
        text.setTypeface(normal);
        text.setTextSize(ABOUT_SIZE);
        text.setColor(SOFT_TEXT);
        canvas.drawText(shorten(about, GRID_WIDE - 50), middle, NAME_Y + 102, text);
    }

    /** How many blocks an app takes, how big that is, and when it was opened last. */
    private String aboutApp(Facts.App app) {
        String last = getContext().getString(R.string.last_opened) + ": " + ago(app.last);
        if (app.size == 0) return last;
        int blocks = (int) ((app.size + BLOCK - 1) / BLOCK);
        return (blocks == 1 ? getContext().getString(R.string.block_one) : getContext().getString(R.string.blocks, blocks))
                + "   " + Facts.size(app.size) + "   " + last;
    }

    // ---- Coming, going and telling ----

    @Override
    float startTime() {
        return START;
    }

    /** A white flash where paint flies out of the middle. Then the white breaks into coloured blocks, from the middle to the edges. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        float time = 1 - left, high = 1080f / BLOCKS_DOWN, wide = width / BLOCKS_ACROSS;
        for (int i = 0; i < BLOCKS_ACROSS * BLOCKS_DOWN; i++) {
            int column = i % BLOCKS_ACROSS, row = i / BLOCKS_ACROSS;
            float far = (float) Math.hypot(column - (BLOCKS_ACROSS - 1) / 2f, row - (BLOCKS_DOWN - 1) / 2f) / 12;
            float age = (time - STILL_WHITE) / (1 - STILL_WHITE) * 1.35f - far;
            if (age > 0.3f) continue;
            fill(age < 0 ? Color.WHITE : age < 0.17f ? PAINT[(column + 2 * row) % PAINT.length] : LIGHT[1]);
            canvas.drawRect(column * wide, row * high, (column + 1) * wide, (row + 1) * high, paint);
        }
        for (int i = 0; i < ORDER.length; i++) {
            double angle = i * 2 * Math.PI / ORDER.length + 0.5;
            float way = 1500 * time * time, size = 0.4f + 3.2f * time;
            float x = width / 2 + way * (float) Math.cos(angle), y = 540 + way * (float) Math.sin(angle);
            Bitmap[] paints = splashes[ORDER[i]];
            drawPixels(canvas, paints[(int) (time * 30) % paints.length], x - SPLASH_HIGH * 1.4f * size, y - SPLASH_HIGH * size / 2,
                    x + SPLASH_HIGH * 1.4f * size, y + SPLASH_HIGH * size / 2);
        }
    }

    /** No soft fading here: one darker picture, and then black. */
    @Override
    void drawGone(Canvas canvas, float width, float gone) {
        fill(fade(Color.BLACK, gone < 0.4f ? 0.55f : 1));
        canvas.drawRect(0, 0, width, 1080, paint);
    }

    /** Drops down from the upper edge in steps, with its icon on a splash of paint. */
    @Override
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        float left = width - RIGHT - GRID_WIDE, top = TITLE_Y - Math.round((1 - seen) * 12) / 12f * (TITLE_Y + TITLE_HIGH + 10);
        drawBox(canvas, noteLight, left, top, left + NOTE_WIDE, top + TITLE_HIGH);
        Bitmap[] paints = splashes[Apps.GAMES];
        drawPixels(canvas, paints[(int) (SystemClock.uptimeMillis() / PAINT_MS % paints.length)], left + 8, top + 14, left + 112, top + TITLE_HIGH - 14);
        drawIcon(canvas, note.icon, left + 63, top + TITLE_HIGH / 2 + 3, 54, SHADOW);
        drawIcon(canvas, note.icon, left + 60, top + TITLE_HIGH / 2, 54, Color.WHITE);
        text.setTypeface(bold);
        drawNoteText(canvas, note, left + 126, top + 46, NOTE_WIDE - 142, 35, Color.WHITE, SOFT_TEXT);
    }

    // ---- Small pictures, made once, that are drawn with big pixels ----

    /** The colour between the middle (0) and the edge (1) of a light. */
    private static int colourOf(int[] light, float far) {
        far = Math.max(0, Math.min(1, far)) * 2;
        return far < 1 ? between(light[0], light[1], far) : between(light[1], light[2], far - 1);
    }

    private static int between(int from, int to, float amount) {
        return Color.rgb(Math.round(mix(Color.red(from), Color.red(to), amount)),
                Math.round(mix(Color.green(from), Color.green(to), amount)),
                Math.round(mix(Color.blue(from), Color.blue(to), amount)));
    }

    /**
     * The big light, or a ball that has its bright point at the upper left and is dark all around.
     *
     * @param x     where the brightest point is, from 0 to 1, y too
     * @param reach how far a light reaches to the side, for a ball its edge counts
     */
    private static Bitmap drawLight(int wide, int high, float x, float y, float reach, float reachDown, boolean ball) {
        int[] colours = new int[wide * high];
        for (int i = 0; i < colours.length; i++) {
            float fromX = (i % wide + 0.5f) / wide - x, fromY = (i / wide + 0.5f) / high - y, far;
            if (ball) {
                // How far this pixel is on the line from the bright point to the edge
                float a = fromX * fromX + fromY * fromY, b = fromX * (x - 0.5f) + fromY * (y - 0.5f);
                float c = (x - 0.5f) * (x - 0.5f) + (y - 0.5f) * (y - 0.5f) - 0.25f;
                far = a == 0 ? 0 : a / (-b + (float) Math.sqrt(b * b - a * c));
                if (far > 1) continue;
            } else {
                far = (float) Math.hypot(fromX / reach, fromY / reachDown);
            }
            colours[i] = colourOf(LIGHT, far);
        }
        return bitmapOf(colours, wide, high);
    }

    /** The light in a box is made of a few rings. */
    private static Bitmap drawBoxLight(float boxWide, float boxHigh) {
        int wide = Math.round(boxWide / PIXEL_WIDE), high = Math.round(boxHigh / PIXEL_HIGH);
        int[] colours = new int[wide * high];
        for (int i = 0; i < colours.length; i++) {
            float x = (i % wide + 0.5f) / wide * 2 - 1, y = (i / wide + 0.5f) / high * 2 - 1;
            colours[i] = colourOf(BOX_LIGHT, (int) (Math.hypot(x, y * 0.29f) * 8.5f) / 8f);
        }
        return bitmapOf(colours, wide, high);
    }

    /** Paint with ragged edges and drops around it, in all steps of its colours. Every kind has other colours and another shape. */
    private static Bitmap[] drawSplashes(int kind) {
        int wide = Math.round(SPLASH_WIDE / PIXEL_WIDE), high = Math.round(SPLASH_HIGH / PIXEL_HIGH);
        Random random = new Random(kind * 31 + 7);
        // The four edges go in and out in sharp teeth, and drops fly away from them
        float[] top = teeth(random, wide, 1, high * 0.27f), bottom = teeth(random, wide, 1, high * 0.27f);
        float[] left = teeth(random, high, 3, wide * 0.12f), right = teeth(random, high, 3, wide * 0.12f);
        boolean[] wet = new boolean[wide * high];
        for (int i = 0; i < wet.length; i++) {
            int x = i % wide, y = i / wide;
            wet[i] = y >= top[x] && high - 1 - y >= bottom[x] && x >= left[y] && wide - 1 - x >= right[y];
        }
        for (int i = 0; i < 84; i++) {
            float size = i < 74 ? 0.56f : 1 + random.nextFloat() * 1.6f;
            float x = size + random.nextFloat() * (wide - 2 * size), y = size * 1.4f + random.nextFloat() * (high - 2.8f * size);
            // Most drops are above and below, some beside it
            if (i % 3 > 0) y = Math.round(y / high) * high * 0.72f + y * 0.28f;
            else x = Math.round(x / wide) * wide * 0.8f + x * 0.2f;
            blot(wet, wide, x, y, size, size * (i < 74 ? 1 : 1.4f));
        }
        // Colours at a few points, with soft colours between them. In every step they go a bit further around
        int[] starts = new int[15];
        for (int i = 0; i < 15; i++) starts[i] = kind * 3 + i % 5 * 2 + i / 5 * 3 + random.nextInt(2);
        Bitmap[] splashes = new Bitmap[PAINT.length * COLOUR_STEPS];
        int[] points = new int[15], colours = new int[wide * high];
        for (int step = 0; step < splashes.length; step++) {
            for (int i = 0; i < 15; i++) {
                int from = starts[i] + step / COLOUR_STEPS;
                points[i] = between(PAINT[from % PAINT.length], PAINT[(from + 1) % PAINT.length], step % COLOUR_STEPS / (float) COLOUR_STEPS);
            }
            for (int i = 0; i < colours.length; i++) {
                if (!wet[i]) continue;
                float x = i % wide * 4f / wide, y = i / wide * 2f / high;
                int column = (int) x, row = (int) y, point = row * 5 + column;
                colours[i] = between(between(points[point], points[point + 1], x - column),
                        between(points[point + 5], points[point + 6], x - column), y - row);
            }
            splashes[step] = bitmapOf(colours, wide, high);
        }
        return splashes;
    }

    /** How far an edge goes in at every pixel: up and down between least and most. */
    private static float[] teeth(Random random, int length, float least, float most) {
        float[] edge = new float[length];
        float from = mix(least, most, random.nextFloat()), to = from;
        for (int i = 0, start = 0, end = 0; i < length; i++) {
            if (i == end) {
                start = i;
                end = i + 1 + random.nextInt(6);
                from = to;
                to = mix(least, most, random.nextFloat());
            }
            edge[i] = mix(from, to, (i - start) / (float) (end - start));
        }
        return edge;
    }

    private static void blot(boolean[] wet, int wide, float x, float y, float sizeX, float sizeY) {
        for (int i = 0; i < wet.length; i++) {
            if (Math.hypot((i % wide - x) / sizeX, (i / wide - y) / sizeY) < 1) wet[i] = true;
        }
    }

    /** The pointer, its tip is at the top left. */
    private static Bitmap drawCone() {
        int[] colours = new int[17 * 15];
        for (int i = 0; i < colours.length; i++) {
            float x = i % 17 + 0.3f, y = i / 17 + 0.3f;
            float along = (x * 0.78f + y * 0.62f) / 17, across = (y * 0.78f - x * 0.62f) / 17 / (along * 0.42f);
            if (Math.abs(across) > 1 || along > 1 - 0.13f * across * across) continue;
            float bright = across < 0.25f ? 1 - Math.abs(across + 0.35f) * 0.9f : 0.15f + (across - 0.25f) * 0.7f;
            colours[i] = between(0xFF38108C, 0xFFB484FF, bright);
        }
        return bitmapOf(colours, 17, 15);
    }

    private static Bitmap bitmapOf(int[] colours, int wide, int high) {
        Bitmap bitmap = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(colours, 0, wide, 0, 0, wide, high);
        return bitmap;
    }
}
