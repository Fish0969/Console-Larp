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
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.format.DateFormat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/**
 * A black screen with a ring of small lights beside two words. Behind the first one is a grey room, where the apps
 * are solid blocks and the chosen one turns in a soft light. Behind the second one is the list of the settings,
 * with what is set now at the right, and a clock of glass bars.
 */
final class CubeMenu extends Menu {

    // Looks: change these freely
    private static final int WORD = 0xFF6E6E6E, CHOSEN_WORD = 0xFF43C0FF, WORD_GLOW = 0xFF0A5C94;
    private static final int TITLE = 0xFFBEBEBC, TITLE_EDGE = 0xA0303030, NAME = 0xFFEAEA1E, NAME_EDGE = 0x90202008;
    private static final int HINT = 0xFFD0D0D0, DISC = 0xFF2B2B2E, OK = 0xFFA3A6EE, BACK = 0xFFE07474, TRAIL = 0xFF4A50C0;
    // The first page, measured from the middle of the screen
    private static final float RING_X = -124, RING = 180, LIGHT = 64, LIST_X = 269, LIST_Y = 533, WORD_SIZE = 70, WORD_GAP = 77;
    private static final int LIGHTS = 7, PLACES = 8; // one place in the ring stays empty
    // The room between the two black bars
    private static final float TOP = 135, BOTTOM = 944, SIDE = 90, TITLE_Y = 189, SMALL_Y = 243;
    private static final float TITLE_SIZE = 54, SMALL_SIZE = 38, NAME_SIZE = 50, HINT_SIZE = 50, HINT_Y = 1004;
    // The blocks: how high, how deep a wide one is, how much bigger the chosen one gets, and up to three alone
    private static final float HIGH = 184, FLAT = 62, GROW = 0.18f, FEW = 1.3f, GAP_X = 336, GAP_Y = 281, FIRST_Y = 430;
    private static final int ROWS = 2;
    /** How far the chosen one turns, how long that takes, and how much every block is seen from above. */
    private static final float SWING = 0.62f, SWING_MS = 1500, ABOVE = 0.4f;

    /** The line at the bottom of the room about the chosen app. */
    private static final float FACT_Y = 916, FACT_SIZE = 34;
    // The list of the settings
    private static final float SYSTEM_WIDE = 1080, SYSTEM_Y = 352, SYSTEM_GAP = 66, SYSTEM_SIZE = 44;
    private static final int SYSTEM_ROWS = 9;
    /** The clock of glass: where its middle is and how far away the bars are, and half of how long, wide and thick one is. */
    private static final float CLOCK_Y = 610, CLOCK = 206;
    private static final float[] BAR = {66, 19, 19};
    /** The start: how long, how many blocks come out of the dark, and how fast. */
    private static final float START = 1.5f, START_SPEED = 3.2f;
    private static final int START_BLOCKS = 18;
    /** How much bigger everything gets while an app opens. */
    private static final float FLY = 5;

    /** The order of the lists of apps, by the numbers in Apps. */
    private static final int[] ORDER = {Apps.VIDEO, Apps.GAMES, Apps.MUSIC, Apps.PHOTOS, Apps.APPS};

    /** The corners of the room: top left, top right, bottom left, bottom right. */
    private static final int[] ROOM = {0xFF919191, 0xFF38382F, 0xFF6A6A6A, 0xFF1D1D15};

    /** The two words on the first page. The first one is missing when there are no apps. */
    private final List<String> words = new ArrayList<>();
    /** The names of the lists. */
    private final List<String> names = new ArrayList<>();
    private final Map<Apps.Item, Bitmap> colours = new HashMap<>();
    /** The list with the settings is the last one. The other is the list of apps that was used last. */
    private int system, browsed;
    private float wordPosition;
    /** What is set now, for every page in the list of the settings, or null. And how late it was then. */
    private final List<String> values = new ArrayList<>();
    private String valuesFrom;
    private int hour, minute;
    private int firstSetting;
    private float settingsScroll;

    private final PorterDuffXfermode light = new PorterDuffXfermode(PorterDuff.Mode.ADD);
    private final Bitmap lamp = drawGlow(new int[]{0xFFD2DEE8, 0xFF9CB2C2, 0xFF3C5C72, 0xFF162E3E, 0xFF0A1822, 0xFF050B11, 0xFF020508, Color.BLACK});
    private final Bitmap spot = drawGlow(new int[]{0xFFFFFFFF, 0xE8FFFFFF, 0xA0FFFFFC, 0x54FFFFF8, 0x24FFFFF4, 0x0CFFFFF0, 0});
    private final Bitmap fog = drawGlow(new int[]{0x4818143A, 0x40181338, 0x2C140F2E, 0x120C0920, 0});
    private final Bitmap mist = drawGlow(new int[]{0xB02A5C9E, 0x90214A86, 0x5C183666, 0x280E2142, 0});
    private final Bitmap room = drawRoom(), glass = drawGlass();
    /** The parts of the room above and below the blocks: so many points of it, soft at one edge. */
    private final Bitmap upperVeil = drawVeil(room, 0, 38, 38, 35), lowerVeil = drawVeil(room, 181, 21, 0, 4);
    private final Matrix matrix = new Matrix();
    private final float[] matrixValues = {0, 0, 0, 0, 0, 0, 0, 0, 1};
    /** Where one step along a glass bar, to its side and out of the clock goes: to the right, down, and to the front. */
    private final float[][] axes = new float[3][3];
    /** For the start: to the side, down and how far away every block is. */
    private final float[][] flying = new float[START_BLOCKS][3];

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
    private String free = "";
    /** Size, when it was opened last, and how often. */
    private final String[] about = {"", "", ""};

    CubeMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        text.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        text.setLetterSpacing(0.08f);
        text.setStrokeJoin(Paint.Join.ROUND);
        Random random = new Random(4);
        for (int i = 0; i < START_BLOCKS; i++) {
            double angle = i * 2.4; // so they are all around
            float far = 330 + random.nextFloat() * 420;
            flying[i][0] = far * 1.5f * (float) Math.cos(angle);
            flying[i][1] = far * (float) Math.sin(angle);
            // The furthest one is drawn first
            flying[i][2] = 2.6f - i * 1.9f / START_BLOCKS;
        }
    }

    // ---- What is where ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        if (columns.isEmpty()) return;
        List<List<Apps.Item>> kinds = Apps.byKind(columns), loaded = new ArrayList<>();
        words.clear();
        names.clear();
        colours.clear();
        for (int kind : ORDER) {
            List<Apps.Item> items = kinds.get(kind);
            if (items.isEmpty()) continue;
            loaded.add(items);
            names.add(getContext().getString(Apps.NAMES[kind]));
            for (Apps.Item item : items) colours.put(item, coloursOf(item.picture.bitmap));
        }
        if (!loaded.isEmpty()) words.add(getContext().getString(R.string.browser));
        system = loaded.size();
        List<Apps.Item> settings = new ArrayList<>(kinds.get(Apps.HOME));
        settings.removeIf(item -> item.about == null);
        settings.addAll(kinds.get(Apps.SETTINGS));
        if (!settings.isEmpty()) {
            // The clock is the first one, then all that have something to tell
            settings.sort(Comparator.comparing(page -> page.id.equals(Settings.ACTION_DATE_SETTINGS) ? 0 : valueOf(page.id) != null ? 1 : 2));
            loaded.add(settings);
            names.add(getContext().getString(R.string.system_configuration));
            words.add(getContext().getString(R.string.system_configuration));
        }
        valuesFrom = null;
        free = facts.space == 0 ? null : getContext().getString(R.string.free, Facts.size(facts.free));
        setLines(loaded, 0, stayOn);
        if (line < system) browsed = line;
        else if (browsed >= system) browsed = 0;
        grown = new float[loaded.size()][];
        for (int i = 0; i < grown.length; i++) grown[i] = new float[loaded.get(i).size()];
        // When the app is gone, this is another list than before
        if (!chosenId().equals(stayOn)) inside = false;
        showLine();
    }

    /** What is set now on a page of the settings, or null. All of it is real. */
    private String valueOf(String page) {
        switch (page) {
            case Settings.ACTION_DATE_SETTINGS:
                return DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "yMd"), new Date()) + "  " + clock();
            case Settings.ACTION_LOCALE_SETTINGS: return Locale.getDefault().getDisplayLanguage(Locale.ENGLISH);
            case Settings.ACTION_DISPLAY_SETTINGS: return shapeOf(getWidth(), getHeight());
            case Settings.ACTION_WIFI_SETTINGS:
                return getContext().getString(!facts.online ? R.string.offline : facts.cable ? R.string.cable : R.string.wifi_short);
            case Settings.ACTION_INTERNAL_STORAGE_SETTINGS:
                return facts.space == 0 ? null : getContext().getString(R.string.free, Facts.size(facts.free));
            case Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS: return itemsOf(facts.apps.size());
            case Settings.ACTION_DEVICE_INFO_SETTINGS:
                return Build.VERSION.RELEASE == null ? null : getContext().getString(R.string.version) + " " + Build.VERSION.RELEASE;
            default: return null;
        }
    }

    /** The shape of the screen, like 16:9 or 4:3. */
    private static String shapeOf(int width, int height) {
        int wide = Math.round(9f * width / Math.max(1, height));
        return wide % 3 == 0 ? wide / 3 + ":3" : wide + ":9";
    }

    private String itemsOf(int many) {
        return many == 1 ? getContext().getString(R.string.item_one) : getContext().getString(R.string.items, many);
    }

    /** The blocks of another list start where they belong, without moving there. */
    private void showLine() {
        Arrays.fill(grown[line], 0);
        grown[line][place[line]] = 1;
        firstRow = firstRow();
        scroll = firstRow;
        leaving = -1;
        firstSetting = Motion.firstSeen(firstSetting, place[line], SYSTEM_ROWS);
        settingsScroll = firstSetting;
        written = null; // the facts can be new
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
            else if (y != 0) choose(y > 0 ? system : browsed);
            return;
        }
        if (line == system) {
            if (x < 0) enter(false);
            else move(0, y);
            return;
        }
        int inRow = inRow(), here = place[line], row = here / inRow;
        if (x < 0 && here % inRow == 0) enter(false);
        else if (y != 0 && (row + y < 0 || row + y >= rows(line))) goOn(y, here % inRow);
        else if (x <= 0 || here % inRow < inRow - 1) move(0, x + y * inRow);
    }

    /** The first page has two words: the list of apps that was used last, and the settings. */
    private void choose(int list) {
        if (list == line || list >= lines.size() || lines.get(list).isEmpty()) return;
        if (line < system) browsed = line;
        line = list;
        changed();
    }

    /** Below the last row comes the next list, and above the first row the one before. */
    private void goOn(int step, int column) {
        int next = line + step, before = line;
        float row = scroll;
        if (next < 0 || next >= system) return;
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
        if (!inside) return words.get(word());
        if (line == system && clock() != valuesFrom) tellValues();
        String value = line == system ? values.get(place[line]) : null;
        return value == null ? super.spoken() : super.spoken() + ", " + value;
    }

    @Override
    String lineName() {
        return names.get(line);
    }

    /** Which word of the first page is chosen. */
    private int word() {
        return line == system ? words.size() - 1 : 0;
    }

    // ---- Drawing ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        depth = Motion.approach(depth, inside ? 1 : 0, seconds * 0.6f);
        wordPosition = Motion.approach(wordPosition, lines.isEmpty() ? 0 : word(), seconds);
        moving |= depth != (inside ? 1 : 0) || wordPosition != word();
        if (!inside) return moving;
        if (line == system) {
            firstSetting = Motion.firstSeen(firstSetting, place[line], SYSTEM_ROWS);
            settingsScroll = Motion.approach(settingsScroll, firstSetting, seconds);
            return moving || settingsScroll != firstSetting;
        }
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
            if (started == 1) drawRing(canvas, width / 2 + RING_X, now / 1000.0, 1);
            if (!lines.isEmpty()) drawWords(canvas, width / 2 + LIST_X);
        } else if (line == system) {
            drawSystem(canvas, width, now / 1000.0);
        } else {
            drawRoom(canvas, width, now);
        }
        // One page goes through black into the other
        fill(fade(Color.BLACK, 1 - Math.abs(2 * depth - 1)));
        canvas.drawRect(0, 0, width, 1080, paint);
        drawHints(canvas, width / 2);
    }

    /**
     * A circle that leans and turns in space. Where it was before is still seen as faint ribbons.
     *
     * @param wide how many times wider than usual the circle is
     */
    private void drawRing(Canvas canvas, float x, double seconds, float wide) {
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
            for (int thick = 22; thick > 0; thick -= 6) {
                stroke(fade(TRAIL, 0.024f - 0.004f * i), thick);
                canvas.drawOval(box, paint);
            }
            canvas.restore();
        }
        paint.setXfermode(light);
        for (int i = 0; i < LIGHTS; i++) {
            // The tail is the same light a moment ago
            for (int j = 2; j <= 8; j++) drawLight(canvas, x, seconds - j * 0.17, i, LIGHT * 0.55f, 0.09f - 0.01f * j, wide);
            drawLight(canvas, x, seconds, i, LIGHT, 1, wide);
        }
        paint.setXfermode(null);
    }

    private void drawLight(Canvas canvas, float x, double seconds, int index, float size, float alpha, float ring) {
        double axis = Math.toRadians(axis(seconds)), turn = turn(seconds, index);
        double along = ring * RING * Math.cos(turn), across = ring * RING * high(seconds) * Math.sin(turn);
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
        for (int i = 0; i < words.size(); i++) drawWord(canvas, words.get(i), x, LIST_Y + i * WORD_GAP, close(i, wordPosition), 1);
    }

    /** @param chosen from 0 for a grey word to 1 for a blue one in its own light */
    private void drawWord(Canvas canvas, String word, float x, float y, float chosen, float alpha) {
        text.setColor(fade(WORD, alpha));
        if (chosen < 1) canvas.drawText(word, x, y, text);
        if (chosen == 0) return;
        // Wide edges under thin ones look like a soft light
        text.setStyle(Paint.Style.STROKE);
        text.setColor(fade(WORD_GLOW, 0.13f * chosen * alpha));
        for (int wide = 18; wide > 0; wide -= 4) {
            text.setStrokeWidth(wide);
            canvas.drawText(word, x, y, text);
        }
        text.setStyle(Paint.Style.FILL);
        text.setColor(fade(CHOSEN_WORD, chosen * alpha));
        canvas.drawText(word, x, y, text);
    }

    // ---- The settings ----

    private void drawSystem(Canvas canvas, float width, double seconds) {
        if (clock() != valuesFrom) tellValues();
        float right = width - SIDE, left = right - Math.min(SYSTEM_WIDE, width - SIDE - 270);
        drawGlassClock(canvas, Math.max(330, left / 2 + 20), seconds);
        if (left < 600) { // the letters are on the clock, so it has to be darker
            fill(0xA0000000);
            canvas.drawRect(0, SMALL_Y, width, BOTTOM, paint);
        }

        List<Apps.Item> items = lines.get(system);
        text.setTextSize(SYSTEM_SIZE);
        for (int i = Math.max(0, (int) settingsScroll); i < Math.min(items.size(), settingsScroll + SYSTEM_ROWS); i++) {
            float row = i - settingsScroll, y = SYSTEM_Y + row * SYSTEM_GAP;
            // Rows come and go softly at both ends
            float alpha = Math.min(1, Math.min(row + 1, SYSTEM_ROWS - row)), chosen = close(i, placePosition[system]);
            text.setTextAlign(Paint.Align.LEFT);
            drawWord(canvas, items.get(i).name, left, y, chosen, alpha);
            if (values.get(i) == null) continue;
            text.setTextAlign(Paint.Align.RIGHT);
            drawWord(canvas, values.get(i), right, y, chosen, alpha);
        }
        text.setTextAlign(Paint.Align.LEFT);
        drawOutlined(canvas, names.get(system), SIDE, TITLE_Y, TITLE_SIZE, TITLE, TITLE_EDGE);
        drawOutlined(canvas, chosen().about, SIDE, SMALL_Y, FACT_SIZE, TITLE, TITLE_EDGE);
    }

    /** Runs once a minute, because the time is one of the values. */
    private void tellValues() {
        valuesFrom = clock();
        values.clear();
        for (Apps.Item page : lines.get(system)) values.add(valueOf(page.id));
        Calendar time = Calendar.getInstance();
        hour = time.get(Calendar.HOUR);
        minute = time.get(Calendar.MINUTE);
    }

    /** Twelve bars of glass in a circle that leans slowly. The bar of this hour is bright, and two lights are the minutes and the seconds. */
    private void drawGlassClock(Canvas canvas, float x, double seconds) {
        fill(Color.WHITE);
        drawInto(canvas, fog, x - 420, CLOCK_Y - 420, x + 420, CLOCK_Y + 420);
        double tilt = 0.75 + 0.3 * Math.sin(seconds * 0.5), yaw = 0.55 * Math.sin(seconds * 0.37);
        // Those at the back first
        for (int i = 0; i < 24; i++) {
            double angle = Math.toRadians(i % 12 * 30 - 90);
            if (Math.sin(angle) > 0 != i >= 12) continue;
            turnAxes(angle, tilt, yaw);
            drawBar(canvas, x + CLOCK * axes[0][0], CLOCK_Y + CLOCK * axes[0][1], i % 12 == hour ? 1 : 0);
        }
        double second = System.currentTimeMillis() % 60000 / 60000.0;
        paint.setXfermode(light);
        for (int j = 8; j > 0; j--) drawHand(canvas, x, second - j * 0.004, tilt, yaw, LIGHT * 0.5f, 0.3f - 0.03f * j);
        drawHand(canvas, x, second, tilt, yaw, LIGHT * 0.8f, 1);
        drawHand(canvas, x, (minute + second) / 60, tilt, yaw, LIGHT * 1.1f, 1);
        paint.setXfermode(null);
    }

    /** @param turn from 0 to 1 around the clock */
    private void drawHand(Canvas canvas, float x, double turn, double tilt, double yaw, float size, float alpha) {
        turnAxes(turn * 2 * Math.PI - Math.PI / 2, tilt, yaw);
        float lightX = x + CLOCK * 0.55f * axes[0][0], lightY = CLOCK_Y + CLOCK * 0.55f * axes[0][1];
        fill(fade(Color.WHITE, alpha));
        drawInto(canvas, lamp, lightX - size, lightY - size, lightX + size, lightY + size);
    }

    private void turnAxes(double angle, double tilt, double yaw) {
        float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
        setAxis(axes[0], cos, sin, 0, tilt, yaw);
        setAxis(axes[1], -sin, cos, 0, tilt, yaw);
        setAxis(axes[2], 0, 0, 1, tilt, yaw);
    }

    /** Leans to the back, and then turns to the side. */
    private static void setAxis(float[] axis, float x, float y, float z, double tilt, double yaw) {
        double down = y * Math.cos(tilt) - z * Math.sin(tilt), front = y * Math.sin(tilt) + z * Math.cos(tilt);
        axis[0] = (float) (x * Math.cos(yaw) + front * Math.sin(yaw));
        axis[1] = (float) down;
        axis[2] = (float) (front * Math.cos(yaw) - x * Math.sin(yaw));
    }

    /** Only the three faces that look to the front. */
    private void drawBar(Canvas canvas, float x, float y, float bright) {
        for (int i = 0; i < 3; i++) {
            float[] out = axes[i], right = axes[(i + 1) % 3], down = axes[(i + 2) % 3];
            float far = out[2] > 0 ? BAR[i] : -BAR[i], wide = BAR[(i + 1) % 3], high = BAR[(i + 2) % 3];
            pull(canvas, x + out[0] * far, y + out[1] * far, right[0], right[1], down[0], down[1]);
            fill(fade(Color.WHITE, 0.3f + 0.6f * Math.abs(out[2])));
            drawInto(canvas, glass, -wide, -high, wide, high);
            if (bright > 0) {
                fill(fade(CHOSEN_WORD, bright * (0.35f + 0.4f * Math.abs(out[2]))));
                canvas.drawRect(-wide, -high, wide, high, paint);
            }
            canvas.restore();
        }
    }

    // ---- The room ----

    private void drawRoom(Canvas canvas, float width, long now) {
        fill(Color.WHITE);
        drawInto(canvas, room, 0, TOP, width, BOTTOM);
        canvas.save();
        canvas.clipRect(0, TOP, width, BOTTOM);
        if (leaving >= 0) drawBlocks(canvas, width, now, leaving, scroll + ahead);
        drawBlocks(canvas, width, now, line, scroll);
        canvas.restore();
        // Rows that come or go disappear softly before they reach the letters
        fill(Color.WHITE);
        float point = (BOTTOM - TOP) / room.getHeight();
        if (scroll != firstRow) drawInto(canvas, upperVeil, 0, TOP, width, TOP + point * upperVeil.getHeight());
        if (scroll != firstRow || firstRow + ROWS < rows(line)) drawInto(canvas, lowerVeil, 0, BOTTOM - point * lowerVeil.getHeight(), width, BOTTOM);
        if (gone < 0.2f) drawTitle(canvas, width);
    }

    /** @param first the row at the top, in between while moving */
    private void drawBlocks(Canvas canvas, float width, long now, int list, float first) {
        List<Apps.Item> items = lines.get(list);
        int inRow = inRow(), many = items.size(), chosen = place[list];
        float middle = (Math.min(inRow, many) - 1) / 2f, size = many <= 3 ? FEW : 1;
        // The blocks come closer when the room is entered. When an app opens, everything flies past, into the chosen one
        float closer = mix(0.7f, 1, Math.min(1, depth * 2 - 1)), fly = 1 + FLY * gone * gone;
        float goalX = width / 2 + (chosen % inRow - middle) * GAP_X * size;
        float goalY = FIRST_Y + (chosen / inRow - first) * GAP_Y + (many <= inRow ? GAP_Y / 2 : 0);
        float swing = (float) Math.sin(now % (long) (SWING_MS * 2 * Math.PI) / SWING_MS);
        // The chosen one last, because it is in front
        for (int i = 0; i <= many; i++) {
            if (i == chosen) continue;
            int index = i == many ? chosen : i;
            float row = index / inRow - first, x = width / 2 + (index % inRow - middle) * GAP_X * size;
            float y = FIRST_Y + row * GAP_Y + (many <= inRow ? GAP_Y / 2 : 0);
            // Above that the letters would be on it
            if (y <= FIRST_Y - GAP_Y * size || y > BOTTOM + 200) continue;
            float big = grown[list][index], scale = size * (1 + GROW * big) * closer * fly;
            x = mix(goalX + (x - goalX) * fly, width / 2, gone);
            y = mix(goalY + (y - goalY) * fly, 540, gone);
            canvas.save();
            canvas.translate(x, y);
            canvas.scale(scale, scale);
            // Blocks at the side are seen from the side
            drawBlock(canvas, items.get(index), mix((index % inRow - middle) * 0.13f, swing * SWING, big), ABOVE + 0.05f * row, 0);
            canvas.restore();
            if (big == 0) continue;
            fill(fade(Color.WHITE, (0.6f + 0.07f * swing) * big));
            paint.setXfermode(light);
            float lightX = x + swing * 22, lightY = y + HIGH * size * fly * 0.45f;
            drawInto(canvas, spot, lightX - 150, lightY - 150, lightX + 150, lightY + 150);
            paint.setXfermode(null);
        }
    }

    /**
     * A solid block, seen from far away: every face is a flat picture that is only pulled into a slanted shape.
     *
     * @param item   null for a block of glass
     * @param turned how far it is turned to the side, and
     * @param above  how far it is seen from above, both in radians
     * @param dark   from 0 to 1, for a block that is still far away
     */
    private void drawBlock(Canvas canvas, Apps.Item item, float turned, float above, float dark) {
        boolean flat = item != null && isBanner(item.picture.bitmap);
        float high = flat ? HIGH * 0.84f : HIGH;
        float wide = flat ? high * item.picture.bitmap.getWidth() / item.picture.bitmap.getHeight() : high;
        float deep = flat ? FLAT : high;
        float sin = (float) Math.sin(turned), cos = (float) Math.cos(turned);
        float up = (float) Math.sin(above), down = (float) Math.cos(above);
        // Where one step to the right, down and to the front goes on the screen
        float rightX = cos, rightY = -sin * up, frontX = sin, frontY = cos * up;

        float side = sin > 0 ? 1 : -1;
        drawFace(canvas, item, !flat, mix(0.5f - 0.2f * Math.abs(sin), 1, dark), deep, high, -side * rightX * wide / 2, -side * rightY * wide / 2,
                side * frontX, side * frontY, 0, down);
        drawFace(canvas, item, !flat, mix(0.3f, 1, dark), wide, deep, 0, -down * high / 2, rightX, rightY, frontX, frontY);
        drawFace(canvas, item, true, mix(0.32f * Math.abs(sin), 1, dark), wide, high, frontX * deep / 2, frontY * deep / 2, rightX, rightY, 0, down);
    }

    /**
     * @param full  with the picture, or only with its colours
     * @param shade how dark it is, from 0 to 1
     */
    private void drawFace(Canvas canvas, Apps.Item item, boolean full, float shade, float wide, float high, float x, float y,
                          float rightX, float rightY, float downX, float downY) {
        pull(canvas, x, y, rightX, rightY, downX, downY);
        // A bit bigger, so that no line is seen between two faces
        float right = wide / 2 + 0.6f, bottom = high / 2 + 0.6f;
        fill(Color.WHITE);
        drawInto(canvas, item == null ? glass : colours.get(item), -right, -bottom, right, bottom);
        if (item != null && full) drawInto(canvas, item.picture.bitmap, -right, -bottom, right, bottom);
        fill(fade(Color.BLACK, shade));
        canvas.drawRect(-right, -bottom, right, bottom, paint);
        canvas.restore();
    }

    /**
     * Until restore, everything is pulled into a slanted shape.
     *
     * @param x and y are the middle, the last four say where one step to the right and one step down go
     */
    private void pull(Canvas canvas, float x, float y, float rightX, float rightY, float downX, float downY) {
        matrixValues[0] = rightX;
        matrixValues[1] = downX;
        matrixValues[2] = x;
        matrixValues[3] = rightY;
        matrixValues[4] = downY;
        matrixValues[5] = y;
        matrix.setValues(matrixValues);
        canvas.save();
        canvas.concat(matrix);
    }

    /** The list and the free space at the top left, what is chosen at the top right, and what is known about it at the bottom. */
    private void drawTitle(Canvas canvas, float width) {
        if (chosen() != written || width != writtenWidth) write(width);
        text.setTextAlign(Paint.Align.LEFT);
        drawOutlined(canvas, names.get(line), SIDE, TITLE_Y, TITLE_SIZE, TITLE, TITLE_EDGE);
        if (free != null) drawOutlined(canvas, free, SIDE, SMALL_Y, SMALL_SIZE, TITLE, TITLE_EDGE);
        drawOutlined(canvas, about[0], SIDE, FACT_Y, FACT_SIZE, TITLE, TITLE_EDGE);
        text.setTextAlign(Paint.Align.CENTER);
        drawOutlined(canvas, about[1], width / 2, FACT_Y, FACT_SIZE, TITLE, TITLE_EDGE);
        text.setTextAlign(Paint.Align.RIGHT);
        drawOutlined(canvas, about[2], width - SIDE, FACT_Y, FACT_SIZE, TITLE, TITLE_EDGE);
        for (int i = 0; i < name.length; i++) {
            drawOutlined(canvas, name[i], width - SIDE, TITLE_Y + i * (SMALL_Y - TITLE_Y), NAME_SIZE, NAME, NAME_EDGE);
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

    /** A long name gets a second line. */
    private void write(float width) {
        written = chosen();
        writtenWidth = width;
        Facts.App app = facts.app(written.id);
        about[0] = app.size == 0 ? "" : Facts.size(app.size);
        about[1] = getContext().getString(R.string.last_opened) + ": " + ago(app.last);
        about[2] = getContext().getString(R.string.times_opened) + ": " + app.opened;
        float wide = width - 2 * SIDE - 520;
        text.setTextSize(NAME_SIZE);
        int end = written.name.length();
        while (end > 0 && text.measureText(written.name.substring(0, end)) > wide) end = written.name.lastIndexOf(' ', end - 1);
        name = end <= 0 || end == written.name.length() ? new String[]{shorten(written.name, wide)}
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

    // ---- Coming, going and telling ----

    @Override
    float startTime() {
        return START;
    }

    /** Blocks of glass come out of the dark and fly past, and the lights gather to the ring of the first page. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        fill(fade(Color.BLACK, Math.min(1, left * 3)));
        canvas.drawRect(0, 0, width, 1080, paint);
        float time = 1 - left, bright = Math.min(1, Math.min(time * 5, left * 2.5f));
        fill(fade(Color.WHITE, bright));
        float wide = width * (0.7f + 0.5f * time), high = 900 * (0.7f + 0.5f * time);
        drawInto(canvas, mist, (width - wide) / 2, 540 - high / 2, (width + wide) / 2, 540 + high / 2);
        for (int i = 0; i < START_BLOCKS; i++) {
            float far = flying[i][2] - time * START_SPEED;
            if (far < 0.35f) continue; // it is behind us
            canvas.save();
            canvas.translate(width / 2 + flying[i][0] / far, 540 + flying[i][1] / far);
            canvas.scale(1 / far, 1 / far);
            drawBlock(canvas, null, (time * 1.6f + i) % 1.5f - 0.75f, 0.3f + i % 4 * 0.15f, Math.min(1, Math.max(0.4f * far, 1 - 5 * time)));
            canvas.restore();
        }
        if (inside) return;
        drawRing(canvas, width / 2 + RING_X, SystemClock.uptimeMillis() / 1000.0 - 3 * left * left, 1 + 7 * left * left);
    }

    /** The blocks fly past while it gets dark, see drawBlocks. */
    @Override
    void drawGone(Canvas canvas, float width, float gone) {
        fill(fade(Color.BLACK, gone * gone));
        canvas.drawRect(0, 0, width, 1080, paint);
    }

    /** Comes out of the dark in the black bar at the top, with its icon in a blue light. */
    @Override
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        float left = width / 2 - 280;
        fill(fade(Color.BLACK, seen));
        canvas.drawRect(0, 0, width, TOP - 1, paint);
        fill(fade(Color.WHITE, 0.7f * seen));
        paint.setXfermode(light);
        drawInto(canvas, mist, left - 130, -62, left + 130, 198);
        paint.setXfermode(null);
        drawIcon(canvas, note.icon, left, 68, 62, fade(Color.WHITE, seen));
        drawNoteText(canvas, note, left + 80, 62, 620, 38, fade(HINT, seen), fade(CHOSEN_WORD, seen));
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

    /** A part of the room: nothing is left of it at the height clear, and all of it at solid. */
    private static Bitmap drawVeil(Bitmap room, int top, int high, int clear, int solid) {
        Bitmap bitmap = Bitmap.createBitmap(room.getWidth(), high, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawBitmap(room, 0, -top, null);
        cover(canvas, room.getWidth(), high, new LinearGradient(0, clear, 0, solid, 0, Color.BLACK, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN);
        return bitmap;
    }

    /** Dark blue glass with a bright edge. */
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
