package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A long black wall of flat tiles in one strong colour, three rows high. It has three parts: the first apps, the home
 * part with the big tile of the app that was opened last, and the store. Three pages open over it: all apps, the
 * settings and the achievements.
 */
final class FlatMenu extends ScoreMenu {

    // Looks: change these freely. Two versions: the usual tile, a light one, and the page behind the settings
    private static final int[][] COLOURS = {{0xFF0B5E0B, 0xFF16A016, 0xFF061206}, {0xFF0A3697, 0xFF1970FE, 0xFF070D20}};
    private static final int GREY = 0xFF4A4A4A, DARK = 0xFF262626, QUIET = 0xFF8E8E8E, DIM = 0xFF5F5F5F;
    // Tiles: how big, the room between them, where the first row is, and how far from the left the first one is
    private static final float TILE = 217, GAP = 7, STEP = TILE + GAP, TOP = 302, LEFT = 45, WIDE = 383, GROUP = 64;
    // The biggest tile, and how high the plate with the words is on a wide one
    private static final float BIG = 4 * STEP - GAP, ALL_HIGH = 3 * STEP - GAP, PLATE = 82;
    private static final float TITLE_Y = 216, HEAD_Y = 272, TITLE = 52, LABEL = 25;
    private static final int ROWS = 3, MOST_PINS = 12, MOST_SMALL = 4;

    /** The lines: what can be chosen beside each other. The home part has two of them, because an app can also be in the news. */
    private static final int PINS = 0, HOME = 1, NEWS = 2, STORE = 3, APPS = 4, PAGES = 5, GOALS = 6;
    /** The page of every line: the wall, or one that opens over it. And the part of the wall. */
    private static final int[] PAGE = {0, 0, 0, 0, 1, 2, 3}, PART = {0, 1, 1, 2};
    private static final int[] PARTS = {R.string.pins, R.string.column_home, R.string.store};
    private static final int[] TITLES = {0, R.string.my_apps, R.string.column_settings, R.string.achievements};
    private static final String LIBRARY = "own:library", GEAR = "own:settings", KIND = "own:kind";
    private static final int[] KINDS = {Apps.VIDEO, Apps.GAMES, Apps.MUSIC, Apps.PHOTOS, Apps.APPS};
    private static final int[] KIND_ICONS = {R.drawable.icon_video, R.drawable.icon_games, R.drawable.icon_music, R.drawable.icon_photos, R.drawable.icon_apps};

    /** Words above some tiles. */
    private static final class Heading {
        final int page;
        final float x;
        final String words;

        Heading(int page, float x, String words) {
            this.page = page;
            this.x = x;
            this.words = words;
        }
    }

    private final int usual, light, behind;
    private final Typeface thin;
    private final Map<String, Integer> icons = loadPageIcons();

    private List<Apps.Column> columns = new ArrayList<>();
    private List<Apps.Item> recent = new ArrayList<>();
    /** The edges of every tile, in the order of the lines. */
    private final List<List<RectF>> boxes = new ArrayList<>();
    private final List<Heading> headings = new ArrayList<>();
    /** Colours behind a picture in a square tile, in a wide one, and in the big one at home. */
    private final Map<Apps.Item, Bitmap> square = new HashMap<>(), wide = new HashMap<>();
    private Bitmap biggest;
    private final Map<Apps.Item, String> counts = new HashMap<>();

    /** Which name above the wall is white now, counted in parts, and how far a page has come over it. */
    private float bright = 1, over;
    private int innerPage = 1, from = HOME, part = -1;
    /** How far every page is moved to the left, where it goes, and where the parts of the wall start. */
    private final float[] scroll = new float[TITLES.length], goal = new float[TITLES.length], starts = new float[PARTS.length];
    /** From 0 to 1 since something else was chosen. */
    private float fresh = 1;
    private Apps.Item told;
    private String[] toldLines = {};

    FlatMenu(Context context, Consumer<Apps.Item> open, Runnable moved, int colour) {
        super(context, open, moved);
        usual = COLOURS[colour][0];
        light = COLOURS[colour][1];
        behind = COLOURS[colour][2];
        line = HOME; // An app that is in two parts is chosen here at the beginning, see setLines
        thin = Typeface.createFromAsset(context.getAssets(), "selawik-light.ttf");
        for (int icon : KIND_ICONS) loadIcon(icon);
        for (int icon : new int[]{R.drawable.line_bell, R.drawable.line_library, R.drawable.line_settings, R.drawable.line_star}) loadIcon(icon);
    }

    private String say(int words) {
        return getContext().getString(words);
    }

    // ---- What is where ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        this.columns = columns;
        told = null; // the facts can be new
        List<Apps.Item> all = new ArrayList<>(), pages = new ArrayList<>();
        recent = new ArrayList<>();
        Apps.Item store = null;
        for (Apps.Column column : columns) {
            for (Apps.Item item : column.items) {
                all.add(item);
                if (item.about != null) pages.add(item.id.equals(Settings.ACTION_SETTINGS) ? 0 : pages.size(), item);
                else recent.add(item);
                if (item.id.equals(Apps.STORE)) store = item;
            }
        }
        recent.sort((a, b) -> facts.compare(a.id, a.name, b.id, b.name));
        prepare(all);
        // Slow for many apps, so another order keeps them
        square.keySet().retainAll(recent);
        wide.keySet().retainAll(recent);
        for (Apps.Item item : recent) {
            if (square.containsKey(item)) continue;
            square.put(item, softColours(item.picture.bitmap, 1));
            wide.put(item, softColours(item.picture.bitmap, WIDE / (TILE + PLATE)));
        }

        List<List<Apps.Item>> loaded = new ArrayList<>();
        boxes.clear();
        headings.clear();
        counts.clear();
        for (int i = 0; i < PAGE.length; i++) {
            loaded.add(new ArrayList<>());
            boxes.add(new ArrayList<>());
        }
        if (columns.isEmpty()) {
            setMenu(new ArrayList<>(), 0, -1, stayOn);
            return;
        }
        List<Apps.Item> pins = recent.subList(0, Math.min(MOST_PINS, recent.size()));
        float home = pins.isEmpty() ? LEFT : addGrid(loaded, PINS, pins, LEFT, TILE) + GROUP, shop = loadHome(loaded, pages, store, home);
        starts[1] = home - LEFT;
        starts[2] = shop - LEFT;
        if (store != null) {
            loaded.get(STORE).add(store);
            boxes.get(STORE).add(new RectF(shop, TOP, shop + BIG, TOP + ALL_HIGH));
        }
        // The kinds of apps, as in a shop. They open the page with all apps
        List<Apps.Item> kinds = new ArrayList<>();
        float x = LEFT;
        for (int i = 0; i < KINDS.length; i++) {
            List<Apps.Item> apps = new ArrayList<>();
            for (Apps.Item app : recent) if (kind(app) == KINDS[i]) apps.add(app);
            if (apps.isEmpty()) continue;
            String name = say(Apps.NAMES[KINDS[i]]);
            Apps.Item kind = ShelfMenu.own(KIND + i, name);
            kinds.add(kind);
            counts.put(kind, String.valueOf(apps.size()));
            headings.add(new Heading(PAGE[APPS], x, name));
            x = addGrid(loaded, APPS, apps, x, TILE) + GROUP;
        }
        float right = store == null ? shop : shop + BIG + GROUP;
        if (!kinds.isEmpty()) headings.add(new Heading(PAGE[STORE], right, say(R.string.browse_apps)));
        addGrid(loaded, STORE, kinds, right, WIDE);
        addGrid(loaded, PAGES, pages, LEFT, TILE);
        List<Apps.Item> list = new ArrayList<>();
        for (Goal one : goals) list.add(one.item);
        addGrid(loaded, GOALS, list, LEFT, WIDE);

        setMenu(loaded, HOME, -1, stayOn);
        // At the beginning the big tile is chosen
        if (stayOn == null && line == HOME) place[HOME] = Math.min(1, loaded.get(HOME).size() - 1);
        if (PAGE[line] > 0) innerPage = PAGE[line];
        aim();
        System.arraycopy(goal, 0, scroll, 0, goal.length);
    }

    /** @param x where this part starts. @return where the next one starts */
    private float loadHome(List<List<Apps.Item>> loaded, List<Apps.Item> pages, Apps.Item store, float x) {
        List<Apps.Item> home = loaded.get(HOME);
        List<RectF> at = boxes.get(HOME);
        home.add(card);
        at.add(new RectF(x, TOP, x + TILE, TOP + ALL_HIGH));
        List<Apps.Item> last = recent(columns, facts);
        x += STEP;
        if (last.isEmpty() && store != null) last.add(store);
        if (!last.isEmpty()) {
            int small = Math.min(last.size() - 1, MOST_SMALL);
            if (small == 1) small = 0; // It would be too wide for its picture, and is among the pins too
            float below = TOP + 2 * STEP, left = x, high = small == 0 ? ALL_HIGH : below - GAP - TOP;
            home.add(last.get(0));
            at.add(new RectF(x, TOP, x + BIG, TOP + high));
            biggest = softColours(last.get(0).picture.bitmap, BIG / high);
            for (int i = 0; i < small; i++) {
                home.add(last.get(i + 1));
                // Wider ones when there are only a few, so that nothing stays empty
                int steps = MOST_SMALL / small + (i < MOST_SMALL % small ? 1 : 0);
                at.add(new RectF(left, below, left + steps * STEP - GAP, below + TILE));
                left += steps * STEP;
            }
            x += MOST_SMALL * STEP;
        }
        List<Apps.Item> three = new ArrayList<>();
        if (!pages.isEmpty()) three.add(ShelfMenu.own(GEAR, say(R.string.column_settings)));
        three.add(ShelfMenu.own(LIBRARY, say(R.string.my_apps)));
        if (store != null && last.get(0) != store) three.add(store);
        x = addGrid(loaded, HOME, three, x, TILE) + GROUP;

        List<Apps.Item> fresh = new ArrayList<>(news.subList(0, Math.min(ROWS, news.size())));
        if (!fresh.isEmpty()) {
            headings.add(new Heading(PAGE[HOME], x, say(R.string.whats_new)));
            x = addGrid(loaded, NEWS, fresh, x, WIDE) + GROUP;
        }
        // What the TV knows about itself
        List<Apps.Item> own = new ArrayList<>();
        for (Apps.Item item : pages) {
            if (item.id.equals(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) || item.id.equals(Settings.ACTION_WIFI_SETTINGS)
                    || item.id.equals(Settings.ACTION_BLUETOOTH_SETTINGS)) own.add(item);
        }
        if (own.isEmpty()) return x;
        headings.add(new Heading(PAGE[HOME], x, say(R.string.this_tv)));
        return addGrid(loaded, NEWS, own, x, WIDE) + GROUP;
    }

    /** Fills one column after the other, from above to below. @return where the last one ends */
    private float addGrid(List<List<Apps.Item>> loaded, int list, List<Apps.Item> items, float x, float tile) {
        for (int i = 0; i < items.size(); i++) {
            float left = x + i / ROWS * (tile + GAP), top = TOP + i % ROWS * STEP;
            loaded.get(list).add(items.get(i));
            boxes.get(list).add(new RectF(left, top, left + tile, top + TILE));
        }
        return x + (items.size() + ROWS - 1) / ROWS * (tile + GAP) - GAP;
    }

    private int kind(Apps.Item app) {
        for (Apps.Column column : columns) {
            if (!column.items.contains(app)) continue;
            for (int kind : KINDS) if (kind == column.kind) return kind;
        }
        return Apps.APPS;
    }

    // ---- Remote control ----

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        // To the nearest tile in that direction
        RectF from = boxes.get(line).get(place[line]);
        float least = Float.MAX_VALUE;
        int newLine = -1, newPlace = 0;
        for (int i = 0; i < PAGE.length; i++) {
            if (PAGE[i] != PAGE[line]) continue;
            for (int j = 0; j < boxes.get(i).size(); j++) {
                RectF to = boxes.get(i).get(j);
                float gap = x > 0 ? to.left - from.right : x < 0 ? from.left - to.right : y > 0 ? to.top - from.bottom : from.top - to.bottom;
                float aside = x != 0 ? Math.abs(to.centerY() - from.centerY()) : Math.abs(to.centerX() - from.centerX());
                if (gap < 0 || y != 0 && (to.left >= from.right || to.right <= from.left)) continue;
                if (gap * 10 + aside >= least) continue;
                least = gap * 10 + aside;
                newLine = i;
                newPlace = j;
            }
        }
        if (newLine >= 0) choose(newLine, newPlace);
    }

    private void choose(int newLine, int newPlace) {
        line = newLine;
        place[line] = newPlace;
        fresh = 0;
        if (PAGE[line] > 0) innerPage = PAGE[line];
        aim();
        changed();
    }

    /** Opens one of the pages that lie over the wall. */
    private void enter(int to, int newPlace) {
        if (lines.get(to).isEmpty()) return;
        from = line;
        goal[PAGE[to]] = scroll[PAGE[to]] = 0;
        choose(to, newPlace);
        scroll[PAGE[to]] = goal[PAGE[to]];
    }

    @Override
    void press() {
        if (lines.isEmpty()) return;
        String id = chosen().id;
        if (!id.startsWith("own:")) launch(chosen());
        else if (id.equals(ACHIEVEMENTS)) enter(GOALS, 0);
        else if (id.equals(GEAR)) enter(PAGES, 0);
        else if (id.equals(LIBRARY)) enter(APPS, 0);
        else if (id.startsWith(KIND)) enter(APPS, firstOf(Integer.parseInt(id.substring(KIND.length()))));
    }

    private int firstOf(int kind) {
        List<Apps.Item> apps = lines.get(APPS);
        for (int i = 0; i < apps.size(); i++) if (kind(apps.get(i)) == KINDS[kind]) return i;
        return 0;
    }

    @Override
    boolean back() {
        if (lines.isEmpty() || line == HOME || line == NEWS) return false;
        int to = PAGE[line] > 0 && !lines.get(from).isEmpty() ? from : HOME;
        choose(to, Math.min(place[to], lines.get(to).size() - 1));
        return true;
    }

    @Override
    boolean canArrange() {
        return !lines.isEmpty() && isApp(chosen());
    }

    @Override
    List<Apps.Item> sortedApps() {
        return recent;
    }

    @Override
    void arranged(String stayOn) {
        setColumns(columns, stayOn);
    }

    @Override
    String lineName() {
        return say(line == NEWS ? R.string.whats_new : PAGE[line] > 0 ? TITLES[PAGE[line]] : PARTS[PART[line]]);
    }

    // ---- Movement ----

    /** The chosen tile and a part of the next one are on the screen, and there is never anything empty at the right end. */
    private void aim() {
        int page = PAGE[line];
        float end = 0, first = page > 0 ? 0 : starts[PART[line]];
        for (int i = 0; i < PAGE.length; i++) if (PAGE[i] == page) for (RectF box : boxes.get(i)) end = Math.max(end, box.right);
        // Another part of the wall is seen from its beginning
        if (page == 0 && part != PART[line]) {
            part = PART[line];
            goal[0] = first;
        }
        RectF box = boxes.get(line).get(place[line]);
        float to = Math.max(first, Math.min(box.left - 130, Math.max(goal[page], box.right + 130 - width())));
        goal[page] = Math.max(0, Math.min(to, end + LEFT - width()));
    }

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        if (lines.isEmpty()) return moving;
        float overGoal = PAGE[line] > 0 ? 1 : 0, brightGoal = PART[PAGE[line] > 0 ? from : line];
        bright = Motion.approach(bright, brightGoal, seconds);
        over = Motion.approach(over, overGoal, seconds);
        fresh = Math.min(1, fresh + seconds * 7);
        moving |= bright != brightGoal || over != overGoal || fresh < 1;
        for (int i = 0; i < goal.length; i++) {
            scroll[i] = Motion.approach(scroll[i], goal[i], seconds);
            moving |= scroll[i] != goal[i];
        }
        return moving;
    }

    // ---- Drawing ----

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        fill(Color.BLACK);
        // An inner page covers it
        if (over < 1 || lines.isEmpty()) canvas.drawRect(0, 0, width, 1080, paint);
        if (lines.isEmpty()) return;
        if (over < 1) {
            drawTop(canvas, width);
            float x = 39;
            for (int i = 0; i < PARTS.length; i++) {
                float seen = Math.max(0, 1 - Math.abs(i - bright));
                x += write(canvas, say(PARTS[i]), x, TITLE_Y, TITLE, thin, blend(DIM, Color.WHITE, seen), Paint.Align.LEFT) + 50;
            }
            drawPage(canvas, 0, 0, width);
        }
        if (over > 0) {
            int layer = over < 1 ? canvas.saveLayerAlpha(0, 0, width, 1080, (int) (255 * over)) : canvas.save();
            fill(behind);
            canvas.drawRect(0, 0, width, 1080, paint);
            drawTop(canvas, width);
            write(canvas, say(TITLES[innerPage]), 39, TITLE_Y, TITLE, thin, Color.WHITE, Paint.Align.LEFT);
            drawPage(canvas, innerPage, 90 * (1 - over), width);
            if (PAGE[line] == innerPage) drawAbout(canvas, width);
            canvas.restoreToCount(layer);
        }
        if (options.seen > 0) drawSheet(canvas, width, 0, DARK, Color.WHITE, QUIET, light);
    }

    /** How many apps are new, the user, and the clock. */
    private void drawTop(Canvas canvas, float width) {
        fill(usual);
        canvas.drawRect(LEFT, 61, LEFT + 66, 127, paint);
        drawIcon(canvas, R.drawable.line_bell, LEFT + 23, 94, 30, Color.WHITE);
        write(canvas, String.valueOf(news.size()), LEFT + 50, 103, 26, normal, Color.WHITE, Paint.Align.CENTER);
        fill(GREY);
        canvas.drawRect(LEFT + 73, 61, LEFT + 139, 127, paint);
        if (!drawFace(canvas, LEFT + 106, 94, 66, false, 1)) drawIcon(canvas, R.drawable.line_user, LEFT + 106, 94, 48, Color.WHITE);
        write(canvas, clock(), width - 58, 110, 46, thin, Color.WHITE, Paint.Align.RIGHT);
    }

    private void drawPage(Canvas canvas, int page, float x, float width) {
        canvas.save();
        canvas.translate(x - scroll[page], 0);
        float left = scroll[page] - x, right = left + width;
        for (Heading heading : headings) {
            if (heading.page != page || heading.x > right) continue;
            text.setLetterSpacing(0.04f);
            write(canvas, heading.words.toUpperCase(), heading.x, HEAD_Y, 21, normal, QUIET, Paint.Align.LEFT);
            text.setLetterSpacing(0);
        }
        for (int i = 0; i < PAGE.length; i++) {
            if (PAGE[i] != page) continue;
            for (int j = 0; j < boxes.get(i).size(); j++) {
                RectF box = boxes.get(i).get(j);
                if (box.right > left && box.left < right) drawTile(canvas, i, j, box);
            }
        }
        if (PAGE[line] == page) {
            // The frame comes from outside
            RectF box = boxes.get(line).get(place[line]);
            float out = 14 * (1 - ease(fresh));
            stroke(fade(Color.WHITE, 0.3f + 0.7f * fresh), 5);
            canvas.drawRect(box.left - out, box.top - out, box.right + out, box.bottom + out, paint);
        }
        canvas.restore();
    }

    private void drawTile(Canvas canvas, int list, int index, RectF box) {
        Apps.Item item = lines.get(list).get(index);
        if (item == card) {
            drawCard(canvas, box);
        } else if (list == GOALS) {
            drawGoal(canvas, goals.get(index), box);
        } else if (item.about == null && !(list == STORE && index == 0)) {
            drawApp(canvas, list, item, box);
        } else {
            boolean big = box.height() > TILE, broad = box.width() > TILE;
            fill(big || item.id.equals(LIBRARY) ? light : list == PAGES ? GREY : usual);
            canvas.drawRect(box, paint);
            float size = big ? 250 : broad ? 76 : 92;
            float x = broad && !big ? box.left + 72 : box.centerX(), y = box.centerY() - (big ? 40 : 20);
            drawIcon(canvas, iconOf(item), x, y, size, Color.WHITE);
            if (counts.containsKey(item)) write(canvas, counts.get(item), box.right - 22, y + 24, 66, thin, Color.WHITE, Paint.Align.RIGHT);
            if (broad && !big && item.id.charAt(0) != 'o') {
                write(canvas, item.name, box.left + 15, box.bottom - 48, LABEL, normal, Color.WHITE, box.width() - 30);
                write(canvas, factOf(item), box.left + 15, box.bottom - 17, 22, normal, 0xFFC4D4F4, box.width() - 30);
            } else {
                drawLabel(canvas, item.name, box, big ? 48 : LABEL);
            }
        }
    }

    private int iconOf(Apps.Item item) {
        if (item.id.equals(LIBRARY)) return R.drawable.line_library;
        if (item.id.startsWith(KIND)) return KIND_ICONS[Integer.parseInt(item.id.substring(KIND.length()))];
        return icons.containsKey(item.id) ? icons.get(item.id) : R.drawable.line_settings;
    }

    /** The name at the bottom left, in two lines when it is long. */
    private void drawLabel(Canvas canvas, String name, RectF box, float size) {
        text.setTypeface(size > LABEL ? thin : normal);
        text.setTextSize(size);
        String[] rows = wrap(name, box.width() - 30, 2);
        for (int i = 0; i < rows.length; i++) {
            write(canvas, rows[i], box.left + (size > LABEL ? 26 : 15), box.bottom - (size > LABEL ? 30 : 17) - (rows.length - 1 - i) * size * 1.15f, size,
                    size > LABEL ? thin : normal, Color.WHITE, Paint.Align.LEFT);
        }
    }

    private void drawApp(Canvas canvas, int list, Apps.Item item, RectF box) {
        boolean broad = box.width() > TILE, big = box.height() > TILE;
        float plate = big ? 104 : broad ? PLATE : 50;
        canvas.save();
        canvas.clipRect(box);
        // As if the tile began higher, so that the middle of the picture is above the plate
        float top = broad && !big ? box.top - plate : box.top;
        drawPicture(canvas, item.picture.bitmap, big ? biggest : (broad ? wide : square).get(item), box.left, top, box.right, box.bottom,
                big ? 0.5f : broad ? 0.36f : 0.62f, big ? 0.39f : broad ? 0.5f : 0.4f);
        // It lets the picture through
        fill(0xB4000000);
        canvas.drawRect(box.left, box.bottom - plate, box.right, box.bottom, paint);
        canvas.restore();
        if (big) {
            write(canvas, item.name, box.left + 26, box.bottom - 36, 48, thin, Color.WHITE, box.width() - 430);
            write(canvas, factOf(item), box.right - 26, box.bottom - 38, 26, normal, 0xFFD8D8D8, Paint.Align.RIGHT);
        } else if (broad) {
            String line = list == NEWS ? newsLines.get(news.indexOf(item)) : factOf(item);
            write(canvas, item.name, box.left + 15, box.bottom - 48, LABEL, normal, Color.WHITE, box.width() - 30);
            write(canvas, line, box.left + 15, box.bottom - 17, 22, normal, 0xFFC8C8C8, box.width() - 30);
        } else {
            write(canvas, item.name, box.left + 15, box.bottom - 17, LABEL, normal, Color.WHITE, box.width() - 30);
        }
    }

    /** The user: a blank picture, points and level, and how many achievements there are. */
    private void drawCard(Canvas canvas, RectF box) {
        fill(usual);
        canvas.drawRect(box, paint);
        fill(GREY);
        canvas.drawRect(box.left, box.top, box.right, box.top + TILE, paint);
        if (!drawFace(canvas, box.centerX(), box.top + TILE / 2, TILE, false, 1)) drawIcon(canvas, R.drawable.line_user, box.centerX(), box.top + TILE / 2, 150, 0xFFD8D8D8);
        float x = box.left + 15, right = box.right - 15, y = box.top + TILE;
        write(canvas, player(), x, y + 44, 30, normal, Color.WHITE, TILE - 30);
        drawIcon(canvas, R.drawable.line_star, x + 13, y + 84, 26, Color.WHITE);
        write(canvas, score, x + 36, y + 93, 27, normal, Color.WHITE, Paint.Align.LEFT);
        write(canvas, level, x, y + 160, 24, normal, Color.WHITE, Paint.Align.LEFT);
        drawBar(canvas, x, right, y + 176, toNextLevel);
        write(canvas, say(R.string.achievements), x, box.bottom - 118, 22, normal, 0xFFC4D4F4, TILE - 30);
        drawIcon(canvas, R.drawable.line_trophy, x + 17, box.bottom - 70, 34, Color.WHITE);
        write(canvas, earned, x + 46, box.bottom - 61, 27, normal, Color.WHITE, Paint.Align.LEFT);
    }

    private void drawBar(Canvas canvas, float left, float right, float y, float part) {
        fill(0x50FFFFFF);
        canvas.drawRect(left, y, right, y + 7, paint);
        fill(Color.WHITE);
        canvas.drawRect(left, y, mix(left, right, part), y + 7, paint);
    }

    private void drawGoal(Canvas canvas, Goal goal, RectF box) {
        fill(goal.earned ? usual : DARK);
        canvas.drawRect(box, paint);
        drawIcon(canvas, R.drawable.line_trophy, box.left + 54, box.top + 60, 62, goal.earned ? Color.WHITE : DIM);
        write(canvas, goal.points, box.right - 18, box.top + 58, 44, thin, goal.earned ? Color.WHITE : QUIET, Paint.Align.RIGHT);
        write(canvas, goal.item.name, box.left + 15, box.bottom - 72, LABEL, normal, Color.WHITE, WIDE - 30);
        write(canvas, goal.state, box.left + 15, box.bottom - 42, 22, normal, 0xFFC8C8C8, WIDE - 30);
        drawBar(canvas, box.left + 15, box.right - 15, box.bottom - 24, goal.progress);
    }

    /** One or two lines below the tiles about the chosen one. */
    private void drawAbout(Canvas canvas, float width) {
        Apps.Item item = chosen();
        text.setTypeface(normal);
        text.setTextSize(27);
        if (told != item) {
            told = item;
            String fact = factOf(item);
            toldLines = wrap(item.about == null || item.about.equals(fact) || fact.isEmpty() ? fact : item.about + " " + fact, width - 2 * LEFT, 1);
        }
        for (String words : toldLines) write(canvas, words, LEFT, 1024, 27, normal, 0xFFD0D0D0, Paint.Align.LEFT);
    }

    // ---- Coming and going ----

    @Override
    float startTime() {
        return 0.9f;
    }

    /** A light in the colour of the tiles, which goes over the wall. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        fill(fade(Color.BLACK, ease(left * 1.5f)));
        canvas.drawRect(0, 0, width, 1080, paint);
        float size = 300 + 2600 * ease(1 - left);
        drawLight(canvas, width / 2, 540, size, size, fade(light, 0.8f * ease(Math.min(1, 5 * (1 - left))) * ease(left * 1.3f)));
    }

    @Override
    void drawGone(Canvas canvas, float width, float gone) {
        drawLaunch(canvas, width, gone);
    }
}
