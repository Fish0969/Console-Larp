package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A row of square apps over a calm blue background, which is drawn behind this view. The chosen app is always at the
 * same place and much bigger, and the small icons at the top come down when they are chosen.
 */
final class RowMenu extends Menu {

    // Looks: change these freely
    private static final int LETTERS = 0xFFF2F5FC, SOFT_LETTERS = 0xFFC3CDE6;
    private static final int FRAME = 0xFF8ADBFF, FRAME_GLOW = 0xFF36B4F5, BOX = 0xE60C1229, BOX_LINE = 0x14A0B4E6;
    private static final int USER_BACK = 0xFFC3CEE0, USER_COLOUR = 0xFF4C6496;
    // The apps: a small one, the chosen one, and where the ones beside it start
    private static final float SMALL = 221, GAP = 225, SMALL_Y = 225, BIG = 350, BIG_X = 339, BIG_Y = 189;
    private static final float BEFORE_X = 99, NEXT_X = 708, BAR = 69;
    private static final float NAME_Y = 590, NAME_SIZE = 63, KIND_Y = 645, KIND_SIZE = 36;
    private static final float INFO_GAP = 10, INFO_LINE = 48, INFO_SIZE = 29;
    // The icons at the top: small, and big when one of them is chosen. Then the apps are lower and darker
    private static final float ICON_Y = 102, ICON_X = 127.5f, ICON_SIZE = 50, ICON_GAP = 0.047f;
    private static final float USER_X = 0.566f, USER_SIZE = 67, RIGHT_X = 330;
    private static final float OPEN_Y = 236, OPEN_X = 158, OPEN_SIZE = 80, OPEN_GAP = 134, CHOSEN_SIZE = 1.3f;
    private static final float LINE_Y = 147, DOWN = 236, DARKER = 0.5f;
    private static final float BOTTOM_Y = 942, HINT_Y = 974, SIDE = 97.5f;

    private static final int TILES = 0, ICONS = 1;

    private static final class Tile {
        final Apps.Item item;
        final Bitmap back;
        final String kind;
        /** The lines in the box under it: what is counted, and which one of them it is. */
        final String[] counted, number;

        Tile(Apps.Item item, String kind, String[] counted, String[] number) {
            this.item = item;
            this.kind = kind;
            this.counted = counted;
            this.number = number;
            back = softColours(item.picture.bitmap, 1);
        }
    }

    private final List<Tile> tiles = new ArrayList<>();
    private final Map<String, Integer> icons;
    /** How many icons are left of the user. */
    private int beforeUser;

    private final Typeface thin, normal;
    private final Bitmap glow = drawGlow(), bar = drawBar(), bottom = drawBottom(), divider = drawDivider(), shine = drawShine();

    RowMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        thin = Typeface.createFromAsset(context.getAssets(), "selawik-light.ttf");
        normal = Typeface.createFromAsset(context.getAssets(), "selawik.ttf");
        icons = loadPageIcons();
        loadIcon(R.drawable.line_user);
    }

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        // Videos first, because this is a TV
        List<Apps.Column> order = new ArrayList<>(columns);
        order.sort(Comparator.comparing(column -> column.kind != Apps.VIDEO));
        Map<String, Apps.Item> all = new LinkedHashMap<>();
        for (Apps.Column column : order) {
            for (Apps.Item item : column.items) all.put(item.id, item);
        }

        // The store is first, and the user is in front of the TV settings
        List<Apps.Item> top = new ArrayList<>(), apps = new ArrayList<>();
        for (Object[] button : TileMenu.BUTTONS) {
            if (button == TileMenu.BUTTONS[0]) continue;
            if (button[0].equals(Settings.ACTION_SETTINGS)) {
                beforeUser = top.size();
                Apps.Item user = all.remove((String) TileMenu.BUTTONS[0][0]);
                if (user != null) top.add(user);
            }
            Apps.Item item = all.remove((String) button[0]);
            if (item == null) continue;
            if (item.id.equals(Apps.STORE)) top.add(0, item);
            else top.add(item);
        }
        // The other settings pages are all behind the icon of the TV settings
        for (Apps.Item item : all.values()) {
            if (item.about == null) apps.add(item);
        }

        List<String> before = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).isEmpty()) before.add(lines.get(i).get(place[i]).id);
        }
        tiles.clear();
        for (Apps.Item item : apps) tiles.add(tileOf(item, apps, columns));
        setLines(Arrays.asList(apps, top), TILES, stayOn);
        // The row that is not chosen stays where it was, too
        int other = line == TILES ? ICONS : TILES;
        for (int i = 0; i < lines.get(other).size(); i++) {
            if (before.contains(lines.get(other).get(i).id)) placePosition[other] = place[other] = i;
        }
    }

    private Tile tileOf(Apps.Item item, List<Apps.Item> apps, List<Apps.Column> columns) {
        String kind = kindOf(columns, item);
        String all = getContext().getString(R.string.column_apps);
        String place = getContext().getString(R.string.place_of, apps.indexOf(item) + 1, apps.size());
        List<Apps.Item> same = new ArrayList<>(apps);
        same.removeIf(other -> !kindOf(columns, other).equals(kind));
        // Nobody needs to know that it is the first of one
        if (kind.equals(all) || same.size() == 1) return new Tile(item, kind, new String[]{all}, new String[]{place});
        return new Tile(item, kind, new String[]{all, kind}, new String[]{place,
                getContext().getString(R.string.place_of, same.indexOf(item) + 1, same.size())});
    }

    /** The icons are above the apps. */
    @Override
    void go(int x, int y) {
        move(-y, x);
    }

    // ---- Drawing ----

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        // How far the icons at the top have come down
        float open = lines.isEmpty() ? 0 : close(ICONS, linePosition);
        fill(Color.WHITE);
        float down = Math.round(open * DOWN), lineY = LINE_Y + down;
        drawInto(canvas, divider, 0, lineY - 1.5f, width, lineY + 1.5f);
        if (!tiles.isEmpty()) {
            canvas.save();
            canvas.translate(0, down);
            drawTiles(canvas, width, open, now);
            canvas.restore();
        }
        fill(Color.WHITE);
        drawInto(canvas, bottom, 0, BOTTOM_Y, width, 1080);
        drawHint(canvas);
        drawText(canvas, clock(), width - SIDE, ICON_Y + 13, 38, thin, LETTERS, Paint.Align.RIGHT);
        if (!lines.isEmpty()) drawIcons(canvas, width, open);
    }

    private void drawTiles(Canvas canvas, float width, float open, long now) {
        float position = placePosition[TILES];
        for (int i = Math.max(0, (int) position - 1); i < tiles.size() && leftOf(i - position) < width; i++) {
            drawTile(canvas, tiles.get(i), leftOf(i - position), close(i, position), open);
        }
        // The frame, the name and the box change softly from one app to the next
        float light = 0.85f + 0.15f * (float) Math.sin(now / 500.0);
        for (int i = Math.max(0, (int) position); i < tiles.size() && i <= position + 1; i++) {
            float chosen = close(i, position);
            if (chosen == 0) continue;
            Tile tile = tiles.get(i);
            float left = leftOf(i - position), size = sizeOf(chosen), end = topOf(chosen) + size + barOf(chosen);
            drawFrame(canvas, left, chosen, chosen * (1 - open), light);
            // Only one of them is seen at a time, so that no letters lie on others
            float seen = Math.max(0, 2 * chosen - 1);
            text.setTypeface(thin);
            text.setTextSize(NAME_SIZE);
            float x = Math.max(NEXT_X, left + size + NEXT_X - BIG_X - BIG);
            drawText(canvas, shorten(tile.item.name, width - SIDE - x), x, NAME_Y, NAME_SIZE, thin,
                    fade(LETTERS, seen * mix(1, 0.35f, open)), Paint.Align.LEFT);
            drawText(canvas, tile.kind, x + 3, KIND_Y, KIND_SIZE, thin, fade(LETTERS, 0.85f * seen * mix(1, 0.35f, open)), Paint.Align.LEFT);
            drawInfo(canvas, tile, left, end + INFO_GAP, left + size, seen * Math.max(0, 1 - 2 * open));
        }
    }

    // Apps are only at whole numbers, otherwise their edges flicker while they move

    /** @param away how many places it is away from the chosen one, in between while moving */
    private static float leftOf(float away) {
        if (away >= 1) return Math.round(NEXT_X + (away - 1) * GAP);
        if (away <= -1) return Math.round(BEFORE_X + (away + 1) * GAP);
        return Math.round(mix(BIG_X, away > 0 ? NEXT_X : BEFORE_X, Math.abs(away)));
    }

    private static float sizeOf(float chosen) {
        return Math.round(mix(SMALL, BIG, chosen));
    }

    private static float topOf(float chosen) {
        return Math.round(mix(SMALL_Y, BIG_Y, chosen));
    }

    private static float barOf(float chosen) {
        return Math.round(BAR * chosen);
    }

    /** @param chosen 1 when it is the chosen one, which is bigger and has a bar under its picture */
    private void drawTile(Canvas canvas, Tile tile, float left, float chosen, float open) {
        float size = sizeOf(chosen), top = topOf(chosen), end = top + size + barOf(chosen);
        drawPicture(canvas, tile.item.picture.bitmap, tile.back, left, top, left + size, top + size, 0.62f, 0.5f);
        if (chosen > 0) {
            fill(Color.WHITE);
            drawInto(canvas, bar, left, top + size, left + size, end);
            drawText(canvas, getContext().getString(R.string.start), left + size / 2, top + size + 43, 33, normal,
                    fade(LETTERS, Math.max(0, chosen * 3 - 2)), Paint.Align.CENTER);
        }
        fill(fade(Color.BLACK, DARKER * open));
        canvas.drawRect(left, top, left + size, end, paint);
    }

    private void drawFrame(Canvas canvas, float left, float chosen, float seen, float light) {
        float size = sizeOf(chosen), top = topOf(chosen), end = top + size + barOf(chosen);
        fill(fade(Color.WHITE, seen * light));
        drawInto(canvas, glow, left - 36, top - 36, left + size + 36, end + 36);
        stroke(fade(FRAME, seen), 6);
        canvas.drawRoundRect(left - 3, top - 3, left + size + 3, end + 3, 3, 3, paint);
    }

    /** The dark box under the chosen app, it moves with it. */
    private void drawInfo(Canvas canvas, Tile tile, float left, float top, float right, float seen) {
        if (seen == 0) return;
        fill(fade(BOX, seen * (BOX >>> 24) / 255));
        canvas.drawRect(left, top, right, top + 9 + tile.counted.length * INFO_LINE, paint);
        for (int i = 0; i < tile.counted.length; i++) {
            float y = top + 38 + i * INFO_LINE;
            drawText(canvas, tile.counted[i], left + 11, y, INFO_SIZE, normal, fade(SOFT_LETTERS, seen), Paint.Align.LEFT);
            drawText(canvas, tile.number[i], right - 11, y, INFO_SIZE, normal, fade(SOFT_LETTERS, seen), Paint.Align.RIGHT);
            if (i == 0) continue;
            fill(fade(BOX_LINE, seen * (BOX_LINE >>> 24) / 255));
            canvas.drawRect(left + 11, y - 34, right - 11, y - 32, paint);
        }
    }

    /** The settings pages, the store and the user. */
    private void drawIcons(Canvas canvas, float width, float open) {
        List<Apps.Item> top = lines.get(ICONS);
        float openGap = Math.min(OPEN_GAP, (width - 2 * OPEN_X) / (top.size() - 1));
        float y = mix(ICON_Y, OPEN_Y, open);
        for (int i = 0; i < top.size(); i++) {
            Apps.Item item = top.get(i);
            boolean user = item.id.equals(TileMenu.BUTTONS[0][0]);
            float small = i < beforeUser ? ICON_X + i * width * ICON_GAP
                    : user ? width * USER_X : width - RIGHT_X - (top.size() - 1 - i) * width * ICON_GAP;
            float chosen = close(i, placePosition[ICONS]) * open;
            float x = mix(small, OPEN_X + i * openGap, open), bigger = mix(1, CHOSEN_SIZE, chosen);
            float openSize = OPEN_SIZE * openGap / OPEN_GAP; // smaller on a narrow screen
            float size = mix(ICON_SIZE, openSize, open) * bigger;
            if (chosen > 0) {
                fill(fade(Color.WHITE, 0.55f * chosen));
                drawInto(canvas, shine, x - 120, y - 120, x + 120, y + 120);
            }
            int colour = fade(LETTERS, mix(1, mix(0.75f, 1, chosen), open));
            if (user) {
                float half = mix(USER_SIZE, openSize, open) * bigger / 2;
                fill(USER_BACK);
                canvas.drawRect(x - half, y - half, x + half, y + half, paint);
                fill(fade(LETTERS, chosen));
                canvas.drawRect(x - half, y - half, x + half, y + half, paint);
                drawIcon(canvas, R.drawable.line_user, x, y + half * 0.14f, half * 1.6f, USER_COLOUR);
                drawText(canvas, item.name, x + half + 10, y + 10, 30, thin, fade(LETTERS, Math.max(0, 1 - 4 * open)),
                        Paint.Align.LEFT);
            } else {
                drawIcon(canvas, icons.get(item.id), x, y, size, colour);
            }
            // Not before the apps have made room for it, and only one at a time
            float seen = Math.max(0, 2 * close(i, placePosition[ICONS]) - 1) * Math.max(0, 4 * open - 3);
            if (seen == 0) continue;
            // The name stays on the screen, also under the first and the last icon
            text.setTypeface(thin);
            text.setTextSize(42);
            float half = text.measureText(item.name) / 2;
            drawText(canvas, item.name, Math.max(SIDE + half, Math.min(width - SIDE - half, x)), y + 108, 42, thin,
                    fade(LETTERS, seen), Paint.Align.CENTER);
        }
    }

    private void drawHint(Canvas canvas) {
        fill(0xFF3A3F4C);
        canvas.drawCircle(125, HINT_Y, 21, paint);
        drawText(canvas, getContext().getString(R.string.ok), 125, HINT_Y + 7.5f, 21, normal, LETTERS, Paint.Align.CENTER);
        drawText(canvas, getContext().getString(R.string.enter), 156, HINT_Y + 10.5f, 31, normal, SOFT_LETTERS, Paint.Align.LEFT);
    }

    private void drawText(Canvas canvas, String words, float x, float y, float size, Typeface letters, int colour,
                          Paint.Align align) {
        text.setTypeface(letters);
        text.setTextSize(size);
        text.setTextAlign(align);
        text.setColor(colour);
        canvas.drawText(words, x, y, text);
    }

    // ---- Soft pictures, made once because they are the same in every frame ----

    /** The light around the chosen app: many lines on top of each other, so the middle is the brightest. */
    private static Bitmap drawGlow() {
        int width = (int) (BIG + 72) / 2, height = (int) (BIG + BAR + 72) / 2;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setStyle(Paint.Style.STROKE);
        for (int i = 1; i <= 11; i++) {
            pen.setStrokeWidth(i * 2);
            pen.setColor(fade(FRAME_GLOW, 0.2f * (1 - i / 12f)));
            canvas.drawRoundRect(16.5f, 16.5f, width - 16.5f, height - 16.5f, 3, 3, pen);
        }
        return bitmap;
    }

    /** The dark bar under the chosen picture, a bit lighter in the middle. */
    private static Bitmap drawBar() {
        Bitmap bitmap = Bitmap.createBitmap(64, 16, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        cover(canvas, 64, 16, new LinearGradient(0, 0, 0, 16, 0xFF18233F, 0xFF090F1F, Shader.TileMode.CLAMP), null);
        cover(canvas, 64, 16, new LinearGradient(0, 0, 64, 0, new int[]{0x90000000, 0, 0, 0x90000000},
                new float[]{0, 0.35f, 0.65f, 1}, Shader.TileMode.CLAMP), null);
        return bitmap;
    }

    /** Nearly black, but a bit of the background shines through, and there is some blue light in the middle. */
    private static Bitmap drawBottom() {
        Bitmap bitmap = Bitmap.createBitmap(480, 69, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        cover(canvas, 480, 69, new LinearGradient(0, 0, 0, 69, new int[]{0xE0101320, 0xFA000000, 0xE8020417},
                new float[]{0, 0.04f, 1}, Shader.TileMode.CLAMP), null);
        canvas.translate(250, 74);
        canvas.scale(1, 0.32f);
        Paint light = new Paint();
        light.setShader(new RadialGradient(0, 0, 130, new int[]{0x3A307CC8, 0x1C1F5CA8, 0}, new float[]{0, 0.5f, 1},
                Shader.TileMode.CLAMP));
        canvas.drawCircle(0, 0, 130, light);
        return bitmap;
    }

    /** The thin line under the icons. */
    private static Bitmap drawDivider() {
        Bitmap bitmap = Bitmap.createBitmap(256, 4, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 256, 4, new LinearGradient(0, 0, 256, 0, new int[]{0, 0x34FFFFFF, 0x34FFFFFF, 0},
                new float[]{0, 0.25f, 0.45f, 0.85f}, Shader.TileMode.CLAMP), null);
        return bitmap;
    }

    /** The light behind the chosen icon. */
    private static Bitmap drawShine() {
        Bitmap bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 64, 64, new RadialGradient(32, 32, 32, new int[]{0xA0BFE4FF, 0x4090CCFF, 0},
                new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP), null);
        return bitmap;
    }
}
