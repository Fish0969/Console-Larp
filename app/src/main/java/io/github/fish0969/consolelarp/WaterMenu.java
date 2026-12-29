package io.github.fish0969.consolelarp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.net.Uri;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Four big solid icons between clouds and quiet water. Behind them are the apps as pictures that float over the water,
 * a page with how big every app is, the music on a turning disc, and the settings with what is set now.
 */
final class WaterMenu extends Menu {

    // Looks: change these freely. The air and the water from above to below, and how far down each colour is
    private static final int[] AIR = {0xFF8EB3CD, 0xFF81A1C9, 0xFF7494C7, 0xFF6A8AC5, 0xFF5B7DC4, 0xFF5273C2, 0xFF4565C0, 0xFF4262BF};
    private static final float[] AIR_AT = {0, 0.417f, 0.533f, 0.621f, 0.708f, 0.825f, 0.942f, 1};
    private static final int SHINE = 0xFFA6CCEC, BAR = 0xFFB4B1B4, PANEL = 0x8C4C5C90, VALUE = 0xFF916A9C, CHOSEN = 0xFFB08A6C, BOX = 0xFF4A44A8;
    /** Where the water starts, and how fast it and the clouds go. */
    private static final float SEA = 652, FLOW = 26, WIND = 9;
    private static final int WAVES = 14;
    // The four icons: where they are from the middle, how big, and their labels
    private static final float[][] ICONS_AT = {{-306, 330}, {198, 330}, {-306, 736}, {198, 736}};
    private static final float ICON = 262, PILL_WIDE = 268, PILL_HIGH = 104, PILL_X = 150, PILL_Y = 108;
    private static final int DEEP = 22;
    // The list of the settings
    private static final float ROW_Y = 78, ROW_STEP = 150, ROW_HIGH = 116;
    private static final int ROWS = 5;
    // The page with the sizes
    private static final float SMALL = 148, SMALL_STEP = 172, SMALL_Y = 238;
    private static final int SMALL_ROWS = 4, SMALL_ACROSS = 5;
    /** How long a page needs to come, in seconds. */
    private static final float TURN = 0.4f;

    private static final int MAIN = 0, PLAY = 1, FILE = 2, MUSIC = 3, SET = 4;
    private static final int[] NAMES = {R.string.menu, R.string.play, R.string.file, R.string.column_music, R.string.column_settings};
    private static final int[] PICTURES = {R.drawable.icon_games, R.drawable.page_storage, R.drawable.icon_music, R.drawable.page_date};
    /** Every icon: its colour above and below, then its label and the edge of that. */
    private static final int[][] PAINTS = {{0xFFF4F4F6, 0xFFB4BAC8, 0xFFB0744C, 0xFFD8A884}, {0xFFE8F4F0, 0xFF8CB8B0, 0xFF499586, 0xFF62C49E},
            {0xFFA79CEC, 0xFF6A5CB8, 0xFF2E80C0, 0xFF61AED1}, {0xFFF07868, 0xFFB83444, 0xFFA05AA0, 0xFFC48AD0}};

    /** Colours behind a picture on a wide card and in a square. */
    private final Map<Apps.Item, Bitmap> colours = new HashMap<>(), square = new HashMap<>();
    private final Map<String, Integer> pages = loadPageIcons();
    private final Bitmap glow = ScoreMenu.drawGlow(), clouds = drawClouds(), waves = drawWaves();
    private final Bitmap[] solid = new Bitmap[4];
    private final LinearGradient air = new LinearGradient(0, 0, 0, 1080, AIR, AIR_AT, Shader.TileMode.CLAMP);
    private final Path path = new Path();
    private final RectF at = new RectF();
    private final Rect part = new Rect();

    /** The apps that the files are about. */
    private final List<Apps.Item> files = new ArrayList<>();
    private final Map<Apps.Item, String> values = new HashMap<>();
    /** From 0 at the four icons to 1 on a page, and which page that is, also on the way back. */
    private float way;
    private int page = PLAY;
    /** The first row of the settings and of the files, and where they are now. */
    private final int[] firstRow = new int[5];
    private final float[] scroll = new float[5];
    /** How much every one of the four icons is chosen. Each on its own, because the way from one row to the other is not over a third icon. */
    private final float[] lit = {1, 0, 0, 0};

    WaterMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        text.setTextScaleX(0.9f);
        text.setShadowLayer(3, 3, 3, 0x90101830);
        for (int i = 0; i < 4; i++) {
            loadIcon(PICTURES[i]);
            solid[i] = drawSolid(PICTURES[i], PAINTS[i][0], PAINTS[i][1]);
        }
    }

    // ---- What is where ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        List<List<Apps.Item>> loaded = new ArrayList<>();
        colours.clear();
        square.clear();
        values.clear();
        files.clear();
        if (columns.isEmpty()) {
            lines = loaded;
            return;
        }
        for (int i = 0; i < 5; i++) loaded.add(new ArrayList<>());
        for (int i = PLAY; i <= SET; i++) loaded.get(MAIN).add(ShelfMenu.own("own:page" + i, getContext().getString(NAMES[i])));
        for (Apps.Column column : columns) {
            for (Apps.Item item : column.items) {
                if (item.about != null) {
                    loaded.get(SET).add(item.id.equals(Settings.ACTION_SETTINGS) ? 0 : loaded.get(SET).size(), item);
                    String value = valueOf(item.id);
                    values.put(item, value == null ? item.about : value);
                    continue;
                }
                loaded.get(column.kind == Apps.MUSIC ? MUSIC : PLAY).add(item);
                colours.put(item, softColours(item.picture.bitmap, 16 / 9f));
                square.put(item, softColours(item.picture.bitmap, 1));
                files.add(item);
            }
        }
        // The ones that have something to tell come first
        loaded.get(SET).sort(Comparator.comparing(item -> values.get(item).equals(item.about)));
        for (int i = PLAY; i <= MUSIC; i += 2) loaded.get(i).sort((a, b) -> facts.compare(a.id, a.name, b.id, b.name));
        // The biggest first. OK opens the page of Android about that app, where it can be cleaned up or removed
        files.sort((a, b) -> Long.compare(facts.app(b.id).size, facts.app(a.id).size));
        for (Apps.Item app : files) {
            Intent about = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.id, null));
            loaded.get(FILE).add(new Apps.Item("own:file:" + app.id, app.name, "", about, app.picture));
        }
        int before = line, here = before < place.length ? place[before] : 0;
        setLines(loaded, MAIN, stayOn);
        // The page stays open when its app is gone, that is what the file page is for
        if (line == MAIN && before != MAIN && !lines.get(before).isEmpty()) {
            linePosition = line = before;
            placePosition[line] = place[line] = Math.min(here, lines.get(line).size() - 1);
        }
        if (line != MAIN) page = line;
        else if (lines.get(page).isEmpty()) way = 0;
        aim();
        for (int i = 0; i < 5; i++) scroll[i] = firstRow[i];
    }

    private void aim() {
        firstRow[SET] = first(SET, lines.get(SET).size(), place[SET], ROWS);
        firstRow[FILE] = first(FILE, (files.size() + SMALL_ACROSS - 1) / SMALL_ACROSS, place[FILE] / SMALL_ACROSS, SMALL_ROWS);
    }

    private int first(int list, int rows, int chosen, int seen) {
        return Math.min(Math.max(0, rows - seen), Motion.firstSeen(firstRow[list], chosen, seen));
    }

    // ---- Remote control ----

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        int here = place[line], last = lines.get(line).size() - 1;
        if (line == MAIN) {
            if (here % 2 + x >= 0 && here % 2 + x < 2 && here / 2 + y >= 0 && here / 2 + y < 2) move(0, x + 2 * y);
        } else if (line == SET) {
            move(0, y);
        } else if (line == FILE) {
            if (x < 0 && here % SMALL_ACROSS == 0 || x > 0 && here % SMALL_ACROSS == SMALL_ACROSS - 1) return;
            // The last row can be shorter than the others
            if (y > 0 && here / SMALL_ACROSS < last / SMALL_ACROSS) move(0, Math.min(last - here, SMALL_ACROSS));
            else if (y <= 0 && here + y * SMALL_ACROSS >= 0) move(0, x + y * SMALL_ACROSS);
        } else {
            move(0, x);
        }
    }

    @Override
    void press() {
        if (lines.isEmpty()) return;
        if (line != MAIN) {
            super.press();
            return;
        }
        int to = place[MAIN] + 1;
        if (lines.get(to).isEmpty()) return;
        line = page = to;
        changed();
    }

    @Override
    boolean back() {
        if (lines.isEmpty() || line == MAIN) return false;
        place[MAIN] = line - 1;
        Arrays.fill(lit, 0);
        lit[place[MAIN]] = 1;
        line = MAIN;
        changed();
        return true;
    }

    @Override
    String lineName() {
        return getContext().getString(NAMES[line]);
    }

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        if (lines.isEmpty()) return moving;
        float goal = line == MAIN ? 0 : 1;
        way = goal == 0 ? Math.max(0, way - seconds / TURN) : Math.min(1, way + seconds / TURN);
        moving |= way != goal;
        for (int i = 0; i < lit.length; i++) {
            float light = place[MAIN] == i ? 1 : 0;
            lit[i] = Motion.approach(lit[i], light, seconds);
            moving |= lit[i] != light;
        }
        aim();
        for (int i = 0; i < 5; i++) {
            scroll[i] = Motion.approach(scroll[i], firstRow[i], seconds);
            moving |= scroll[i] != firstRow[i];
        }
        return moving;
    }

    // ---- Drawing ----

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        float seconds = now % 10000000 / 1000f;
        drawWater(canvas, width, seconds);
        if (lines.isEmpty()) return;
        float in = ScoreMenu.ease(way);
        if (way < 1) {
            int layer = way > 0 ? canvas.saveLayerAlpha(0, 0, width, 1080, (int) (255 * (1 - in))) : canvas.save();
            canvas.translate(-160 * in, 0);
            drawMain(canvas, width, seconds);
            canvas.restoreToCount(layer);
        }
        if (way > 0) {
            int layer = way < 1 ? canvas.saveLayerAlpha(0, 0, width, 1080, (int) (255 * in)) : canvas.save();
            canvas.translate(160 * (1 - in), 0);
            if (page == PLAY) drawApps(canvas, width, seconds);
            else if (page == FILE) drawFiles(canvas, width);
            else if (page == MUSIC) drawMusic(canvas, width, seconds);
            else drawSettings(canvas, width);
            drawHints(canvas, width);
            canvas.restoreToCount(layer);
        }
    }

    private void drawWater(Canvas canvas, float width, float seconds) {
        paint.setShader(air);
        fill(Color.WHITE);
        canvas.drawRect(0, 0, width, 1080, paint);
        paint.setShader(null);
        // Two layers of clouds, the higher one is slower
        fill(fade(Color.WHITE, 0.62f));
        drawAgain(canvas, clouds, width, -60, 430, 2300, seconds * WIND);
        fill(fade(Color.WHITE, 0.5f));
        drawAgain(canvas, clouds, width, 210, 640, 1700, 800 - seconds * WIND * 1.7f);
        fill(fade(SHINE, 0.75f + 0.1f * (float) Math.sin(seconds * 0.5)));
        drawInto(canvas, glow, width / 2 - 900, 700, width / 2 + 900, 960);
        // Every strip of the water goes to another side, and the nearer ones are bigger
        for (int i = 0; i < WAVES; i++) {
            float from = depth(i), to = depth(i + 1), near = (float) i / WAVES;
            int cut = waves.getHeight() / WAVES;
            part.set(0, i * cut, waves.getWidth(), (i + 1) * cut);
            float wide = 1500 + 2300 * near, drift = i * 377 + (i % 2 == 0 ? 1 : -1) * seconds * FLOW * (0.4f + near);
            fill(fade(Color.WHITE, 0.30f + 0.35f * near));
            for (float x = drift % wide - wide; x < width; x += wide) {
                at.set(x, from, x + wide, to);
                if (x + wide > 0) canvas.drawBitmap(waves, part, at, paint);
            }
        }
    }

    private static float depth(int wave) {
        return SEA + (1080 - SEA) * (float) Math.pow((float) wave / WAVES, 1.5);
    }

    /** Fills the whole width with a picture whose ends fit together. */
    private void drawAgain(Canvas canvas, Bitmap picture, float width, float top, float bottom, float wide, float drift) {
        for (float x = drift % wide - wide; x < width; x += wide) if (x + wide > 0) drawInto(canvas, picture, x, top, x + wide, bottom);
    }

    // ---- The four icons ----

    private void drawMain(Canvas canvas, float width, float seconds) {
        float spread = Math.min(1.3f, width / 1440);
        fill(fade(BAR, 0.93f));
        canvas.drawRect(0, 0, width, 112, paint);
        write(canvas, getContext().getString(R.string.player), width / 2 - 620 * spread, 78, 52, Color.WHITE, Paint.Align.LEFT);
        text.setShadowLayer(0, 0, 0, 0);
        write(canvas, valueOf(Settings.ACTION_DATE_SETTINGS), width / 2 + 620 * spread, 78, 48, 0xFF141414, Paint.Align.RIGHT);
        text.setShadowLayer(3, 3, 3, 0x90101830);
        for (int i = 0; i < 4; i++) {
            float chosen = lit[i], x = width / 2 + ICONS_AT[i][0] * spread, y = ICONS_AT[i][1];
            // The chosen one swings, as if it was hanging in the air
            float swing = (float) Math.sin(seconds * 2.6);
            canvas.save();
            canvas.translate(x, y + chosen * 10 * (float) Math.cos(seconds * 2.6));
            canvas.rotate(chosen * 5 * swing);
            canvas.scale((1 + 0.12f * chosen) * (1 - 0.13f * chosen * swing * swing), 1 + 0.12f * chosen);
            fill(fade(0xFF182848, 0.25f));
            drawInto(canvas, glow, -ICON * 0.7f, ICON * 0.2f, ICON * 0.75f, ICON * 0.85f);
            fill(fade(Color.WHITE, lines.get(i + 1).isEmpty() ? 0.35f : 1));
            float half = ICON / 2, side = solid[i].getWidth() * ICON / (solid[i].getWidth() - DEEP);
            drawInto(canvas, solid[i], -half, -half, -half + side, -half + side);
            canvas.restore();
            drawPill(canvas, lines.get(MAIN).get(i).name, x + PILL_X, y + PILL_Y, PILL_WIDE, PILL_HIGH, 58, PAINTS[i][2], PAINTS[i][3], chosen);
        }
    }

    /** A label with round ends. x and y are its middle. @param light from 0 to 1 for the chosen one */
    private void drawPill(Canvas canvas, String words, float x, float y, float wide, float high, float size, int colour, int edge, float light) {
        float left = x - wide / 2, top = y - high / 2, round = high / 2;
        fill(0x40101C3C);
        canvas.drawRoundRect(left + 5, top + 7, left + wide + 5, top + high + 7, round, round, paint);
        fill(fade(blend(colour, Color.WHITE, 0.12f * light), 0.92f));
        canvas.drawRoundRect(left, top, left + wide, top + high, round, round, paint);
        // Light on the upper half, as on a sweet
        fill(0x26FFFFFF);
        canvas.drawRoundRect(left + 10, top + 7, left + wide - 10, top + high * 0.48f, round * 0.8f, round * 0.8f, paint);
        stroke(blend(edge, Color.WHITE, light), 5 + 3 * light);
        canvas.drawRoundRect(left, top, left + wide, top + high, round, round, paint);
        text.setTextSize(size);
        write(canvas, shorten(words, wide - round), x, y + size * 0.35f, size, Color.WHITE, Paint.Align.CENTER);
    }

    // ---- The apps ----

    private void drawApps(Canvas canvas, float width, float seconds) {
        List<Apps.Item> items = lines.get(PLAY);
        // What is seen in the water first, all at once in one soft layer
        int layer = canvas.saveLayerAlpha(0, SEA, width, 870, 64);
        canvas.clipRect(0, SEA, width, 870);
        canvas.scale(1, -0.7f, 0, SEA + 8);
        drawCards(canvas, items, width, seconds);
        canvas.restoreToCount(layer);
        drawCards(canvas, items, width, seconds);
        Apps.Item item = items.get(place[PLAY]);
        drawPill(canvas, item.name, width / 2, 810, Math.min(width - 200, 860), 96, 54, PAINTS[0][2], PAINTS[0][3], 0.6f);
        write(canvas, tell(item), width / 2, 912, 38, Color.WHITE, Paint.Align.CENTER);
        write(canvas, getContext().getString(R.string.place_of, place[PLAY] + 1, items.size()), width - 70, 90, 42, Color.WHITE, Paint.Align.RIGHT);
        write(canvas, getContext().getString(R.string.play), 70, 90, 56, Color.WHITE, Paint.Align.LEFT);
    }

    /** From the ones far away to the chosen one, which lies over the others. */
    private void drawCards(Canvas canvas, List<Apps.Item> items, float width, float seconds) {
        float position = placePosition[PLAY];
        int middle = Math.round(position), sides = (int) (width / 640) + 2;
        for (int step = sides; step >= 0; step--) {
            for (int side = -1; side <= 1; side += 2) {
                int i = middle + side * step;
                if (i < 0 || i >= items.size() || step == 0 && side > 0) continue;
                float away = i - position, far = Math.abs(away), near = Math.max(0, 1 - far);
                float x = width / 2 + Math.signum(away) * (Math.min(1, far) * 560 + Math.max(0, far - 1) * 330);
                float high = 190 + 170 * near, wide = high * 16 / 9, y = 400 + 40 * (1 - near) + 9 * (float) Math.sin(seconds * 1.3 + i * 1.7);
                if (x + wide / 2 < 0 || x - wide / 2 > width) continue;
                drawCard(canvas, items.get(i), x, y, wide, high, near);
            }
        }
    }

    private void drawCard(Canvas canvas, Apps.Item item, float x, float y, float wide, float high, float light) {
        float left = x - wide / 2, top = y - high / 2, edge = 5 + 5 * light;
        fill(light > 0.5f ? Color.WHITE : 0xFFC4D4EC);
        canvas.drawRect(left - edge, top - edge, left + wide + edge, top + high + edge, paint);
        drawPicture(canvas, item.picture.bitmap, colours.get(item), left, top, left + wide, top + high, 0.72f, 0.5f);
    }

    /** Like "Opened 12 times, Last opened: Today". */
    private String tell(Apps.Item item) {
        Facts.App app = facts.app(item.id);
        String last = getContext().getString(R.string.fact, getContext().getString(R.string.last_opened), ago(app.last));
        if (app.opened == 0) return last;
        return (app.opened == 1 ? getContext().getString(R.string.opened_once) : getContext().getString(R.string.opened_times, app.opened)) + "   " + last;
    }

    // ---- The files ----

    private void drawFiles(Canvas canvas, float width) {
        float left = width / 2 - 680, right = width / 2 + 680;
        fill(PANEL);
        canvas.drawRoundRect(left, 44, right, 140, 48, 48, paint);
        write(canvas, getContext().getString(R.string.file_hint), left + 48, 108, 44, Color.WHITE, Paint.Align.LEFT);
        for (int i = (int) scroll[FILE] * SMALL_ACROSS; i < files.size() && i / SMALL_ACROSS < scroll[FILE] + SMALL_ROWS; i++) {
            Apps.Item app = files.get(i);
            float row = i / SMALL_ACROSS - scroll[FILE], x = left + 74 + i % SMALL_ACROSS * SMALL_STEP, y = SMALL_Y + row * SMALL_STEP;
            float seen = Math.max(0, Math.min(1, Math.min(row + 1, SMALL_ROWS - row)));
            boolean chosen = i == place[FILE] && line == FILE;
            float half = SMALL / 2 * seen;
            fill(chosen ? Color.WHITE : PANEL);
            canvas.drawRoundRect(x - half, y - half, x + half, y + half, 18, 18, paint);
            drawPicture(canvas, app.picture.bitmap, square.get(app), x - half + 9,y - half + 9, x + half - 9, y + half - 9, 0.8f, 0.42f);
            // The size in a green oval, as numbers are on that page
            fill(chosen ? CHOSEN : 0xFF3C8C5C);
            canvas.drawRoundRect(x - half * 0.86f, y + half - 44, x + half * 0.86f, y + half - 8, 18, 18, paint);
            if (seen > 0.6f) write(canvas, Facts.size(facts.app(app.id).size), x, y + half - 16, 27, Color.WHITE, Paint.Align.CENTER);
        }
        drawMore(canvas, left + 74 + 2 * SMALL_STEP, firstRow[FILE] > 0 ? SMALL_Y - 90 : -1,
                firstRow[FILE] + SMALL_ROWS < (files.size() + SMALL_ACROSS - 1) / SMALL_ACROSS ? SMALL_Y + 3 * SMALL_STEP + 90 : -1);

        float x = left + 74 + 4.72f * SMALL_STEP;
        Apps.Item app = files.get(place[FILE]);
        Facts.App about = facts.app(app.id);
        fill(fade(BOX, 0.86f));
        canvas.drawRoundRect(x, SMALL_Y - 74, right, SMALL_Y + 516 + 74, 26, 26, paint);
        stroke(0xFFB8C4F0, 5);
        canvas.drawRoundRect(x, SMALL_Y - 74, right, SMALL_Y + 516 + 74, 26, 26, paint);
        float wide = right - x - 64, y = SMALL_Y - 74 + 32;
        drawPicture(canvas, app.picture.bitmap, colours.get(app), x + 32, y, x + 32 + wide, y + wide * 9 / 16, 0.72f, 0.5f);
        y += wide * 9 / 16 + 56;
        text.setTextSize(42);
        write(canvas, shorten(app.name, wide), x + 32, y, 42, Color.WHITE, Paint.Align.LEFT);
        y = drawFact(canvas, R.string.size, Facts.size(about.size), x + 32, right - 32, y + 58);
        y = drawFact(canvas, R.string.installed, ago(about.installed), x + 32, right - 32, y);
        y = drawFact(canvas, R.string.updated, ago(about.updated), x + 32, right - 32, y);
        drawFact(canvas, R.string.last_opened, ago(about.last), x + 32, right - 32, y);
        if (facts.space > 0) write(canvas, getContext().getString(R.string.free_space, Facts.size(facts.free), Facts.size(facts.space)), right - 48, 107, 36, Color.WHITE, Paint.Align.RIGHT);
    }

    private float drawFact(Canvas canvas, int what, String how, float left, float right, float y) {
        write(canvas, getContext().getString(what), left, y, 32, 0xFFC8D0F4, Paint.Align.LEFT);
        write(canvas, how, right, y, 32, Color.WHITE, Paint.Align.RIGHT);
        return y + 48;
    }

    /** Arrows where there is more. @param above how far down the upper one is, or -1 */
    private void drawMore(Canvas canvas, float x, float above, float below) {
        for (int up = -1; up <= 1; up += 2) {
            float y = up < 0 ? above : below;
            if (y < 0) continue;
            path.reset();
            path.moveTo(x, y + 12 * up);
            path.lineTo(x - 26, y - 8 * up);
            path.lineTo(x + 26, y - 8 * up);
            path.close();
            fill(Color.WHITE);
            canvas.drawPath(path, paint);
        }
    }

    // ---- The music ----

    private void drawMusic(Canvas canvas, float width, float seconds) {
        List<Apps.Item> items = lines.get(MUSIC);
        Apps.Item item = items.get(place[MUSIC]);
        float x = width / 2;
        // The disc lies on the water and turns, half red and half white
        canvas.save();
        canvas.translate(x, 560);
        fill(0x40182848);
        drawInto(canvas, glow, -560, -40, 560, 200);
        canvas.scale(1, 0.36f);
        for (int under = 16; under >= 0; under -= 16) {
            canvas.save();
            canvas.translate(0, under * 2);
            canvas.rotate(seconds * 42 % 360);
            box.set(-400, -400, 400, 400);
            for (int i = 0; i < 8; i++) {
                fill(under > 0 ? 0xFF6C2030 : i % 2 == 0 ? 0xFFD83C48 : 0xFFF4F0EE);
                canvas.drawArc(box, i * 45, 45.5f, true, paint);
            }
            canvas.restore();
        }
        stroke(0x60FFFFFF, 6);
        for (int ring = 180; ring < 400; ring += 70) canvas.drawCircle(0, 0, ring, paint);
        fill(0xFF5B7DC4);
        canvas.drawCircle(0, 0, 100, paint);
        canvas.restore();

        float high = 262, wide = high * 16 / 9, y = 330 + 10 * (float) Math.sin(seconds * 1.4);
        drawCard(canvas, item, x, y, wide, high, 1);
        write(canvas, getContext().getString(R.string.column_music), 70, 90, 56, Color.WHITE, Paint.Align.LEFT);
        write(canvas, getContext().getString(R.string.place_of, place[MUSIC] + 1, items.size()), width - 70, 90, 42, Color.WHITE, Paint.Align.RIGHT);
        text.setTextSize(56);
        write(canvas, shorten(item.name, width - 200), x, 142, 56, Color.WHITE, Paint.Align.CENTER);

        // A row of glass buttons, the chosen one is green and stays in the middle when there are many
        float step = 178, aside = Math.max(0, items.size() * step - width + 160) == 0 ? (items.size() - 1) / 2f : placePosition[MUSIC];
        for (int i = 0; i < items.size(); i++) {
            float at = x + (i - aside) * step;
            if (at < -100 || at > width + 100) continue;
            boolean chosen = i == place[MUSIC];
            drawPill(canvas, String.valueOf(i + 1), at, 818, 150, 84, 46, chosen ? 0xFF3CA45C : PAINTS[2][2], chosen ? 0xFFA0F0B0 : PAINTS[2][3], chosen ? 0.6f : 0);
        }
        write(canvas, tell(item), x, 922, 38, Color.WHITE, Paint.Align.CENTER);
    }

    // ---- The settings ----

    private void drawSettings(Canvas canvas, float width) {
        List<Apps.Item> items = lines.get(SET);
        float left = width / 2 - 690, right = width / 2 + 690;
        for (int i = (int) scroll[SET]; i < items.size() && i < scroll[SET] + ROWS; i++) {
            float row = i - scroll[SET], seen = Math.max(0, Math.min(1, Math.min(row + 1, ROWS - row)));
            if (seen < 0.05f) continue;
            Apps.Item item = items.get(i);
            float top = ROW_Y + row * ROW_STEP, middle = top + ROW_HIGH / 2, half = ROW_HIGH / 2 * seen;
            boolean chosen = i == place[SET] && line == SET;
            fill(PANEL);
            path.reset();
            // Round only at the left, the value lies in the other end
            path.addRoundRect(left, middle - half, right, middle + half, new float[]{half, half, 18, 18, 18, 18, half, half}, Path.Direction.CW);
            canvas.drawPath(path, paint);
            fill(fade(chosen ? CHOSEN : VALUE, 0.95f));
            canvas.drawRoundRect(left + 560, middle - half + 11, right - 14, middle + half - 11, 12, 12, paint);
            stroke(chosen ? Color.WHITE : 0xFFB898C8, chosen ? 6 : 3);
            canvas.drawRoundRect(left + 560, middle - half + 11, right - 14, middle + half - 11, 12, 12, paint);
            if (seen < 0.7f) continue;
            fill(chosen ? CHOSEN : PAINTS[1][2]);
            canvas.drawCircle(left + 58, middle, 42, paint);
            drawIcon(canvas, pages.get(item.id), left + 58, middle, 54, Color.WHITE);
            text.setTextSize(40);
            write(canvas, shorten(item.name, 420), left + 540, middle + 14, 40, Color.WHITE, Paint.Align.RIGHT);
            text.setTextSize(36);
            write(canvas, shorten(values.get(item), right - left - 630), left + 588, middle + 13, 36, Color.WHITE, Paint.Align.LEFT);
        }
        drawMore(canvas, width / 2, firstRow[SET] > 0 ? 44 : -1, firstRow[SET] + ROWS < items.size() ? ROW_Y + ROWS * ROW_STEP - 6 : -1);
    }

    /** What the buttons do, on two labels at the bottom. */
    private void drawHints(Canvas canvas, float width) {
        for (int i = 0; i < 2; i++) {
            float x = width / 2 + (i == 0 ? -190 : 190), y = 1002;
            boolean back = i == 0;
            drawPill(canvas, "", x, y, 340, 76, 40, back ? 0xFFB04858 : 0xFF3C8C5C, back ? 0xFFE8909C : 0xFF90D8A8, 0);
            drawKey(canvas, back, x - 108, y, 36, Color.WHITE);
            write(canvas, getContext().getString(back ? R.string.back : page == PLAY || page == MUSIC ? R.string.start : R.string.select), x - 62, y + 14, 40, Color.WHITE, Paint.Align.LEFT);
        }
    }

    private void write(Canvas canvas, String words, float x, float y, float size, int colour, Paint.Align align) {
        text.setTextAlign(align);
        text.setTextSize(size);
        text.setColor(colour);
        canvas.drawText(words, x, y, text);
    }

    // ---- Coming and telling ----

    @Override
    float startTime() {
        return 1.2f;
    }

    /** Out of white light, with a small ball that falls into the water. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        fill(fade(Color.WHITE, ScoreMenu.ease(left * 1.6f)));
        canvas.drawRect(0, 0, width, 1080, paint);
        float fall = Math.min(1, (1 - left) * 2.2f), ring = Math.max(0, (1 - left) * 2.2f - 1);
        if (ring == 0) {
            fill(0xFFE87838);
            canvas.drawCircle(width / 2, mix(-40, 840, fall * fall), 26, paint);
        }
        stroke(fade(0xFFE87838, Math.max(0, 1 - ring)), 10);
        for (int i = 0; i < 3 && ring > 0; i++) {
            float wide = Math.max(0, ring * 1100 - i * 170);
            box.set(width / 2 - wide, 840 - wide * 0.26f, width / 2 + wide, 840 + wide * 0.26f);
            canvas.drawArc(box, 0, 360, false, paint);
        }
    }

    @Override
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        float top = -150 + 190 * seen, left = width / 2 - 410;
        fill(fade(BOX, 0.94f));
        canvas.drawRoundRect(left, top, left + 820, top + 132, 66, 66, paint);
        stroke(0xFFB8C4F0, 5);
        canvas.drawRoundRect(left, top, left + 820, top + 132, 66, 66, paint);
        fill(CHOSEN);
        canvas.drawCircle(left + 68, top + 66, 46, paint);
        drawIcon(canvas, note.icon, left + 68, top + 66, 56, Color.WHITE);
        drawNoteText(canvas, note, left + 140, top + 57, 620, 40, Color.WHITE, 0xFFD8DCF8);
    }

    // ---- Soft pictures, made once because they are the same in every frame ----

    /** A flat shape as a thick solid thing: its side goes down to the right, and light falls on its upper edges. */
    private Bitmap drawSolid(int icon, int above, int below) {
        int size = 288, middle = size / 2;
        float high = size * 0.96f;
        Bitmap bitmap = Bitmap.createBitmap(size + DEEP, size + DEEP, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        for (int i = DEEP; i > 0; i--) drawIcon(canvas, icon, middle + i, middle + i, high, blend(below, Color.BLACK, 0.3f + 0.35f * i / DEEP));
        Bitmap face = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas on = new Canvas(face);
        drawIcon(on, icon, middle, middle, high, Color.WHITE);
        cover(on, size, size, new LinearGradient(0, 0, 0, size, above, below, Shader.TileMode.CLAMP), PorterDuff.Mode.SRC_IN);
        canvas.drawBitmap(face, 0, 0, null);
        Bitmap edge = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        on = new Canvas(edge);
        drawIcon(on, icon, middle, middle, high, 0xD0FFFFFF);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        drawIcon(on, icon, middle + 5, middle + 5, high, Color.WHITE);
        paint.setXfermode(null);
        canvas.drawBitmap(edge, 0, 0, null);
        return bitmap;
    }

    /** Long thin clouds. What goes over one end comes in at the other one. */
    private Bitmap drawClouds() {
        int wide = 1024, high = 256;
        Bitmap bitmap = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Random random = new Random(11);
        for (int i = 0; i < 130; i++) {
            float x = random.nextFloat() * wide, y = 40 + random.nextFloat() * (high - 80), half = 50 + random.nextFloat() * 130, thick = 8 + random.nextFloat() * 24;
            fill(fade(i % 4 == 0 ? 0xFF5E8CB8 : 0xFFC8E2EE, 0.10f + 0.22f * random.nextFloat()));
            for (int again = -1; again <= 1; again++) drawInto(canvas, glow, x + again * wide - half, y - thick, x + again * wide + half, y + thick);
        }
        return bitmap;
    }

    /** Short lines of light, in one strip for each part of the water. */
    private Bitmap drawWaves() {
        int wide = 1024, strip = 16;
        Bitmap bitmap = Bitmap.createBitmap(wide, strip * WAVES, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Random random = new Random(5);
        for (int i = 0; i < 34 * WAVES; i++) {
            float x = random.nextFloat() * wide, half = 14 + random.nextFloat() * 52, y = i % WAVES * strip + 3 + random.nextFloat() * (strip - 6), thick = 1 + random.nextFloat() * 1.6f;
            fill(fade(i % 3 == 0 ? 0xFF24489C : 0xFFC4DCF8, 0.35f + 0.5f * random.nextFloat()));
            for (int again = -1; again <= 1; again++) drawInto(canvas, glow, x + again * wide - half, y - thick, x + again * wide + half, y + thick);
        }
        return bitmap;
    }
}
