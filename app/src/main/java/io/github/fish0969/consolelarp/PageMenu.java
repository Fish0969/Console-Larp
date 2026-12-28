package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.format.DateFormat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** The third style: a dark room with pages of tiles, and the names of the pages above them. */
final class PageMenu extends Menu {

    // Looks: change these freely
    private static final int GREEN = 0xFF62B81F, BUTTON = 0xFF6DB33F, STATUS = 0xFFB4B6B8, USER = 0xFF404347;
    private static final float TAB_X = 281, TAB_Y = 248, TAB_SIZE = 49, TAB_GAP = 53, CHOSEN_TAB = 0.75f, OTHER_TAB = 0.36f;
    // Tiles: small and square, wide, and the big one
    private static final float HIGH = 222, SQUARE = 222, WIDE = 296, BIG = 600, BIG_HIGH = 450, GAP = 6;
    private static final float PAGE_Y = 559, FULL_PAGE = 1214;
    // The pages before and after are smaller, darker, and only a bit of them is seen
    private static final float SIDE_SIZE = 0.784f, SIDE_SEEN = 111;
    private static final int SIDE_DARK = 0x992D2E31;
    private static final float NAME_SIZE = 33, BIG_NAME_SIZE = 36, NAME_X = 12, NAME_Y = 14, LINE = 38, ABOUT_LINE = 47;
    private static final int NAME = 0xFFE8EAE8, ABOUT = 0xFFA0A2A2, FRAME = 0xE0F0F2F0;

    /** The room from top to bottom: how far down on a screen that is 270 high, and the colour there. */
    private static final int[] ROOM_COLOURS = {0xFF040406, 0xFF121214, 0xFF1E1E20, 0xFF27282A, 0xFF343538,
            0xFF383A3D, 0xFF3A3D41, 0xFF3C3E43, 0xFF434449, 0xFF4F5054, 0xFF69696C, 0xFF7D7D7F, 0xFF8B8B8D,
            0xFF949496, 0xFF929294, 0xFF828284, 0xFF717173, 0xFF5A5A5C, 0xFF444446, 0xFF333335, 0xFF222224};
    private static final int[] ROOM_PLACES = {0, 10, 30, 50, 70, 90, 110, 120, 140, 150, 160, 170, 180,
            190, 200, 210, 220, 230, 240, 250, 270};
    /** The left and the right side are darker. */
    private static final int[] SIDE_COLOURS = {0x80000000, 0x5E000000, 0x4A000000, 0x1A000000, 0, 0x08000000,
            0x1A000000, 0x45000000, 0x80000000};
    private static final float[] SIDE_PLACES = {0, 0.05f, 0.1f, 0.2f, 0.3f, 0.5f, 0.75f, 0.9f, 1};

    /** The order of the pages, by the kinds in Apps. */
    private static final int[] ORDER = {Apps.HOME, Apps.VIDEO, Apps.GAMES, Apps.MUSIC, Apps.PHOTOS,
            Apps.APPS, Apps.SETTINGS};

    private static final class Tile {
        final Apps.Item item;
        final String[] name;
        /** A grey line under the name, or null. */
        final String about;
        /** Soft colours: behind an icon, or over the upper and the lower edge of a wide picture. */
        final Bitmap back;

        Tile(Apps.Item item, String[] name, String about, Bitmap back) {
            this.item = item;
            this.name = name;
            this.about = about;
            this.back = back;
        }
    }

    private static final class Page {
        final String tab;
        final List<Tile> tiles = new ArrayList<>();
        /** Left, top, right and bottom of every tile. The middle of the page is at 0. */
        final List<float[]> boxes = new ArrayList<>();
        float width = -GAP;
        /** Where the dots start: under the big tile. */
        float dots = -1;

        Page(String tab) {
            this.tab = tab;
        }
    }

    private final List<Page> pages = new ArrayList<>();
    /** What is a green tile, and the icon on it. Everything else shows its own picture. */
    private final Map<String, Integer> green = new HashMap<>();

    private final Typeface thin, normal;
    private final Bitmap room = drawRoom(), shade = drawShade(), shadow = drawShadow();
    private String clock = "";
    /** What kind of app the big tile of the first page is. */
    private String firstKind;

    /** How far the chosen tile has grown, from 0 to 1. */
    private float grown;
    private float[] grownBox;

    PageMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        thin = Typeface.createFromAsset(context.getAssets(), "selawik-light.ttf");
        normal = Typeface.createFromAsset(context.getAssets(), "selawik.ttf");
        for (Object[] page : Apps.PAGES) green.put((String) page[4], (Integer) page[1]);
        green.put("com.android.vending", R.drawable.line_store);
        for (int icon : green.values()) loadIcon(icon);
        loadIcon(R.drawable.line_user);
    }

    // ---- What is on which page ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        List<List<Apps.Item>> kinds = new ArrayList<>();
        for (int i = 0; i < Apps.NAMES.length; i++) kinds.add(new ArrayList<>());
        for (Apps.Column column : columns) kinds.get(column.kind).addAll(column.items);

        List<Apps.Item> home = kinds.get(Apps.HOME), settings = kinds.get(Apps.SETTINGS), apps = kinds.get(Apps.APPS);
        while (home.size() > 2) settings.add(home.remove(2));
        // The network has no page here: its settings are with the others, and browsers are apps
        int place = Math.min(2, settings.size());
        for (Apps.Item item : kinds.get(Apps.NETWORK)) {
            if (green.containsKey(item.id)) settings.add(place++, item);
            else apps.add(item);
        }
        for (Apps.Item item : settings) {
            if (item.id.equals(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS)) apps.add(0, item);
        }
        settings.removeAll(apps);
        // Every page with apps starts with the same green tiles, and the last one borrows apps until it is full
        List<Apps.Item> squares = new ArrayList<>(apps);
        squares.removeIf(item -> !green.containsKey(item.id));
        for (int kind : new int[]{Apps.VIDEO, Apps.GAMES, Apps.MUSIC, Apps.PHOTOS}) {
            List<Apps.Item> items = kinds.get(kind);
            for (Apps.Item item : items) {
                if (apps.size() < squares.size() + 5) apps.add(item);
            }
            if (!items.isEmpty()) items.addAll(squares);
        }
        // The first page also shows the first three apps, videos first because this is a TV
        String first = null;
        int free = 3;
        for (int kind : ORDER) {
            for (Apps.Item item : kinds.get(kind)) {
                if (green.containsKey(item.id) || home.contains(item) || free == 0) continue;
                home.add(item);
                free--;
                if (first == null) {
                    first = item.id;
                    firstKind = getContext().getString(Apps.NAMES[kind]);
                }
            }
        }

        pages.clear();
        for (int kind : ORDER) addTab(getContext().getString(Apps.NAMES[kind]).toLowerCase(Locale.ENGLISH), kinds.get(kind));

        List<List<Apps.Item>> lines = new ArrayList<>();
        for (Page page : pages) {
            List<Apps.Item> items = new ArrayList<>();
            for (Tile tile : page.tiles) items.add(tile.item);
            lines.add(items);
        }
        if (!lines.isEmpty()) setLines(lines, 0, stayOn == null ? first : stayOn);
    }

    /** Green tiles are on the left, then up to five apps. The other pages have three to five apps. */
    private void addTab(String tab, List<Apps.Item> items) {
        List<Apps.Item> squares = new ArrayList<>(items), apps = new ArrayList<>(items);
        squares.removeIf(item -> !green.containsKey(item.id));
        apps.removeAll(squares);
        float greenWide = pages.isEmpty() ? WIDE : SQUARE; // wide only on the first page
        for (int i = 0; i < squares.size(); i += 2) {
            addTiles(tab, squares.subList(i, Math.min(i + 2, squares.size())), greenWide, HIGH);
        }
        int count;
        for (int i = 0; i < apps.size(); i += count) {
            boolean besideGreen = i == 0 && !squares.isEmpty();
            int left = apps.size() - i;
            // Better 3 and 3 than 5 and then one alone on the last page
            count = left == 6 || left == 7 ? 3 : Math.min(5, left);
            List<Apps.Item> part = apps.subList(i, i + count);
            if (count == 2) {
                float wide = besideGreen ? BIG_HIGH : BIG;
                addTiles(tab, part.subList(0, 1), wide, BIG_HIGH);
                addTiles(tab, part.subList(1, 2), wide, BIG_HIGH);
                continue;
            }
            if (count == 4 && besideGreen) {
                addTiles(tab, part.subList(0, 2), WIDE, HIGH);
                addTiles(tab, part.subList(2, 4), WIDE, HIGH);
                continue;
            }
            if (count == 4) {
                addTiles(tab, part.subList(0, 1), BIG_HIGH, BIG_HIGH);
                addTiles(tab, part.subList(1, 3), WIDE, HIGH);
                addTiles(tab, part.subList(3, 4), BIG_HIGH, BIG_HIGH);
                continue;
            }
            if (count == 5 && besideGreen) {
                addTiles(tab, part.subList(0, 1), BIG_HIGH, BIG_HIGH);
                addTiles(tab, part.subList(1, 3), SQUARE, HIGH);
                addTiles(tab, part.subList(3, 5), WIDE, HIGH);
                continue;
            }
            if (count == 5) addTiles(tab, part.subList(3, 5), WIDE, HIGH);
            addTiles(tab, part.subList(0, 1), BIG, BIG_HIGH);
            if (count > 1) addTiles(tab, part.subList(1, 3), WIDE, HIGH);
        }
    }

    /** One tile, or two on top of each other. They get a new page when this one is full. */
    private void addTiles(String tab, List<Apps.Item> items, float wide, float high) {
        Page page = pages.isEmpty() ? null : pages.get(pages.size() - 1);
        if (page == null || !page.tab.equals(tab) || page.width + GAP + wide > FULL_PAGE) {
            page = new Page(tab);
            pages.add(page);
        }
        float left = page.width + GAP, top = -BIG_HIGH / 2;
        if (high == BIG_HIGH && page.dots < 0) page.dots = left;
        String about = pages.size() == 1 && high == BIG_HIGH && page.dots == left ? firstKind : null;
        for (Apps.Item item : items) {
            page.tiles.add(new Tile(item, linesOf(item.name, high == BIG_HIGH ? BIG_NAME_SIZE : NAME_SIZE, wide - 2 * NAME_X), about,
                    green.containsKey(item.id) ? null : softColours(item.picture.bitmap, wide / high)));
            page.boxes.add(new float[]{left, top, left + wide, top + high});
            top += high + GAP;
        }
        page.width = left + wide;
    }

    /** A long name gets a second line. */
    private String[] linesOf(String name, float size, float wide) {
        text.setTypeface(normal);
        text.setTextSize(size);
        for (int i = name.lastIndexOf(' '); i > 0 && text.measureText(name) > wide; i = name.lastIndexOf(' ', i - 1)) {
            if (text.measureText(name.substring(0, i)) > wide) continue;
            return new String[]{name.substring(0, i), shorten(name.substring(i + 1), wide)};
        }
        return new String[]{shorten(name, wide)};
    }

    private String shorten(String name, float wide) {
        return TextUtils.ellipsize(name, text, wide, TextUtils.TruncateAt.END).toString();
    }

    @Override
    void go(int x, int y) {
        if (pages.isEmpty()) return;
        float[] from = pages.get(line).boxes.get(place[line]);
        int next = Motion.next(pages.get(line).boxes, from, x, y);
        if (next >= 0) {
            move(0, next - place[line]);
            return;
        }
        int other = line + x;
        if (x == 0 || other < 0 || other >= pages.size()) return;
        // Comes in from the side of the next page, at the same height
        Page page = pages.get(other);
        float side = x > 0 ? 0 : page.width;
        next = Motion.next(page.boxes, new float[]{side, from[1], side, from[3]}, x, 0);
        move(x, next - place[other]);
    }

    // ---- Drawing ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        if (pages.isEmpty()) return moving;
        float[] chosen = pages.get(line).boxes.get(place[line]);
        if (chosen != grownBox) grown = 0;
        grownBox = chosen;
        grown = Motion.approach(grown, 1, seconds);
        return moving || grown != 1;
    }

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        box.set(0, 0, width, 1080);
        fill(Color.WHITE);
        canvas.drawBitmap(room, null, box, paint);
        drawStatus(canvas, width);
        if (pages.isEmpty()) return;
        drawTabs(canvas, width);
        // The chosen page last, because it is in front
        for (int i = 0; i < pages.size(); i++) {
            if (i != line && Math.abs(i - linePosition) < 2) drawPage(canvas, i, width);
        }
        drawPage(canvas, line, width);
    }

    /** The names, and a dot for every page of the chosen one when it has more than one. */
    private void drawTabs(Canvas canvas, float width) {
        float x = (width - 1920) / 2 + TAB_X;
        text.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i < pages.size(); ) {
            String tab = pages.get(i).tab;
            int start = i;
            float chosen = 0, left = 0;
            for (; i < pages.size() && pages.get(i).tab.equals(tab); i++) {
                chosen += close(i, linePosition);
                left += close(i, linePosition) * ((width - pages.get(i).width) / 2 + Math.max(0, pages.get(i).dots));
            }

            text.setTypeface(thin);
            text.setTextSize(TAB_SIZE);
            text.setColor(fade(Color.WHITE, mix(OTHER_TAB, CHOSEN_TAB, chosen)));
            canvas.drawText(tab, x, TAB_Y, text);
            x += text.measureText(tab) + TAB_GAP;

            for (int dot = start; i - start > 1 && chosen > 0 && dot < i; dot++) {
                float here = close(dot, linePosition), dotX = left / chosen + 6 + (dot - start) * 18;
                fill(fade(Color.WHITE, 0.25f * here));
                canvas.drawCircle(dotX, 805, 11, paint);
                fill(fade(Color.WHITE, chosen * mix(0.65f, 1, here)));
                canvas.drawCircle(dotX, 805, mix(3.5f, 6.5f, here), paint);
            }
        }
    }

    private void drawPage(Canvas canvas, int index, float width) {
        Page page = pages.get(index);
        float away = index - linePosition, side = Math.min(1, Math.abs(away));
        float size = mix(1, SIDE_SIZE, side);
        float seen = SIDE_SEEN * Math.max(0, Math.min(1, 2 - Math.abs(away)));
        float left = (width - page.width) / 2;
        left = mix(left, away > 0 ? width - seen : seen - page.width * size, side);

        canvas.save();
        canvas.translate(left, PAGE_Y);
        canvas.scale(size, size);
        fill(fade(Color.BLACK, mix(0.22f, 0.12f, side)));
        box.set(-40, 273, page.width + 40, 319);
        canvas.drawBitmap(shadow, null, box, paint);
        for (int i = 0; i < page.tiles.size(); i++) {
            if (index != line || i != place[line]) drawTile(canvas, page.tiles.get(i), page.boxes.get(i), 0, side);
        }
        if (index == line) drawTile(canvas, page.tiles.get(place[line]), page.boxes.get(place[line]), grown, side);
        canvas.restore();
    }

    /**
     * @param chosen 1 when it is the chosen one, which is a bit bigger and has a frame
     * @param side   1 when its page is at the side, where it is dark
     */
    private void drawTile(Canvas canvas, Tile tile, float[] at, float chosen, float side) {
        float left = at[0] - 2 * chosen, top = at[1] - 2 * chosen, right = at[2] + 2 * chosen, bottom = at[3] + 2 * chosen;
        float wide = right - left, high = bottom - top, middle = (left + right) / 2;
        Integer icon = green.get(tile.item.id);
        if (icon != null) {
            fill(GREEN);
            canvas.drawRect(left, top, right, bottom, paint);
            drawIcon(canvas, icon, middle, top + high * 0.42f, 86, Color.WHITE);
        } else {
            fill(Color.WHITE);
            canvas.drawRect(left, top, right, bottom, paint);
            // Wide pictures reach from edge to edge, icons are a bit higher because of the name
            Bitmap picture = tile.item.picture.bitmap;
            boolean banner = isBanner(picture), big = at[3] - at[1] == BIG_HIGH;
            float pictureWide = banner ? wide : high * 0.56f;
            float pictureHigh = pictureWide * picture.getHeight() / picture.getWidth();
            float pictureTop = top + high * (banner ? 0.5f : 0.42f) - pictureHigh / 2;
            if (!banner) drawInto(canvas, tile.back, left, top, right, bottom);
            drawInto(canvas, picture, middle - pictureWide / 2, pictureTop, middle + pictureWide / 2, pictureTop + pictureHigh);
            if (banner) drawInto(canvas, tile.back, left, top, right, bottom);
            fill(fade(Color.BLACK, big ? 1 : 0.8f));
            drawInto(canvas, shade, left, top + high * (big ? 0.55f : 0.45f), right, bottom);
        }

        text.setTypeface(normal);
        text.setTextSize(at[3] - at[1] == BIG_HIGH ? BIG_NAME_SIZE : NAME_SIZE);
        text.setTextAlign(Paint.Align.LEFT);
        float bottomLine = at[3] - NAME_Y;
        if (tile.about != null) {
            text.setColor(ABOUT);
            canvas.drawText(tile.about, at[0] + NAME_X, bottomLine, text);
            bottomLine -= ABOUT_LINE;
        }
        text.setColor(NAME);
        for (int i = 0; i < tile.name.length; i++) {
            canvas.drawText(tile.name[i], at[0] + NAME_X, bottomLine - (tile.name.length - 1 - i) * LINE, text);
        }

        fill(fade(SIDE_DARK, side * (SIDE_DARK >>> 24) / 255));
        canvas.drawRect(left, top, right, bottom, paint);
        if (chosen == 0) return;
        stroke(fade(FRAME, chosen * (1 - side) * (FRAME >>> 24) / 255), 4);
        canvas.drawRect(left - 2, top - 2, right + 2, bottom + 2, paint);
    }

    private void drawInto(Canvas canvas, Bitmap picture, float left, float top, float right, float bottom) {
        box.set(left, top, right, bottom);
        canvas.drawBitmap(picture, null, box, paint);
    }

    /** The time at the top right, and what the middle button does at the bottom left. */
    private void drawStatus(Canvas canvas, float width) {
        if (isNewMinute()) clock = DateFormat.getTimeFormat(getContext()).format(new Date());
        text.setTypeface(normal);
        text.setTextSize(30);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setColor(STATUS);
        canvas.drawText(clock, width - 179, 99, text);
        fill(USER);
        canvas.drawRect(width - 164, 64, width - 115, 113, paint);
        drawIcon(canvas, R.drawable.line_user, width - 139.5f, 90, 40, STATUS);

        fill(BUTTON);
        canvas.drawCircle(228, 980, 19, paint);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(28);
        text.setColor(Color.WHITE);
        canvas.drawText("A", 228, 990, text);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(29);
        text.setColor(0xFFE2E2E3);
        canvas.drawText(getContext().getString(R.string.select), 258, 990, text);
    }

    // ---- Soft pictures, made once because they are the same in every frame ----

    private static Bitmap drawRoom() {
        float[] places = new float[ROOM_PLACES.length];
        for (int i = 0; i < places.length; i++) places[i] = ROOM_PLACES[i] / 270f;
        Bitmap bitmap = Bitmap.createBitmap(480, 270, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        cover(canvas, 480, 270, new LinearGradient(0, 0, 0, 270, ROOM_COLOURS, places, Shader.TileMode.CLAMP), null);
        cover(canvas, 480, 270, new LinearGradient(0, 0, 480, 0, SIDE_COLOURS, SIDE_PLACES, Shader.TileMode.CLAMP), null);
        return bitmap;
    }

    /** Lies over the lower part of a picture, so that its name can be read. It starts and ends softly. */
    private static Bitmap drawShade() {
        int[] colours = new int[13];
        for (int i = 0; i < colours.length; i++) {
            float dark = Math.min(1, i / 9f);
            colours[i] = fade(Color.BLACK, 0.94f * dark * dark * (3 - 2 * dark));
        }
        Bitmap bitmap = Bitmap.createBitmap(8, 64, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 8, 64, new LinearGradient(0, 0, 0, 64, colours, null, Shader.TileMode.CLAMP), null);
        return bitmap;
    }

    /** The shadow of the tiles on the floor. */
    private static Bitmap drawShadow() {
        Bitmap bitmap = Bitmap.createBitmap(128, 32, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        cover(canvas, 128, 32, new LinearGradient(0, 0, 0, 32, new int[]{0, 0xFF000000, 0},
                new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP), null);
        cover(canvas, 128, 32, new LinearGradient(0, 0, 128, 0, new int[]{0, 0xFF000000, 0xFF000000, 0},
                new float[]{0, 0.15f, 0.85f, 1}, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN);
        return bitmap;
    }
}
