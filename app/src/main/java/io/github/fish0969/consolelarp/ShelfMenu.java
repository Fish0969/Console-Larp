package io.github.fish0969.consolelarp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A quiet first page with round buttons at the top, a row of apps and four cards at the bottom. Below it are shelves
 * with everything else, and a page with all apps, achievements and settings can lie over it. There is a black and a white look.
 */
final class ShelfMenu extends ScoreMenu {

    // Looks: change these freely. The first colour is for the black look, the second one for the white one
    private static final int[] WORDS = {Color.WHITE, 0xFF191B1E}, QUIET = {0xFFB6BABF, 0xFF565B61}, PLATE = {0xF530333A, 0xFAFFFFFF},
            EDGE = {0x1CFFFFFF, 0x22000000}, STRIP = {0xF0393A3C, 0xF5F1F2F3}, ROUND = {0x70000000, 0xFFE0E6E2},
            PAGE = {0xE0040804, 0xE6E4E8E6}, SIDE = {0xF0141815, 0xF5F7F8F8}, EMPTY = {0x38FFFFFF, 0x26000000},
            BAND_LEFT = {0xFF1D475D, 0xFFBFD8E6}, BAND_RIGHT = {0xFF277345, 0xFFBEE3C6},
            CARD = {0xFF0B1B26, 0xFFFFFFFF}, CARD_LIGHT = {0xFF0E4A4C, 0xFFBDF2C6};
    private static final int GREEN = 0xFF107C10, RING = 0xFF23A84E, GLOW = 0xFF12C24A;
    // The first page
    private static final float LEFT = 103, TOP_Y = 108, TOP_GAP = 88, TOP_SIZE = 31, TOP_ICON = 34, USER = 27;
    private static final float ROW_BIG = 250, ROW_SMALL = 153, ROW_GAP = 30, ROW_BOTTOM = 789;
    private static final float CARD_Y = 820, CARD_HIGH = 224, CARD_GAP = 38, CARD_STRIP = 66;
    // The shelves below it: the first one, how far they are apart, and where the chosen one comes to
    private static final float SHELF_Y = 1165, SHELF_GAP = 147, SHELF_SEEN = 267, TILE = 272, GAP = 16, BAR_HIGH = 80;
    private static final float HUB_HIGH = 264, HUB_WIDE = 466, BAND_LEFT_X = 576, BAND_EDGE = 95;
    private static final float STRIP_HIGH = 54, CORNER = 6, NAME = 27, TITLE = 31;
    // The page over everything: the list on the left, and what is in it on the right
    private static final float NAV_WIDE = 440, NAV_Y = 208, NAV_STEP = 74, GRID_X = 512, GRID_Y = 208;
    /** For apps, achievements and settings: how high something is, and how wide it is at least. */
    private static final float[] GRID_HIGH = {232, 150, 150}, GRID_WIDE = {232, 560, 400};
    private static final int MOST_ROW = 8;

    /** The lines. NAV and GRID are on the page that lies over the others. */
    private static final int TOP = 0, ROW = 1, CARDS = 2, FUN = 3, BARS = 4, REST = 5, HUB = 6, BAND = 7, PAGES = 8, NAV = 9, GRID = 10;
    private static final int APPS = 0, GOALS = 1, SETTINGS = 2;
    /** Our own things. NEXT is an achievement on a card, and HERE the app that a shelf is about. */
    private static final String LIBRARY = "own:library", GEAR = "own:settings", KIND = "own:kind-", NEXT = "own:next", HERE = "own:here";

    private final int look;
    private final Typeface bold;
    private final Map<String, Integer> icons;
    private final Bitmap sky = Bitmap.createBitmap(64, 1, Bitmap.Config.ARGB_8888), shade = drawShade();

    private List<Apps.Column> columns = new ArrayList<>();
    private final List<Apps.Item> recent = new ArrayList<>(), pages = new ArrayList<>();
    private final Map<Apps.Item, Bitmap> tiles = new HashMap<>();
    private final Map<Apps.Item, String[]> names = new HashMap<>();
    /** How many apps every section has. */
    private final Map<String, Integer> sizes = new HashMap<>();
    private Apps.Item store;
    private Bitmap browse, fresh;

    /** Where every shelf is, and where the last one ends. */
    private final float[] tops = new float[GRID + 1];
    private float end;
    /** The line where the page was opened, whether it is there, and how much of it is seen. */
    private int from = ROW;
    private boolean open;
    private float over;
    private float scroll, gridScroll;
    /** From 0 to 1 after something else was chosen: the green line comes quickly. */
    private float ring = 1;
    private final RectF at = new RectF(), lit = new RectF();

    ShelfMenu(Context context, Consumer<Apps.Item> open, Runnable moved, int look) {
        super(context, open, moved);
        this.look = look;
        bold = Typeface.createFromAsset(context.getAssets(), "selawik-semibold.ttf");
        icons = loadPageIcons();
        for (int icon : new int[]{R.drawable.line_library, R.drawable.line_settings, R.drawable.line_network, R.drawable.line_wired,
                R.drawable.line_offline, R.drawable.line_clock, R.drawable.line_drive, R.drawable.line_download, R.drawable.line_news}) loadIcon(icon);
        cover(new Canvas(sky), 64, 1, new LinearGradient(0, 0, 64, 0, BAND_LEFT[look], BAND_RIGHT[look], Shader.TileMode.CLAMP), null);
    }

    private String say(int words, Object... parts) {
        return getContext().getString(words, parts);
    }

    // ---- What is where ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        this.columns = columns;
        boolean first = lines.isEmpty();
        int[] before = place;
        String section = first ? LIBRARY : lines.get(NAV).get(before[NAV]).id;
        sort();
        List<List<Apps.Item>> loaded = new ArrayList<>();
        for (int i = 0; i <= GRID; i++) loaded.add(itemsOf(i));
        int start = 0;
        for (int i = 0; i < loaded.get(NAV).size(); i++) if (loaded.get(NAV).get(i).id.equals(section)) start = i;
        loaded.set(GRID, gridOf(loaded.get(NAV).get(start).id));
        placeShelves(loaded);
        setMenu(loaded, ROW, -1, stayOn);
        // The other lines stay where they were too, as far as they still go
        for (int i = 0; i <= GRID && !first; i++) {
            if (i != line) placePosition[i] = place[i] = Math.max(0, Math.min(before[i], lines.get(i).size() - 1));
        }
        placePosition[NAV] = place[NAV] = line == NAV ? place[NAV] : start;
        open = line >= NAV;
        if (!open) from = line;
    }

    private void sort() {
        List<Apps.Item> all = new ArrayList<>();
        recent.clear();
        pages.clear();
        sizes.clear();
        names.clear();
        browse = fresh = null;
        store = null;
        for (Apps.Column column : columns) {
            for (Apps.Item item : column.items) {
                all.add(item);
                if (item.about != null) pages.add(item.id.equals(Settings.ACTION_SETTINGS) ? 0 : pages.size(), item);
                else recent.add(item);
                if (item.id.equals(Apps.STORE)) store = item;
            }
        }
        tiles.keySet().retainAll(recent);
        recent.sort((a, b) -> facts.compare(a.id, a.name, b.id, b.name));
        prepare(all);
    }

    static Apps.Item own(String id, String name) {
        return new Apps.Item(id, name, "", new Intent(), null);
    }

    private Apps.Item page(String id) {
        for (Apps.Item item : pages) if (item.id.equals(id)) return item;
        return null;
    }

    private int kind(Apps.Item app) {
        for (Apps.Column column : columns) if (column.items.contains(app)) return column.kind;
        return Apps.APPS;
    }

    private static boolean isFun(int kind) {
        return kind == Apps.VIDEO || kind == Apps.MUSIC || kind == Apps.PHOTOS;
    }

    private List<Apps.Item> itemsOf(int line) {
        List<Apps.Item> list = new ArrayList<>();
        Apps.Item library = own(LIBRARY, say(R.string.library)), gear = own(GEAR, say(R.string.column_settings));
        switch (line) {
            case TOP:
                list.add(library);
                if (store != null) list.add(store);
                list.add(card);
                if (page(Settings.ACTION_WIFI_SETTINGS) != null) list.add(page(Settings.ACTION_WIFI_SETTINGS));
                if (!pages.isEmpty()) list.add(gear);
                break;
            case ROW:
                list.addAll(recent.subList(0, Math.min(MOST_ROW, recent.size())));
                list.add(library);
                break;
            case CARDS:
                list.add(own(LIBRARY, say(R.string.browse_apps)));
                list.add(card);
                if (!news.isEmpty()) list.add(news.get(0));
                else if (page(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) != null) list.add(page(Settings.ACTION_INTERNAL_STORAGE_SETTINGS));
                if (store != null) list.add(store);
                else if (!pages.isEmpty()) list.add(gear);
                break;
            case FUN:
                for (Apps.Item app : recent) if (isFun(kind(app))) list.add(app);
                break;
            case BARS:
                list.add(own(LIBRARY, say(R.string.browse_apps)));
                if (page(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS) != null) list.add(page(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS));
                if (store != null) list.add(own(Apps.STORE, say(R.string.more_in_store)));
                break;
            case REST:
                for (Apps.Item app : recent) if (!isFun(kind(app)) && app != store) list.add(app);
                break;
            case HUB:
                if (recent.isEmpty()) break;
                Apps.Item app = recent.get(0);
                list.add(app);
                if (next(facts.app(app.id).trophies) != null) list.add(own(NEXT, say(R.string.achievements)));
                list.add(own(HERE, say(R.string.last_opened)));
                if (page(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS) != null) list.add(page(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS));
                break;
            case BAND:
                // The ones that are nearly there
                List<Goal> near = new ArrayList<>(goals);
                near.sort((a, b) -> Float.compare(a.earned ? -1 : a.progress, b.earned ? -1 : b.progress));
                int most = Math.max(1, (int) ((width() - 2 * LEFT - BAND_LEFT_X + GAP) / (TILE + GAP)));
                for (int i = near.size() - 1; i >= 0 && list.size() < most; i--) list.add(near.get(i).item);
                break;
            case PAGES:
                list.addAll(pages);
                break;
            case NAV:
                list.add(library);
                for (Apps.Column column : columns) {
                    for (Apps.Item item : column.items) {
                        if (item.about != null) continue;
                        list.add(own(KIND + column.kind, column.name));
                        break;
                    }
                }
                list.add(card);
                if (!pages.isEmpty()) list.add(gear);
        }
        return list;
    }

    /** What is on the right side of the page. */
    private List<Apps.Item> gridOf(String section) {
        List<Apps.Item> list = new ArrayList<>();
        if (section.equals(GEAR)) return new ArrayList<>(pages);
        if (section.equals(ACHIEVEMENTS)) for (Goal goal : goals) list.add(goal.item);
        else for (Apps.Item app : recent) if (section.equals(LIBRARY) || section.equals(KIND + kind(app))) list.add(app);
        return list;
    }

    private int gridLook() {
        String section = lines.get(NAV).get(place[NAV]).id;
        return section.equals(GEAR) ? SETTINGS : section.equals(ACHIEVEMENTS) ? GOALS : APPS;
    }

    private void placeShelves(List<List<Apps.Item>> loaded) {
        float y = SHELF_Y;
        for (int i = FUN; i <= PAGES; i++) {
            if (loaded.get(i).isEmpty()) continue;
            if (i == BARS && !loaded.get(FUN).isEmpty()) y += GAP - SHELF_GAP;
            if (i == BAND) y += BAND_EDGE - 43;
            tops[i] = y;
            y += high(i) + SHELF_GAP + (i == BAND ? BAND_EDGE - 43 : 0);
        }
        end = y - SHELF_GAP + 90;
    }

    private static float high(int line) {
        return line == BARS ? BAR_HIGH : line == HUB ? HUB_HIGH : TILE;
    }

    static Facts.Trophy next(List<Facts.Trophy> trophies) {
        Facts.Trophy next = null;
        for (Facts.Trophy trophy : trophies) if (trophy.earned == 0 && (next == null || trophy.progress > next.progress)) next = trophy;
        return next;
    }

    // ---- Places on the screen ----

    /** Where something is, before anything is scrolled down. Always the same box, so it has to be read at once. */
    private RectF where(int line, int i) {
        float wide = width() - 2 * LEFT, x = LEFT;
        switch (line) {
            case TOP:
                x = width() / 2 + (i - (lines.get(TOP).size() - 1) / 2f) * TOP_GAP;
                at.set(x - TOP_SIZE, TOP_Y - TOP_SIZE, x + TOP_SIZE, TOP_Y + TOP_SIZE);
                break;
            case ROW:
                float position = placePosition[ROW], step = ROW_SMALL + ROW_GAP, more = ROW_BIG - ROW_SMALL;
                float size = mix(ROW_SMALL, ROW_BIG, close(i, position));
                x += i * step + more * Math.max(0, Math.min(1, i - position)) - Math.max(0, position * step + ROW_BIG - wide);
                // The app that is moved glides, and the one that it changed places with goes to the other side
                if (this.line == ROW && options.carried != 0) {
                    if (i == place[ROW]) x -= options.carried * step;
                    else if (i == place[ROW] - (options.carried < 0 ? -1 : 1)) x += options.carried * (step + more);
                }
                at.set(x, ROW_BOTTOM - size, x + size, ROW_BOTTOM);
                break;
            case CARDS:
                float card = (wide - 3 * CARD_GAP) / 4;
                at.set(x + i * (card + CARD_GAP), CARD_Y, x + i * (card + CARD_GAP) + card, CARD_Y + CARD_HIGH);
                break;
            case BARS:
                float bar = (wide - 2 * GAP) / 3;
                at.set(x + i * (bar + GAP), tops[BARS], x + i * (bar + GAP) + bar, tops[BARS] + BAR_HIGH);
                break;
            case NAV:
                at.set(56, NAV_Y + i * NAV_STEP, NAV_WIDE - 24, NAV_Y + (i + 1) * NAV_STEP - 8);
                break;
            case GRID:
                int across = gridAcross(), look = gridLook();
                float room = width() - GRID_X - 64, tile = look == APPS ? GRID_WIDE[APPS] : (room + GAP) / across - GAP;
                x = GRID_X + i % across * (tile + GAP);
                float y = GRID_Y + i / across * (GRID_HIGH[look] + GAP);
                at.set(x, y, x + tile, y + GRID_HIGH[look]);
                break;
            default:
                // A shelf that is too long goes aside, with the chosen one in the middle
                int last = lines.get(line).size() - 1, whole = (int) placePosition[line];
                float now = mix(along(line, whole) + along(line, whole, true), along(line, Math.min(last, whole + 1)) + along(line, Math.min(last, whole + 1), true),
                        placePosition[line] - whole) / 2;
                float aside = line == BAND ? 0 : Math.max(0, Math.min(now - wide / 2, along(line, last, true) - wide));
                x += line == BAND ? BAND_LEFT_X : 0;
                at.set(x + along(line, i) - aside, tops[line], x + along(line, i, true) - aside, tops[line] + high(line));
        }
        return at;
    }

    /** Where something on a shelf begins, from the left edge of the shelf. */
    private static float along(int line, int i) {
        return line != HUB ? i * (TILE + GAP) : i == 0 ? 0 : HUB_HIGH + GAP + (i - 1) * (HUB_WIDE + GAP);
    }

    private static float along(int line, int i, boolean itsEnd) {
        return along(line, i) + (line != HUB ? TILE : i == 0 ? HUB_HIGH : HUB_WIDE);
    }

    private int gridAcross() {
        return Math.max(1, (int) ((width() - GRID_X - 64 + GAP) / (GRID_WIDE[gridLook()] + GAP)));
    }

    // ---- Remote control ----

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        if (line == GRID) {
            int across = gridAcross(), to = place[GRID] + x + y * across, last = lines.get(GRID).size() - 1;
            if (x < 0 && place[GRID] % across == 0) choose(NAV, place[NAV]);
            else if (x > 0 && place[GRID] % across == across - 1 || to < 0) return;
            // The last row can be shorter than the others
            else if (to <= last || y > 0 && place[GRID] / across < last / across) choose(GRID, Math.min(to, last));
        } else if (line == NAV) {
            if (x > 0) choose(GRID, place[GRID]);
            if (y == 0 || place[NAV] + y < 0 || place[NAV] + y >= lines.get(NAV).size()) return;
            choose(NAV, place[NAV] + y);
            lines.set(GRID, gridOf(chosen().id));
            placePosition[GRID] = place[GRID] = 0;
            gridScroll = 0;
        } else if (x != 0) {
            choose(line, place[line] + x);
        } else {
            int to = line + y;
            while (to > TOP && to < NAV && lines.get(to).isEmpty()) to += y;
            if (to < TOP || to >= NAV) return;
            // The first page remembers what was chosen, a shelf begins with what is right below or above
            choose(to, to <= ROW ? place[to] : below(to, where(line, place[line]).centerX()));
        }
    }

    private int below(int line, float x) {
        int near = 0;
        float least = Float.MAX_VALUE;
        for (int i = 0; i < lines.get(line).size(); i++) {
            float away = Math.abs(where(line, i).centerX() - x);
            if (away < least) near = i;
            least = Math.min(least, away);
        }
        return near;
    }

    private void choose(int newLine, int newPlace) {
        if (lines.get(newLine).isEmpty()) return;
        newPlace = Math.max(0, Math.min(lines.get(newLine).size() - 1, newPlace));
        if (newLine == line && newPlace == place[line]) return;
        line = newLine;
        place[line] = newPlace;
        ring = 0;
        changed();
    }

    @Override
    String lineName() {
        return title(line);
    }

    private String title(int line) {
        switch (line) {
            case FUN: return say(R.string.entertainment);
            case REST: return say(R.string.games_and_apps);
            case HUB: return recent.get(0).name;
            case BAND: return say(R.string.achievements);
            case PAGES: return say(R.string.column_settings);
            case GRID: return lines.get(NAV).get(place[NAV]).name;
            default: return null;
        }
    }

    @Override
    void press() {
        if (lines.isEmpty()) return;
        String id = chosen().id;
        if (line == NAV) go(1, 0);
        else if (id.equals(LIBRARY) || id.equals(GEAR) || id.equals(ACHIEVEMENTS)) openPage(id, null);
        else if (id.equals(NEXT)) openPage(ACHIEVEMENTS, null);
        else if (id.equals(HERE)) launch(recent.get(0));
        else if (id.equals(Apps.STORE)) launch(store);
        else if (!id.startsWith("own:")) launch(chosen());
        else if (!open) openPage(ACHIEVEMENTS, id);
    }

    private void openPage(String section, String stayOn) {
        from = line;
        open = true;
        List<Apps.Item> sections = lines.get(NAV);
        for (int i = 0; i < sections.size(); i++) if (sections.get(i).id.equals(section)) placePosition[NAV] = place[NAV] = i;
        lines.set(GRID, gridOf(section));
        int start = 0;
        for (int i = 0; i < lines.get(GRID).size(); i++) if (lines.get(GRID).get(i).id.equals(stayOn)) start = i;
        placePosition[GRID] = place[GRID] = start;
        gridScroll = 0;
        choose(lines.get(GRID).isEmpty() ? NAV : GRID, lines.get(GRID).isEmpty() ? place[NAV] : start);
        // The same place in another line is something else too
        ring = 0;
    }

    @Override
    boolean back() {
        if (open) {
            open = false;
            choose(from, place[from]);
            return true;
        }
        if (lines.isEmpty() || line < CARDS) return false;
        choose(ROW, place[ROW]);
        return true;
    }

    @Override
    boolean canArrange() {
        return !lines.isEmpty() && (line == ROW || line == FUN || line == REST || line == GRID) && isApp(chosen());
    }

    @Override
    boolean canCarry() {
        return line == ROW;
    }

    @Override
    List<Apps.Item> sortedApps() {
        return recent;
    }

    @Override
    void arranged(String stayOn) {
        setColumns(columns, stayOn);
    }

    // ---- Movement ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        if (lines.isEmpty()) return moving;
        int shelf = open ? from : line;
        float down = shelf <= CARDS ? 0 : tops[shelf == BARS && !lines.get(FUN).isEmpty() ? FUN : shelf] - SHELF_SEEN;
        down = Math.min(down, Math.max(0, end - 1080));
        scroll = Motion.approach(scroll, down, seconds);
        over = Motion.approach(over, open ? 1 : 0, seconds);
        ring = Math.min(1, ring + seconds * 7);

        int look = gridLook(), across = gridAcross(), rows = (lines.get(GRID).size() + across - 1) / across;
        float step = GRID_HIGH[look] + GAP, room = 1080 - GRID_Y;
        float grid = Math.max(0, Math.min(rows * step + 40 - room, place[GRID] / across * step - (room - step) / 2));
        gridScroll = over == 0 ? grid : Motion.approach(gridScroll, grid, seconds);
        return moving || scroll != down || over != (open ? 1 : 0) || ring < 1 || gridScroll != grid;
    }

    // ---- Drawing ----

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        if (lines.isEmpty()) return;
        if (over < 1) {
            canvas.save();
            canvas.translate(0, -scroll);
            if (scroll < 1080) drawFirst(canvas, width);
            for (int i = FUN; i <= PAGES; i++) {
                if (!lines.get(i).isEmpty() && tops[i] - 160 < scroll + 1080 && tops[i] + high(i) + 100 > scroll) drawShelf(canvas, i, width);
            }
            canvas.restore();
        }
        if (over > 0) drawPage(canvas, width);
        if (options.seen > 0) drawSheet(canvas, width, CORNER, SIDE[look] | 0xFF000000, WORDS[look], QUIET[look], RING);
    }

    private void write(Canvas canvas, String words, float x, float y, float size, int colour, float wide) {
        write(canvas, words, x, y, size, normal, colour, wide);
    }

    private void plate(Canvas canvas, RectF box, int colour) {
        fill(colour);
        canvas.drawRoundRect(box, CORNER, CORNER, paint);
        stroke(EDGE[look], 1.5f);
        canvas.drawRoundRect(box, CORNER, CORNER, paint);
    }

    /** The green line around what is chosen, with its light. */
    private void drawRing(Canvas canvas, RectF box, float corner) {
        float seen = ring * (open && line < NAV ? 0 : 1), far = 5 + 6 * (1 - ring);
        for (int i = 3; i >= 0; i--) {
            // The light goes only outwards
            float out = far + i * 3;
            stroke(fade(i == 0 ? RING : GLOW, seen * (i == 0 ? 1 : 0.17f)), 4.5f + i * 6);
            canvas.drawRoundRect(box.left - out, box.top - out, box.right + out, box.bottom + out, corner + out, corner + out, paint);
        }
    }

    private boolean isChosen(int line, int i) {
        return line == this.line && i == place[line];
    }

    private Bitmap tile(Apps.Item app) {
        Bitmap tile = tiles.get(app);
        if (tile == null) tiles.put(app, tile = drawTile(app.picture.bitmap, (int) TILE, (int) TILE));
        return tile;
    }

    /** The user, the round buttons, the clock, the row of apps and the four cards. */
    private void drawFirst(Canvas canvas, float width) {
        float x = LEFT + USER, words = x + USER + 20;
        fill(GREEN);
        canvas.drawCircle(x, TOP_Y, USER, paint);
        if (!drawFace(canvas, x, TOP_Y, 2 * USER, true, 1)) drawIcon(canvas, R.drawable.line_user, x, TOP_Y, 40, Color.WHITE);
        float wide = write(canvas, player(), words, 99, 23, normal, WORDS[look], Paint.Align.LEFT);
        text.setTypeface(bold);
        text.setTextSize(15);
        String badge = level.toUpperCase();
        fill(WORDS[look]);
        canvas.drawRect(words + wide + 10, 83, words + wide + 24 + text.measureText(badge), 102, paint);
        write(canvas, badge, words + wide + 17, 98, 15, bold, look == 0 ? Color.BLACK : Color.WHITE, Paint.Align.LEFT);
        fill(WORDS[look]);
        canvas.drawCircle(words + 10, 126, 10, paint);
        drawIcon(canvas, R.drawable.line_trophy, words + 10, 126, 14, look == 0 ? Color.BLACK : Color.WHITE);
        write(canvas, score, words + 28, 134, 23, normal, WORDS[look], Paint.Align.LEFT);

        float clock = write(canvas, clock(), width - LEFT, 118, 28, normal, WORDS[look], Paint.Align.RIGHT);
        drawIcon(canvas, facts.online ? facts.cable ? R.drawable.line_wired : R.drawable.line_network : R.drawable.line_offline,
                width - LEFT - clock - 40, TOP_Y, 30, WORDS[look]);

        for (int i = 0; i < lines.get(TOP).size(); i++) {
            Apps.Item item = lines.get(TOP).get(i);
            RectF box = where(TOP, i);
            fill(ROUND[look]);
            canvas.drawOval(box, paint);
            drawIcon(canvas, iconOf(item), box.centerX(), TOP_Y, TOP_ICON, WORDS[look]);
            if (!isChosen(TOP, i)) continue;
            drawRing(canvas, box, TOP_SIZE);
            write(canvas, item.name, box.centerX(), TOP_Y + 84, 25, normal, fade(WORDS[look], ring), Paint.Align.CENTER);
        }

        for (int n = 0; n <= lines.get(ROW).size(); n++) {
            // The chosen one is the last, because its light lies over the others
            int i = n < lines.get(ROW).size() ? n : place[ROW];
            if (n == place[ROW]) continue;
            Apps.Item item = lines.get(ROW).get(i);
            RectF box = where(ROW, i);
            if (box.left > width) continue;
            float big = close(i, placePosition[ROW]);
            if (isApp(item)) {
                fill(Color.WHITE);
                canvas.drawBitmap(tile(item), null, box, paint);
            } else {
                plate(canvas, box, PLATE[look]);
                drawIcon(canvas, R.drawable.line_library, box.centerX(), box.centerY() - 20 * big, box.width() * 0.4f, WORDS[look]);
            }
            if (big > 0.5f) drawStrip(canvas, box, item.name, 2 * big - 1);
            if (isChosen(ROW, i)) drawRing(canvas, box, CORNER);
            if (isChosen(ROW, i) && options.carrying) drawArrows(canvas, box.left, box.right, box.centerY(), RING);
        }
        if (canArrange() && line == ROW) {
            write(canvas, say(options.carrying ? R.string.carry : R.string.hold_ok), width - LEFT, 606, 24, normal, fade(QUIET[look], ring), Paint.Align.RIGHT);
        }
        for (int i = 0; i < lines.get(CARDS).size(); i++) drawCard(canvas, i);
    }

    private int iconOf(Apps.Item item) {
        switch (item.id) {
            case LIBRARY: return R.drawable.line_library;
            case GEAR: case Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS: return R.drawable.line_settings;
            case ACHIEVEMENTS: return R.drawable.line_trophy;
            case Settings.ACTION_WIFI_SETTINGS: return R.drawable.line_network;
            default: return icons.containsKey(item.id) ? icons.get(item.id) : R.drawable.line_user;
        }
    }

    /** The name of an app at the lower edge of its tile. */
    private void drawStrip(Canvas canvas, RectF box, String name, float seen) {
        fill(fade(STRIP[look], seen * 0.93f));
        canvas.drawRoundRect(box.left, box.bottom - STRIP_HIGH, box.right, box.bottom, CORNER, CORNER, paint);
        canvas.drawRect(box.left, box.bottom - STRIP_HIGH, box.right, box.bottom - CORNER, paint);
        write(canvas, name, box.left + 13, box.bottom - 18, NAME, fade(WORDS[look], seen), box.width() - 26);
    }

    private void drawCard(Canvas canvas, int i) {
        Apps.Item item = lines.get(CARDS).get(i);
        RectF box = where(CARDS, i);
        int wide = Math.round(box.width()), high = (int) CARD_HIGH;
        boolean app = i > 0 && !news.isEmpty() && item == news.get(0);
        if (browse == null) browse = drawBrowse(wide, high);
        if (app && fresh == null) fresh = drawTile(item.picture.bitmap, wide, high);
        fill(Color.WHITE);
        if (i == 0 || app) canvas.drawBitmap(i == 0 ? browse : fresh, null, box, paint);
        else drawPlain(canvas, box, i);
        if (i > 0 && !app) {
            drawIcon(canvas, iconOf(item), box.centerX(), box.top + 84, 62, WORDS[look]);
        } else if (look == 0) {
            canvas.drawBitmap(shade, null, box, paint);
        } else {
            fill(STRIP[look] | 0xFF000000);
            canvas.drawRoundRect(box.left, box.bottom - CARD_STRIP, box.right, box.bottom, CORNER, CORNER, paint);
            canvas.drawRect(box.left, box.bottom - CARD_STRIP, box.right, box.bottom - CORNER, paint);
        }
        String name = item.name;
        if (app) {
            // Like a small label: whether it is new, or was only updated
            String label = newsLines.get(0);
            text.setTypeface(normal);
            text.setTextSize(20);
            float end = box.left + 66 + text.measureText(label);
            fill(0xD9101214);
            canvas.drawRoundRect(box.left + 16, box.top + 16, end, box.top + 50, 5, 5, paint);
            drawIcon(canvas, R.drawable.line_download, box.left + 36, box.top + 33, 22, Color.WHITE);
            write(canvas, label, box.left + 54, box.top + 40, 20, normal, Color.WHITE, Paint.Align.LEFT);
        } else if (item == card) {
            write(canvas, earned, box.right - 26, box.bottom - 26, 24, normal, QUIET[look], Paint.Align.RIGHT);
            fill(EMPTY[look]);
            canvas.drawRect(box.left, box.bottom - 6, box.right, box.bottom, paint);
            fill(RING);
            canvas.drawRect(box.left, box.bottom - 6, box.left + box.width() * toNextLevel, box.bottom, paint);
        } else if (item == store) {
            name = say(R.string.store);
        }
        write(canvas, name, box.left + 26, box.bottom - 26, NAME, WORDS[look], box.width() - (item == card ? 150 : 52));
        if (isChosen(CARDS, i)) drawRing(canvas, box, CORNER);
    }

    /** A card without a picture, with some points of light. They are always at the same places. */
    private void drawPlain(Canvas canvas, RectF box, int number) {
        plate(canvas, box, CARD[look]);
        canvas.save();
        canvas.clipRect(box);
        drawLight(canvas, box.left + 40, number % 2 == 0 ? box.bottom : box.top, box.width() * 1.7f, box.height() * 2.2f, CARD_LIGHT[look]);
        for (int i = 0; i < 16; i++) {
            fill(fade(look == 0 ? Color.WHITE : RING, 0.12f + 0.07f * (i % 5)));
            canvas.drawCircle(box.left + (i * 137 + number * 61) % box.width(), box.top + (i * 53 + number * 31) % (box.height() - 70) + 12, 1.2f + i % 3 * 0.6f, paint);
        }
        canvas.restore();
    }

    private void drawShelf(Canvas canvas, int line, float width) {
        float top = tops[line];
        if (line == BAND) {
            fill(Color.WHITE);
            drawInto(canvas, sky, 0, top - BAND_EDGE, width, top + TILE + BAND_EDGE);
            write(canvas, say(R.string.achievements), LEFT, top + 58, 48, WORDS[look], BAND_LEFT_X - 30);
            write(canvas, level + "  |  " + say(R.string.points, Integer.parseInt(score)), LEFT, top + 108, NAME, WORDS[look], BAND_LEFT_X - 30);
            write(canvas, say(R.string.unlocked) + ": " + earned, LEFT, top + 146, NAME, WORDS[look], BAND_LEFT_X - 30);
        } else if (line != BARS) {
            write(canvas, title(line), LEFT, top - 35, TITLE, bold, WORDS[look], Paint.Align.LEFT);
        }
        List<Apps.Item> items = lines.get(line);
        for (int n = 0; n <= items.size(); n++) {
            boolean here = line == this.line;
            int i = n < items.size() ? n : place[line];
            if (here && n == place[line] || !here && n == items.size()) continue;
            Apps.Item item = items.get(i);
            RectF box = where(line, i);
            if (box.right < 0 || box.left > width) continue;
            if (line == BARS) drawBar(canvas, box, item);
            else if (line == HUB && i > 0) drawFact(canvas, box, item);
            else if (line == BAND) drawNear(canvas, box, item);
            else if (line == PAGES) drawGreen(canvas, box, item);
            else {
                fill(Color.WHITE);
                canvas.drawBitmap(tile(item), null, box, paint);
                if (isChosen(line, i)) drawStrip(canvas, box, item.name, ring);
            }
            if (isChosen(line, i)) drawRing(canvas, box, CORNER);
        }
    }

    private void drawBar(Canvas canvas, RectF box, Apps.Item item) {
        plate(canvas, box, PLATE[look]);
        drawIcon(canvas, iconOf(item), box.left + 41, box.centerY(), 31, WORDS[look]);
        write(canvas, item.name, box.left + 73, box.centerY() + 10, NAME, WORDS[look], box.width() - 90);
    }

    /** One of the wide cards about the last app: its next achievement, when it was opened, and its size. */
    private void drawFact(Canvas canvas, RectF box, Apps.Item item) {
        Facts.App about = facts.app(recent.get(0).id);
        plate(canvas, box, PLATE[look]);
        int icon = R.drawable.line_drive;
        String first = about.size == 0 ? item.name : Facts.size(about.size), second = about.version.isEmpty() ? item.about : say(R.string.version) + " " + about.version;
        if (item.id.equals(NEXT)) {
            Facts.Trophy trophy = next(about.trophies);
            icon = R.drawable.line_trophy;
            first = trophy.name;
            second = trophy.about;
            float left = box.left + 30, right = box.right - 30, y = box.top + 124;
            fill(EMPTY[look]);
            canvas.drawRoundRect(left, y, right, y + 6, 3, 3, paint);
            fill(RING);
            canvas.drawRoundRect(left, y, left + Math.max(6, (right - left) * trophy.progress), y + 6, 3, 3, paint);
            write(canvas, (int) (100 * trophy.progress) + "%", right, box.top + 70, NAME, normal, QUIET[look], Paint.Align.RIGHT);
        } else if (item.id.equals(HERE)) {
            icon = R.drawable.line_clock;
            first = say(R.string.last_opened) + ": " + ago(about.last);
            second = say(R.string.times_opened) + ": " + about.opened;
        }
        drawIcon(canvas, icon, box.left + 52, box.top + 60, 44, WORDS[look]);
        write(canvas, first, box.left + 30, box.bottom - 70, NAME, WORDS[look], box.width() - 60);
        write(canvas, second, box.left + 30, box.bottom - 34, 24, QUIET[look], box.width() - 60);
    }

    /** An achievement that is nearly there: how far it is runs around the cup. */
    private void drawNear(Canvas canvas, RectF box, Apps.Item item) {
        Goal goal = goals.get(Integer.parseInt(item.id.substring(ACHIEVEMENTS.length() - 1)));
        plate(canvas, box, PLATE[look]);
        drawCup(canvas, goal, box.centerX(), box.top + 92, 52);
        text.setTypeface(normal);
        text.setTextSize(NAME);
        write(canvas, shorten(item.name, TILE - 30), box.centerX(), box.bottom - 72, NAME, normal, WORDS[look], Paint.Align.CENTER);
        write(canvas, goal.earned ? goal.state : say(R.string.points, Integer.parseInt(goal.points)), box.centerX(), box.bottom - 36, 23, normal, QUIET[look], Paint.Align.CENTER);
    }

    private void drawCup(Canvas canvas, Goal goal, float x, float y, float size) {
        lit.set(x - size, y - size, x + size, y + size);
        stroke(EMPTY[look], 6);
        canvas.drawOval(lit, paint);
        stroke(RING, 6);
        canvas.drawArc(lit, -90, 360 * goal.progress, false, paint);
        if (goal.earned) {
            fill(GREEN);
            canvas.drawCircle(x, y, size - 3, paint);
        }
        drawIcon(canvas, R.drawable.line_trophy, x, y, size, goal.earned ? Color.WHITE : QUIET[look]);
    }

    /** A settings page as a green tile. */
    private void drawGreen(Canvas canvas, RectF box, Apps.Item item) {
        fill(GREEN);
        canvas.drawRoundRect(box, CORNER, CORNER, paint);
        drawIcon(canvas, iconOf(item), box.centerX(), box.top + 104, 104, Color.WHITE);
        String[] name = names.get(item);
        if (name == null) {
            text.setTypeface(normal);
            text.setTextSize(25);
            names.put(item, name = wrap(item.name, TILE - 28, 2));
        }
        for (int i = 0; i < name.length; i++) {
            write(canvas, name[i], box.left + 14, box.bottom - 16 - (name.length - 1 - i) * 30, 25, normal, Color.WHITE, Paint.Align.LEFT);
        }
    }

    // ---- The page with all apps, achievements and settings ----

    private void drawPage(Canvas canvas, float width) {
        int layer = over < 1 ? canvas.saveLayerAlpha(0, 0, width, 1080, (int) (255 * over)) : canvas.save();
        fill(PAGE[look]);
        canvas.drawRect(0, 0, width, 1080, paint);
        canvas.translate(0, 50 * (1 - over));
        int look = gridLook();
        canvas.save();
        canvas.clipRect(NAV_WIDE, GRID_Y - 24, width, 1080);
        for (int n = 0; n <= lines.get(GRID).size(); n++) {
            int i = n < lines.get(GRID).size() ? n : place[GRID];
            if (n == place[GRID] || i >= lines.get(GRID).size()) continue;
            Apps.Item item = lines.get(GRID).get(i);
            RectF box = where(GRID, i);
            box.offset(0, -gridScroll);
            if (box.bottom < GRID_Y - 24 || box.top > 1080) continue;
            if (look == APPS) {
                fill(Color.WHITE);
                canvas.drawBitmap(tile(item), null, box, paint);
                if (isChosen(GRID, i)) drawStrip(canvas, box, item.name, ring);
            } else {
                drawWide(canvas, box, item, look);
            }
            if (isChosen(GRID, i)) drawRing(canvas, box, CORNER);
        }
        canvas.restore();
        write(canvas, lines.get(NAV).get(place[NAV]).name, GRID_X, 122, 46, bold, WORDS[this.look], Paint.Align.LEFT);
        String about = look == GOALS ? level + "  |  " + say(R.string.points, Integer.parseInt(score)) + "  |  " + earned
                : look == SETTINGS ? "" : say(R.string.order) + ": " + say(new int[]{R.string.order_last, R.string.order_names, R.string.order_own}[facts.order]);
        write(canvas, about, GRID_X, 164, 25, normal, QUIET[this.look], Paint.Align.LEFT);

        fill(SIDE[this.look]);
        canvas.drawRect(0, -50, NAV_WIDE, 1130, paint);
        write(canvas, say(R.string.app_name), 78, 122, 36, bold, WORDS[this.look], Paint.Align.LEFT);
        for (int i = 0; i < lines.get(NAV).size(); i++) {
            Apps.Item item = lines.get(NAV).get(i);
            RectF box = where(NAV, i);
            boolean here = i == place[NAV];
            if (here) plate(canvas, box, PLATE[this.look]);
            if (here && line != NAV) {
                fill(RING);
                canvas.drawRoundRect(box.left, box.top + 16, box.left + 5, box.bottom - 16, 2, 2, paint);
            }
            write(canvas, item.name, box.left + 22, box.centerY() + 10, 29, here ? WORDS[this.look] : QUIET[this.look], box.width() - 90);
            int count = item.id.equals(ACHIEVEMENTS) ? goals.size() : sizes.computeIfAbsent(item.id, one -> gridOf(one).size());
            write(canvas, String.valueOf(count), box.right - 18, box.centerY() + 9, 24, normal, QUIET[this.look], Paint.Align.RIGHT);
            if (isChosen(NAV, i)) drawRing(canvas, box, CORNER);
        }
        canvas.restoreToCount(layer);
    }

    /** An achievement or a settings page, with a line that tells more. */
    private void drawWide(Canvas canvas, RectF box, Apps.Item item, int kind) {
        plate(canvas, box, PLATE[look]);
        float x = box.left + 106, wide = box.right - x - 24, y = box.top;
        if (kind == SETTINGS) {
            drawIcon(canvas, iconOf(item), box.left + 54, box.centerY(), 58, WORDS[look]);
        } else {
            Goal goal = goals.get(Integer.parseInt(item.id.substring(ACHIEVEMENTS.length() - 1)));
            drawCup(canvas, goal, box.left + 56, box.centerY(), 34);
            write(canvas, goal.state, x, y + 122, 22, goal.earned ? RING : QUIET[look], wide);
            write(canvas, goal.points, box.right - 24, y + 48, NAME, bold, WORDS[look], Paint.Align.RIGHT);
            wide -= 60;
        }
        String[] about = names.get(item);
        if (about == null) {
            text.setTypeface(normal);
            text.setTextSize(23);
            names.put(item, about = wrap(kind == SETTINGS ? factOf(item) : item.about, wide, kind == SETTINGS ? 2 : 1));
        }
        write(canvas, item.name, x, y + 50, 28, WORDS[look], wide);
        for (int i = 0; i < about.length; i++) write(canvas, about[i], x, y + 86 + 30 * i, 23, normal, QUIET[look], Paint.Align.LEFT);
    }

    // ---- Coming and going ----

    @Override
    float startTime() {
        return 1.1f;
    }

    /** A green light comes up out of the dark, and gets as wide as the screen. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        float way = ease(1 - left);
        fill(fade(look == 0 ? Color.BLACK : Color.WHITE, ease(left * 2)));
        canvas.drawRect(0, 0, width, 1080, paint);
        float size = 260 + width * 1.6f * way * way;
        drawLight(canvas, width / 2, 540, size * 1.6f, size, fade(GLOW, 0.75f * ease(Math.min(1, 5 * (1 - left))) * ease(left * 1.5f)));
    }

    @Override
    void drawGone(Canvas canvas, float width, float gone) {
        drawLaunch(canvas, width, gone);
    }

    // ---- Small pictures, made once ----

    private Bitmap drawTile(Bitmap picture, int wide, int high) {
        Bitmap tile = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        drawPicture(new Canvas(tile), picture, softColours(picture, wide / (float) high), 0, 0, wide, high, 0.62f, 0.5f);
        return round(tile);
    }

    /** The first three apps side by side, each with its whole picture. */
    private Bitmap drawBrowse(int wide, int high) {
        Bitmap card = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(card);
        canvas.drawColor(CARD[look]);
        int count = Math.min(3, recent.size());
        for (int i = 0; i < count; i++) {
            Bitmap picture = recent.get(i).picture.bitmap;
            float left = i * wide / (float) count, right = (i + 1) * wide / (float) count;
            drawPicture(canvas, picture, softColours(picture, (right - left) / high), left, 0, right, high, 0.42f, 0.36f);
        }
        return round(card);
    }

    private static Bitmap round(Bitmap picture) {
        Bitmap round = Bitmap.createBitmap(picture.getWidth(), picture.getHeight(), Bitmap.Config.ARGB_8888);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);
        cut.setShader(new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        new Canvas(round).drawRoundRect(0, 0, round.getWidth(), round.getHeight(), CORNER, CORNER, cut);
        round.setHasMipMap(true);
        return round;
    }

    /** Dark at the lower edge, so that white words can be read on every picture. */
    static Bitmap drawShade() {
        Bitmap bitmap = Bitmap.createBitmap(8, 64, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 8, 64, new LinearGradient(0, 0, 0, 64, new int[]{0, 0, 0xD9000000}, new float[]{0, 0.4f, 1}, Shader.TileMode.CLAMP), null);
        return bitmap;
    }
}
