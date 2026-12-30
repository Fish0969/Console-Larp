package io.github.fish0969.consolelarp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.provider.Settings;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A row of square tiles over a calm blue background, which is drawn behind this view. The chosen tile is always at the
 * same place and bigger, and what belongs to it is under it: the trophies of an app, the apps of a folder, the news,
 * or the library with all apps. Down goes into it, then it takes the whole screen, only a folder stays under its tile.
 * The icons at the top come down when they are chosen.
 */
final class RowMenu extends Menu {

    // Looks: change these freely
    private static final int LETTERS = 0xFFF4F7FE, SOFT_LETTERS = 0xFFBCCBEE, FRAME = 0xFFC9D8FB, DOT = 0xFF63B4FF;
    private static final int BAR_COLOUR = 0xFF1C4AAC, PANEL = 0x8A00061C, PANEL_LINE = 0x50D2DFFF, CARD = 0xD8060F33;
    private static final int LIST = 0x66000A2E, USER_BACK = 0xFFC3CEE0, USER_COLOUR = 0xFF4C6496, STAR = 0xFFF2C34E, DARK_BLUE = 0xFF04185C;
    /** The tiles that are no apps: the glass one, the blue one and the folders, from the top to the bottom. */
    private static final int[] GLASS = {0xC86B8FD0, 0xB02A5CB8}, BLUE = {0xFF2F6BE8, 0xFF0D33B8}, NAVY = {0xF0102C7A, 0xF00C2056};
    /** Every kind of cup from light to dark: bronze, silver, gold and platinum. */
    private static final int[][] CUPS = {{0xFFFFCFA6, 0xFFD07A44, 0xFF8E4520}, {0xFFFFFFFF, 0xFFC3CBD8, 0xFF7E8898},
            {0xFFFFF0B8, 0xFFEDB63E, 0xFFA86E10}, {0xFFF2F8FF, 0xFFA5C8FA, 0xFF5686D8}};

    // The row: a small tile, the chosen one, and where the ones beside it start
    private static final float ROW_Y = 208, SMALL = 200, GAP = 204, BIG = 330, BIG_X = 288, BAR = 70;
    private static final float BEFORE_X = 73.5f, NEXT_X = 632, ROW_X = 33, DARKER = 0.35f;
    /** How many tiles the row has at most. The other apps are in the folders and in the library. */
    private static final int MOST_TILES = 13;
    private static final float NAME_X = 640, NAME_Y = 597, NAME_SIZE = 64, KIND_Y = 645, KIND_SIZE = 30;
    // The icons at the top, as parts of the width of the screen, and how far down everything goes when they are chosen
    private static final float ICON_Y = 102, ICON_SIZE = 47, BADGE_Y = 38, SMALL_LETTERS = 31, DOWN = 704;
    private static final float OPEN_Y = 732, OPEN_X = 150, OPEN_GAP = 158, OPEN_SIZE = 60, CHOSEN_SIZE = 112;
    // The options at the right edge
    private static final float OPTIONS_WIDE = 620, OPTIONS_Y = 200, OPTION_HIGH = 88, ORDER_HIGH = 120;
    // What is under the row, and how far up it goes when it is chosen
    private static final float UNDER_Y = 664, UP = 480, SIDE_X = 145, SIDE = 97.5f, TITLE_Y = 112, TITLE_LINE = 150, END_Y = 1040;

    /** The icons from left to right: what Android calls the page, or an id of our own, and the picture. */
    private static final Object[][] ICON_ROW = {
            {"own:notes", R.drawable.line_bell},
            {Settings.ACTION_BLUETOOTH_SETTINGS, R.drawable.line_remote},{Settings.ACTION_CAST_SETTINGS, R.drawable.page_cast},
            {Settings.ACTION_DATE_SETTINGS, R.drawable.page_date}, {Settings.ACTION_SOUND_SETTINGS, R.drawable.page_sound},
            {Settings.ACTION_DREAM_SETTINGS, R.drawable.page_dream},
            {Settings.ACTION_INTERNAL_STORAGE_SETTINGS, R.drawable.page_storage},
            {Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS, R.drawable.page_apps},
            {Settings.ACTION_WIFI_SETTINGS, R.drawable.page_wifi}, {Settings.ACTION_DEVICE_INFO_SETTINGS, R.drawable.page_about},
            {Settings.ACTION_SYNC_SETTINGS, R.drawable.line_user}, {"own:trophies", R.drawable.line_trophy},
            {Settings.ACTION_SETTINGS, R.drawable.icon_settings}};
    private static final String NOTES = "own:notes", PADS = Settings.ACTION_BLUETOOTH_SETTINGS,
            USER = Settings.ACTION_SYNC_SETTINGS, TROPHIES = "own:trophies";
    /** Pictures for the trophies of the whole TV, in the order of Facts.RULES. */
    private static final int[] TROPHY_ICONS = {R.drawable.line_play, R.drawable.page_apps, R.drawable.line_clock,
            R.drawable.page_dream, R.drawable.line_star, R.drawable.icon_network, R.drawable.line_library, R.drawable.page_style,
            R.drawable.icon_games, R.drawable.line_friends, R.drawable.line_news, R.drawable.line_crown};

    /** The lines from top to bottom. */
    private static final int ICONS = 0, TILES = 1, UNDER = 2;
    /** What can be under a tile. */
    private static final int NEWS = 0, FOLDER = 1, LIBRARY = 2, PANELS = 3;
    /** How wide one of them would like to be, how much room is between two, and where the first one is under the top. */
    private static final float[] WISH = {420, 208, 840, 5000}, BETWEEN = {12, 8, 14, 0}, FIRST = {0, 0, 0, 424};
    /** How high one is with the room under it. The news also have a wide picture. */
    private static final float[] HIGH = {96, 74, 110, 92};
    /** Names that are cut to fit are kept, because the places for them have different widths. */
    private static final int TITLE = 0, CARD_NAME = 1, LINE_NAME = 2, SHORT_NAME = 3;

    /** A tile of the row with what is under it. */
    private static final class Tile {
        final Apps.Item item;
        final int under;
        final List<Apps.Item> items;
        /** The line under its name. */
        final String about;
        /** Only for apps, and for the whole TV: what is told about the trophies in items. */
        Panel panel;

        Tile(Apps.Item item, int under, List<Apps.Item> items, String about) {
            this.item = item;
            this.under = under;
            this.items = items;
            this.about = about;
        }
    }

    /** The texts about the trophies of an app or of the whole TV. */
    private static final class Panel {
        List<Facts.Trophy> trophies;
        /** The most recent one, or the next one when there is none yet. Null when nothing is known. */
        Facts.Trophy trophy;
        /** The app that it is from, or null when it is one of the whole TV. */
        Apps.Item app;
        String title, progressName, percent, trophyName, trophyLine;
        float progress;
        final String[] count = new String[4], when = new String[Facts.RULES.length];
        final List<String> names = new ArrayList<>(), values = new ArrayList<>();
    }

    private List<Apps.Column> columns;
    /** All apps in the chosen order, without the store. */
    private final List<Apps.Item> apps = new ArrayList<>();
    private final List<Tile> tiles = new ArrayList<>();
    private Tile whatsNew;
    /** The trophies of the whole TV, and whether they are what is under now. They are only there through their icon. */
    private Tile whole;
    private boolean ofWhole;
    /** By the id of the app: a line like "Video", and the size. */
    private final Map<String, String> kinds = new HashMap<>(), sizes = new HashMap<>();
    /** The texts of the news, in the order of the cards. */
    private final List<String> newsLines = new ArrayList<>();
    /** The latest news, one after the other beside their icon. */
    private final List<String> messages = new ArrayList<>();
    private static final int MOST_MESSAGES = 5, MESSAGE_TIME = 6000, MESSAGE_FADE = 400;
    private final String start = getContext().getString(R.string.start);
    private final String hold = getContext().getString(R.string.hold_ok), carry = getContext().getString(R.string.carry);
    private final String move = getContext().getString(R.string.option_move), order = getContext().getString(R.string.order);
    private final String noNews = getContext().getString(R.string.whats_new_none), noApps = getContext().getString(R.string.library_none);
    private String newsCount = "", freshCount = "", battery = "", level = "", status = "";
    /** The news that were already looked at have no number any more. It stays when the style changes. */
    private static long newsSeen;

    /** From 0 to 1: how far the icons have come down, how far somebody has gone into what is under a tile, and how much
     * of the screen it has taken. A folder stays under its tile and takes nothing. */
    private float open, inside, page;
    /** How far everything has gone up in a long folder. */
    private float slide;
    /** Where the frame is on its way to the chosen one. */
    private float row, column;
    /** Where the chosen one is on the screen. From there it grows when it opens. */
    private final RectF spot = new RectF();

    private final Map<String, Bitmap> backs = new HashMap<>();
    private final List<Map<String, String>> cut = Arrays.asList(new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());
    private float cutWidth;

    private final Typeface thin, normal;
    private final Bitmap glass = drawShades(GLASS), blue = drawShades(BLUE), navy = drawShades(NAVY);
    private final Bitmap shine = drawShine(), arrow = drawArrow();
    private final Bitmap[] cups = new Bitmap[CUPS.length];

    RowMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        thin = Typeface.createFromAsset(context.getAssets(), "selawik-light.ttf");
        normal = Typeface.createFromAsset(context.getAssets(), "selawik.ttf");
        for (Object[] icon : ICON_ROW) loadIcon((int) icon[1]);
        for (int icon : TROPHY_ICONS) loadIcon(icon);
        for (int icon : new int[]{R.drawable.line_store, R.drawable.line_folder, R.drawable.line_news, R.drawable.line_library}) loadIcon(icon);
        Bitmap cup = BitmapFactory.decodeResource(getResources(), R.drawable.line_trophy);
        for (int i = 0; i < cups.length; i++) cups[i] = drawCup(cup, CUPS[i]);
    }

    // ---- What there is ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        this.columns = columns;
        Map<String, Apps.Item> all = new HashMap<>();
        // The apps of every kind. The network has no kind of its own, its apps are browsers
        List<List<Apps.Item>> ofKind = new ArrayList<>();
        for (int i = 0; i < Apps.NAMES.length; i++) ofKind.add(new ArrayList<>());
        for (Apps.Column from : columns) {
            int kind = from.kind == Apps.NETWORK ? Apps.APPS : from.kind;
            for (Apps.Item item : from.items) {
                all.put(item.id, item);
                if (item.about != null) continue;
                ofKind.get(kind).add(item);
                kinds.put(item.id, getContext().getString(Apps.NAMES[kind]));
                long size = facts.app(item.id).size;
                sizes.put(item.id, size > 0 ? Facts.size(size) : "");
            }
        }

        // The tile, the icon and the line where we are now
        String tile = lines.isEmpty() ? stayOn : lines.get(TILES).get(place[TILES]).id;
        String icon = lines.isEmpty() ? stayOn : lines.get(ICONS).get(place[ICONS]).id;
        int before = lines.isEmpty() ? TILES : line;
        fillTiles(all, ofKind);
        List<Apps.Item> top = new ArrayList<>(), middle = new ArrayList<>();
        for (Object[] one : ICON_ROW) {
            Apps.Item item = one[0].equals(NOTES) ? own(NOTES, R.string.notifications) : one[0].equals(TROPHIES) ? whole.item : all.get(one[0]);
            if (item != null) top.add(item);
        }
        for (Tile one : tiles) middle.add(one.item);

        setLines(Arrays.asList(top, middle, Collections.emptyList()), TILES, null);
        boolean lost = find(middle, tile) < 0;
        // The first app is after the news
        int first = tiles.indexOf(whatsNew) + 1;
        jump(TILES, !lost ? find(middle, tile) : middle.size() > first + 1 ? first : first - 1);
        jump(ICONS, Math.max(0, find(top, icon)));
        ofWhole &= before == UNDER;
        look();
        int under = lost && !ofWhole ? -1 : find(source().items, stayOn);
        if (before == UNDER && under < 0) before = ofWhole ? ICONS : TILES;
        else if (before == UNDER) jump(UNDER, under);
        line = before;
        linePosition = line;
        int across = across(source().under, width());
        row = place[UNDER] / across;
        column = place[UNDER] % across;
        fillTexts();
    }

    /** The store, what is new, the apps that were opened last, the folders, and the library with everything. */
    private void fillTiles(Map<String, Apps.Item> all, List<List<Apps.Item>> ofKind) {
        tiles.clear();
        newsLines.clear();
        apps.clear();
        List<Apps.Item> news = new ArrayList<>(), library = new ArrayList<>();
        for (Facts.News one : facts.news) {
            if (!all.containsKey(one.id)) continue;
            news.add(all.get(one.id));
            newsLines.add(getContext().getString(one.added ? R.string.installed : R.string.updated) + "  ·  " + ago(one.when));
        }
        Apps.Item store = all.get(Apps.STORE);
        if (store != null) tiles.add(new Tile(store, PANELS, trophiesOf(facts.app(store.id).trophies), kinds.get(store.id)));
        tiles.add(whatsNew = new Tile(own("own:news", R.string.whats_new), NEWS, news, ""));

        List<Tile> folders = new ArrayList<>();
        // Videos first, because this is a TV
        for (int kind : new int[]{Apps.VIDEO, Apps.GAMES, Apps.MUSIC, Apps.PHOTOS, Apps.APPS}) {
            List<Apps.Item> items = ofKind.get(kind);
            library.addAll(items);
            items.remove(store); // It has its tile
            apps.addAll(items);
            if (items.size() > 1) folders.add(new Tile(own("own:folder" + kind, Apps.NAMES[kind]), FOLDER, items, count(items)));
        }
        apps.sort((a, b) -> facts.compare(a.id, a.name, b.id, b.name));
        for (Apps.Item item : apps.subList(0, Math.min(apps.size(), MOST_TILES - 3 - folders.size()))) {
            tiles.add(new Tile(item, PANELS, trophiesOf(facts.app(item.id).trophies), kinds.get(item.id)));
        }
        tiles.addAll(folders);
        Collator alphabet = Collator.getInstance();
        library.sort((a, b) -> alphabet.compare(a.name, b.name));
        String space = facts.space == 0 ? "" : "  ·  " + getContext().getString(R.string.free_space, Facts.size(facts.free), Facts.size(facts.space));
        tiles.add(new Tile(own("own:library", R.string.library), LIBRARY, library, count(library) + space));
        whole = new Tile(own(TROPHIES, R.string.trophies), PANELS, trophiesOf(facts.trophies), "");
    }

    private String count(List<Apps.Item> items) {
        return items.size() == 1 ? getContext().getString(R.string.item_one) : getContext().getString(R.string.items, items.size());
    }

    /** Something that is no app. It never gets to open(). */
    private Apps.Item own(String id, int name) {
        return new Apps.Item(id, getContext().getString(name), "", new Intent(), null);
    }

    private static List<Apps.Item> trophiesOf(List<Facts.Trophy> trophies) {
        List<Apps.Item> items = new ArrayList<>();
        for (Facts.Trophy trophy : trophies) {
            items.add(new Apps.Item("own:trophy" + items.size(), trophy.name, trophy.about, new Intent(), null));
        }
        return items;
    }

    /** The small texts beside the icons. */
    private void fillTexts() {
        messages.clear();
        List<Apps.Item> news = whatsNew.items;
        for (int i = 0; i < Math.min(MOST_MESSAGES, news.size()); i++) messages.add(newsLines.get(i).split("  ·")[0] + ".  " + news.get(i).name);
        long week = System.currentTimeMillis() - 7 * 24 * 60 * 60 * 1000L;
        int fresh = 0;
        for (Facts.News one : facts.news) if (one.when > Math.max(week, newsSeen)) fresh++;
        newsCount = fresh == 0 ? "" : String.valueOf(fresh);
        freshCount = facts.fresh.isEmpty() ? "" : String.valueOf(facts.fresh.size());
        battery = facts.battery < 0 ? "" : facts.battery + "%";
        level = String.valueOf(Facts.level(Facts.points(facts.earned())));
        status = getContext().getString(facts.online ? R.string.online : R.string.offline);
        for (Map<String, String> names : cut) names.clear();
    }

    /** Made when it is seen for the first time. */
    private Panel panelOf(Tile tile) {
        if (tile.panel != null) return tile.panel;
        Panel panel = tile.panel = new Panel();
        boolean all = tile == whole;
        Facts.App app = facts.app(tile.item.id);
        panel.trophies = all ? facts.trophies : app.trophies;
        List<Facts.Trophy> earned = all ? facts.earned() : Facts.earned(app.trophies);
        int points = Facts.points(earned), reached = Facts.level(points);
        panel.title = getContext().getString(all ? R.string.level : R.string.trophies, reached);
        panel.progressName = all ? getContext().getString(R.string.to_level, reached + 1) : getContext().getString(R.string.progress);
        panel.progress = all ? Facts.toNextLevel(points) : earned.size() / (float) Math.max(1, app.trophies.size());
        panel.percent = percent(panel.progress);
        int[] count = Facts.count(earned);
        for (int i = 0; i < 4; i++) panel.count[i] = String.valueOf(count[i]);
        for (int i = 0; i < panel.trophies.size(); i++) {
            Facts.Trophy trophy = panel.trophies.get(i);
            panel.when[i] = trophy.earned > 0 ? ago(trophy.earned) : percent(trophy.progress);
        }
        if (!panel.trophies.isEmpty()) {
            panel.trophy = earned.isEmpty() ? panel.trophies.get(0) : earned.get(0);
            panel.trophyName = getContext().getString(earned.isEmpty() ? R.string.next_trophy_title : R.string.latest_trophy);
            panel.trophyLine = earned.isEmpty() ? panel.trophy.about : ago(panel.trophy.earned);
            panel.app = all ? appOf(panel.trophy) : tile.item;
            if (all && panel.app != null) panel.trophyLine = panel.app.name + "  ·  " + panel.trophyLine;
        }

        if (all) {
            int most = facts.trophies.size();
            for (Facts.App one : facts.apps.values()) most += one.trophies.size();
            fact(panel, R.string.trophies, getContext().getString(R.string.place_of, earned.size(), most));
            fact(panel, R.string.points_name, String.valueOf(points));
            fact(panel, R.string.times_opened, String.valueOf(facts.opened));
        } else {
            fact(panel, R.string.last_opened, ago(app.last));
            fact(panel, R.string.times_opened, String.valueOf(app.opened));
            if (app.size > 0) fact(panel, R.string.size, Facts.size(app.size));
            if (!app.version.isEmpty()) fact(panel, R.string.version, app.version);
        }
        return panel;
    }

    private Apps.Item appOf(Facts.Trophy trophy) {
        for (Apps.Item item : tiles.get(tiles.size() - 1).items) {
            if (facts.app(item.id).trophies.contains(trophy)) return item;
        }
        return null;
    }

    private void fact(Panel panel, int name, String value) {
        panel.names.add(getContext().getString(name));
        panel.values.add(value);
    }

    private static String percent(float part) {
        return (int) (part * 100 + 0.01f) + "%";
    }

    private static int find(List<Apps.Item> items, String id) {
        for (int i = 0; i < items.size(); i++) if (items.get(i).id.equals(id)) return i;
        return -1;
    }

    // ---- Choosing ----

    /** The tile that what is under the row belongs to. */
    private Tile source() {
        return ofWhole ? whole : tiles.get(place[TILES]);
    }

    /** Puts what belongs to the chosen tile under it. */
    private void look() {
        if (lines.get(UNDER) == source().items) return;
        lines.set(UNDER, source().items);
        jump(UNDER, 0);
        row = column = 0;
    }

    private void jump(int line, int to) {
        placePosition[line] = place[line] = to;
    }

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        if (line == UNDER) {
            goUnder(x, y);
            return;
        }
        move(y, x);
        if (line == TILES) {
            ofWhole = false;
            look();
        }
        if (line == UNDER) looked();
    }

    private void goUnder(int x, int y) {
        int across = across(source().under, width()), at = place[UNDER], last = lines.get(UNDER).size() - 1;
        int next = at + x + y * across;
        if (y < 0 && next < 0) back();
        // The last line can be shorter than the one above it
        else if (y > 0 && next > last && at / across < last / across) move(0, last - at);
        else if (next >= 0 && next <= last && (x == 0 || next / across == at / across)) move(0, next - at);
    }

    /** The numbers beside the news are only for what nobody has seen. */
    private void looked() {
        if (source().under != NEWS) return;
        newsSeen = System.currentTimeMillis();
        newsCount = "";
    }

    @Override
    void press() {
        if (lines.isEmpty()) return;
        String id = chosen().id;
        if (!id.startsWith("own:")) {
            super.press();
        } else if (line == TILES) {
            go(0, 1);
        } else if (line == ICONS) {
            ofWhole = id.equals(TROPHIES);
            if (!ofWhole) place[TILES] = tiles.indexOf(whatsNew);
            look();
            move(lines.get(UNDER).isEmpty() ? 1 : 2, 0);
            if (line == UNDER) looked();
        }
    }

    // ---- The order of the apps ----

    @Override
    boolean canArrange() {
        if (lines.isEmpty() || line == ICONS || line == UNDER && source().under != FOLDER && source().under != LIBRARY) return false;
        // The store has its own place
        return isApp(chosen()) && !chosen().id.equals(Apps.STORE);
    }

    @Override
    boolean canCarry() {
        return line == TILES;
    }

    @Override
    List<Apps.Item> sortedApps() {
        return apps;
    }

    @Override
    void arranged(String stayOn) {
        setColumns(columns, stayOn);
    }

    @Override
    boolean back() {
        if (lines.isEmpty() || line == TILES) return false;
        move(line == ICONS ? 1 : ofWhole ? -2 : -1, 0);
        if (line == TILES) {
            ofWhole = false;
            look();
        }
        return true;
    }

    @Override
    String spoken() {
        return line == UNDER && source().under == PANELS ? chosen().name + ", " + chosen().about : super.spoken();
    }

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        if (lines.isEmpty()) return moving;
        int across = across(source().under, width());
        float toRow = place[UNDER] / across, toColumn = place[UNDER] % across;
        float toOpen = line == ICONS || line == UNDER && ofWhole ? 1 : 0, toInside = line == UNDER ? 1 : 0;
        float toPage = source().under == FOLDER ? 0 : toInside;
        row = Motion.approach(row, toRow, seconds);
        column = Motion.approach(column, toColumn, seconds);
        open = Motion.approach(open, toOpen, seconds);
        inside = Motion.approach(inside, toInside, seconds);
        page = Motion.approach(page, toPage, seconds);
        return moving || row != toRow || column != toColumn || open != toOpen || inside != toInside || page != toPage;
    }

    // ---- Drawing ----

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        if (width != cutWidth) {
            for (Map<String, String> names : cut) names.clear();
            cutWidth = width;
        }
        // At the start everything comes to its place
        float come = (1 - started) * (1 - started);
        if (!tiles.isEmpty()) {
            slide = source().under == FOLDER ? Math.max(0, UNDER_Y + (row + 1) * high(FOLDER, width) - END_Y) * inside : 0;
            drawUnder(canvas, width, come);
            drawTiles(canvas, width, come, now);
            drawTitles(canvas, width, come);
            drawIcons(canvas, width, -80 * come - slide, now);
        }
        // It hides while the row goes past it
        float seen = ofWhole ? 1 : Math.max(0, Math.max(1 - 6 * page, 3 * page - 2));
        drawText(canvas, clock(), width - SIDE, ICON_Y + 13 - 80 * come - slide, 38, thin, fade(LETTERS, seen), Paint.Align.RIGHT);
        if (options.seen > 0) drawOptions(canvas, width, options.seen);
    }

    /** A dark sheet that comes from the right edge, with one line for everything that can be done. */
    private void drawOptions(Canvas canvas, float width, float seen) {
        fill(fade(Color.BLACK, 0.45f * seen));
        canvas.drawRect(0, 0, width, 1080, paint);
        float left = width - OPTIONS_WIDE * seen, x = left + 60, right = left + OPTIONS_WIDE;
        fill(DARK_BLUE);
        canvas.drawRect(left, 0, right, 1080, paint);
        drawInto(canvas, navy, left, 0, right, 1080);
        drawText(canvas, fit(CARD_NAME, options.app.name, 40, OPTIONS_WIDE - 120), x, 116, 40, normal, LETTERS, Paint.Align.LEFT);
        fill(PANEL_LINE);
        canvas.drawRect(left + 40, 150, right - 40, 152, paint);
        float y = OPTIONS_Y + options.down(options.position, OPTION_HIGH, ORDER_HIGH);
        fill(0xFF2A5FCB);
        canvas.drawRect(left + 24, y, right - 24, y + OPTION_HIGH, paint);
        drawFrame(canvas, left + 24, y, right - 24, y + OPTION_HIGH, 1);
        for (int i = 0; i < options.rows.size(); i++) {
            float middle = OPTIONS_Y + options.down(i, OPTION_HIGH, ORDER_HIGH) + OPTION_HIGH / 2;
            drawText(canvas, options.name(i), x, middle + 12, 36, normal, LETTERS, Paint.Align.LEFT);
            if (options.rows.get(i) == Options.LAST_OPENED) {
                fill(PANEL_LINE);
                canvas.drawRect(left + 40, middle - OPTION_HIGH / 2 - 92, right - 40, middle - OPTION_HIGH / 2 - 90, paint);
                drawText(canvas, order, x, middle - OPTION_HIGH / 2 - 26, 29, normal, SOFT_LETTERS, Paint.Align.LEFT);
            }
            if (!options.isMarked(i)) continue;
            fill(DOT);
            canvas.drawCircle(right - 70, middle, 10, paint);
        }
    }

    /** How much is seen of what belongs to a tile. Only one at a time, so that no letters lie on others. */
    private float seen(int tile) {
        return Math.max(0, 2 * close(tile, placePosition[TILES]) - 1);
    }

    // ---- The row ----

    private void drawTiles(Canvas canvas, float width, float come, long now) {
        float top = Math.round(ROW_Y + open * DOWN + page * (ofWhole ? 510 : -720) - slide);
        if (top + BIG + BAR < 0 || top > 1080) return;
        float position = placePosition[TILES];
        // The chosen one is the last, because the others go under it while it is moved to another place
        for (int n = 0; n <= tiles.size(); n++) {
            int i = n < tiles.size() ? n : place[TILES];
            if (n == place[TILES]) continue;
            float left = leftOf(i, width) + Math.round(come * 260 * (i - position + 1.5f));
            if (left + BIG < 0 || left > width) continue;
            float chosen = close(i, position) * (1 - open), size = Math.round(mix(SMALL, BIG, chosen)), bar = Math.round(BAR * chosen);
            Tile tile = tiles.get(i);
            drawTile(canvas, tile, left, top, size, chosen);
            if (chosen > 0) drawBar(canvas, tile, left, top + size, size, bar, chosen);
            if (open > 0) {
                fill(fade(DARK_BLUE, DARKER * open));
                canvas.drawRect(left, top, left + size, top + size + bar, paint);
            }
            if (i != place[TILES] || line != TILES) continue;
            spot.set(left, top, left + size, top + size);
            float light = 0.9f + 0.1f * (float) Math.sin(now / 600.0);
            drawFrame(canvas, left, top, left + size, top + size + bar, chosen * light);
            if (options.carrying) drawCarried(canvas, left - 24, left + size + 24, top + size / 2);
        }
    }

    /** An arrow on both sides of the app that is moved to another place. */
    private void drawCarried(Canvas canvas, float left, float right, float y) {
        fill(BAR_COLOUR);
        canvas.drawCircle(left, y, 34, paint);
        canvas.drawCircle(right, y, 34, paint);
        stroke(LETTERS, 6);
        for (int side = -1; side <= 1; side += 2) {
            float x = side < 0 ? left : right;
            canvas.drawLine(x - side * 6, y - 14, x + side * 8, y, paint);
            canvas.drawLine(x + side * 8, y, x - side * 6, y + 14, paint);
        }
    }

    // Tiles are only at whole numbers, otherwise their edges flicker while they move

    private float leftOf(int tile, float width) {
        // How many places it is away from the chosen one, in between while moving
        float away = tile - placePosition[TILES] + shift(TILES, tile), left;
        if (away >= 1) left = NEXT_X + (away - 1) * GAP;
        else if (away <= -1) left = BEFORE_X + (away + 1) * GAP;
        else left = mix(BIG_X, away > 0 ? NEXT_X : BEFORE_X, Math.abs(away));
        // Under the icons all are small, and the row has no empty place at its ends
        float end = Math.min(ROW_X, width - ROW_X - tiles.size() * GAP);
        float first = Math.min(ROW_X, Math.max(BIG_X - placePosition[TILES] * GAP, end));
        return Math.round(mix(left, first + tile * GAP, open));
    }

    private void drawTile(Canvas canvas, Tile tile, float left, float top, float size, float chosen) {
        boolean store = tile.item.id.equals(Apps.STORE);
        if (tile.item.picture != null && !store) {
            drawApp(canvas, tile.item, left, top, size, size, 1);
        } else if (tile.under == FOLDER) {
            fill(Color.WHITE);
            drawInto(canvas, navy, left, top, left + size, top + size);
            // Three of the apps and the folder, all in the same size
            float edge = size * 0.027f, small = (size - 2 * edge) / 2, middle = left + edge + small;
            for (int i = 0; i < 3 && i < tile.items.size(); i++) {
                drawApp(canvas, tile.items.get(i), left + edge + i % 2 * small, top + edge + i / 2 * small, small, small, 1);
            }
            drawIcon(canvas, R.drawable.line_folder, middle + small / 2, top + edge + small * 1.5f, small * 0.72f, LETTERS);
        } else {
            boolean news = tile.under == NEWS;
            fill(Color.WHITE);
            drawInto(canvas, news ? glass : blue, left, top, left + size, top + size);
            stroke(shade(news ? 0x90B4CCFF : 0x305C94FF, 1 - chosen), 2);
            canvas.drawRect(left + 1, top + 1, left + size - 1, top + size - 1, paint);
            // The name is only in the small one, the big one has it beside it
            drawIcon(canvas, news ? R.drawable.line_news : store ? R.drawable.line_store : R.drawable.line_library, left + size / 2,
                    top + size * mix(0.42f, 0.5f, chosen), size * 0.5f, LETTERS);
            drawText(canvas, fit(SHORT_NAME, tile.item.name, 28, SMALL - 16), left + size / 2, top + size - 22, 28, normal,
                    fade(LETTERS, Math.max(0, 1 - 3 * chosen)), Paint.Align.CENTER);
        }
    }

    /** "Start" under an app, and an arrow under everything that has more below. */
    private void drawBar(Canvas canvas, Tile tile, float left, float top, float size, float high, float chosen) {
        fill(BAR_COLOUR);
        canvas.drawRect(left, top, left + size, top + high, paint);
        float seen = Math.max(0, chosen * 3 - 2), x = left + size / 2;
        if (tile.item.picture != null) {
            drawText(canvas, options.carrying ? move : start, x, top + high / 2 + 11, 33, normal, fade(LETTERS, seen), Paint.Align.CENTER);
        } else if (!tile.items.isEmpty()) {
            fill(fade(Color.WHITE, seen));
            drawInto(canvas, arrow, x - 14, top + high / 2 - 18, x + 14, top + high / 2 + 18);
        }
    }

    private void drawFrame(Canvas canvas, float left, float top, float right, float bottom, float seen) {
        if (seen <= 0) return;
        stroke(fade(FRAME, seen), 5.5f);
        canvas.drawRect(left - 4.5f, top - 4.5f, right + 4.5f, bottom + 4.5f, paint);
    }

    /** A picture in a tile, like drawPicture, but it can also come and go softly. A wide card needs no other colours. */
    private void drawApp(Canvas canvas, Apps.Item item, float left, float top, float wide, float high, float seen) {
        Bitmap picture = item.picture.bitmap;
        boolean banner = isBanner(picture), full = banner && wide > high * 1.3f;
        float pictureWide = banner ? wide : high * 0.62f, pictureHigh = pictureWide * picture.getHeight() / picture.getWidth();
        float x = left + (wide - pictureWide) / 2, y = top + (high - pictureHigh) / 2;
        fill(fade(Color.WHITE, seen));
        // Behind pictures with holes. A bit smaller, or else a light line is seen around it while it moves
        if (seen == 1) canvas.drawRect(left + 1, top + 1, left + wide - 1, top + high - 1, paint);
        if (!banner) drawInto(canvas, backOf(item), left, top, left + wide, top + high);
        drawInto(canvas, picture, x, y, x + pictureWide, y + pictureHigh);
        if (banner && !full) drawInto(canvas, backOf(item), left, top, left + wide, top + high);
    }

    // shortcut: an app that gets a new picture keeps the old colours until the menu starts again
    private Bitmap backOf(Apps.Item item) {
        Bitmap back = backs.get(item.id);
        if (back == null) backs.put(item.id, back = softColours(item.picture.bitmap, 1));
        return back;
    }

    /** The big thin name beside the chosen tile. It becomes the title when somebody goes into what is under it. */
    private void drawTitles(Canvas canvas, float width, float come) {
        float position = placePosition[TILES], room = width - NAME_X - 2 * SIDE;
        for (int i = (int) position; !ofWhole && i < tiles.size() && i <= position + 1; i++) {
            float seen = seen(i) * Math.max(0, 1 - 3 * open);
            if (seen == 0) continue;
            Tile tile = tiles.get(i);
            float beside = Math.max(NAME_X, leftOf(i, width) + mix(SMALL, BIG, close(i, position)) + 22);
            float x = mix(beside, SIDE_X, page) + come * 390, y = mix(NAME_Y - slide, TITLE_Y, page);
            drawText(canvas, fit(TITLE, tile.item.name, NAME_SIZE, room), x, y, NAME_SIZE, thin, fade(LETTERS, seen), Paint.Align.LEFT);
            drawText(canvas, tile.about, x + 3, y + KIND_Y - NAME_Y, KIND_SIZE, normal,
                    fade(SOFT_LETTERS, seen * Math.max(0, 1 - 3 * page)), Paint.Align.LEFT);
            if (i != place[TILES] || page > 0 || !canArrange()) continue;
            drawText(canvas, options.carrying ? carry : hold, width - SIDE, y + KIND_Y - NAME_Y, KIND_SIZE, normal, fade(SOFT_LETTERS, seen), Paint.Align.RIGHT);
        }
        if (page == 0) return;
        if (ofWhole) drawText(canvas, whole.item.name, SIDE_X, TITLE_Y, NAME_SIZE, thin, fade(LETTERS, page), Paint.Align.LEFT);
        fill(shade(PANEL_LINE, page));
        canvas.drawRect(SIDE_X, TITLE_LINE, width, TITLE_LINE + 2, paint);
    }

    // ---- What is under the row ----

    /** How many are beside each other. */
    private static int across(int under, float width) {
        return Math.max(1, Math.round((width - 2 * SIDE_X) / WISH[under]));
    }

    /** How high one of them is with the room under it. */
    private static float high(int under, float width) {
        float wide = (width - 2 * SIDE_X) / across(under, width) - BETWEEN[under];
        return HIGH[under] + (under == NEWS ? wide * 9 / 16 : under == FOLDER ? wide : 0);
    }

    private void drawUnder(Canvas canvas, float width, float come) {
        if (ofWhole) {
            // Not before the icons are gone
            if (page > 0.34f) drawContents(canvas, width, whole, UNDER_Y - UP + 300 * (1 - page), 1.5f * page - 0.5f);
            return;
        }
        float top = UNDER_Y + open * DOWN - page * UP - slide + come * 300, position = placePosition[TILES];
        if (top >= 1080) return;
        // The panel stays while somebody goes from one app to the next, only its texts change
        float panel = 0;
        for (int i = (int) position; i < tiles.size() && i <= position + 1; i++) {
            if (tiles.get(i).under == PANELS) panel += close(i, position);
        }
        if (panel > 0 && page == 0) drawPanelBack(canvas, width, top + 17, panel);
        for (int i = (int) position; i < tiles.size() && i <= position + 1; i++) {
            if (seen(i) > 0) drawContents(canvas, width, tiles.get(i), top, seen(i));
        }
    }

    /** @param top where it starts, before somebody has gone down in it */
    private void drawContents(Canvas canvas, float width, Tile tile, float top, float seen) {
        int under = tile.under, across = across(under, width), size = tile.items.size();
        float left = under == PANELS ? panelLeft() : SIDE_X, cell = (width - SIDE_X - left) / across;
        float wide = cell - BETWEEN[under], high = high(under, width);
        // It goes up so far that the chosen one is near the middle, but not further than the end
        float all = FIRST[under] + (size + across - 1) / across * high, room = END_Y - UNDER_Y + UP;
        top -= Math.max(0, Math.min(all - room, FIRST[under] + (row + 0.5f) * high - room / 2)) * page;
        canvas.save();
        // What goes up ends at the line under the title
        if (page > 0) canvas.clipRect(0, (TITLE_LINE + 2) * page, width, 1080);
        if (under == PANELS) drawPanel(canvas, width, tile, top + 17, seen);
        else if (size == 0) {
            drawText(canvas, under == NEWS ? noNews : noApps, SIDE_X, top + 40, 34,
                    normal, fade(SOFT_LETTERS, seen), Paint.Align.LEFT);
        }
        float first = top + FIRST[under];
        for (int i = Math.max(0, (int) (-first / high)) * across; i < size && first + i / across * high < 1080; i++) {
            float x = left + i % across * cell, y = first + i / across * high;
            float near = inside * close(i / across, row) * close(i % across, column);
            Apps.Item item = tile.items.get(i);
            if (under == NEWS) drawCard(canvas, item, newsLines.get(i), x, y, wide, high - BETWEEN[NEWS], seen);
            else if (under == LIBRARY) drawLine(canvas, item, x, y, wide, seen);
            else if (under == PANELS) drawTrophy(canvas, tile, i, x, y, wide, seen);
            else {
                drawApp(canvas, item, x, y, wide, wide, seen);
                drawNameUnder(canvas, width, item.name, x + wide / 2, y + wide + 48, near);
            }
            if (line == UNDER && i == place[UNDER]) spot.set(x, y, x + (under == LIBRARY ? high - 14 : wide), y + (under == FOLDER ? wide : high - 14));
        }
        if (inside > 0 && size > 0 && tile == source()) {
            float x = left + column * cell, y = first + row * high;
            drawFrame(canvas, x, y, x + wide, y + (under == FOLDER ? wide : high - 12), inside * seen);
        }
        canvas.restore();
    }

    /** A wide picture with two lines under it. */
    private void drawCard(Canvas canvas, Apps.Item item, String about, float x, float y, float wide, float high, float seen) {
        float picture = wide * 9 / 16;
        drawApp(canvas, item, x, y, wide, picture, seen);
        fill(shade(CARD, seen));
        canvas.drawRect(x, y + picture, x + wide, y + high, paint);
        drawText(canvas, fit(CARD_NAME, item.name, 34, wide - 32), x + 16, y + picture + 36, 34, normal, fade(LETTERS, seen), Paint.Align.LEFT);
        drawText(canvas, about, x + 16, y + picture + 70, 27, normal, fade(SOFT_LETTERS, seen), Paint.Align.LEFT);
    }

    /** A line of the library. */
    private void drawLine(Canvas canvas, Apps.Item item, float x, float y, float wide, float seen) {
        float high = HIGH[LIBRARY] - 12;
        fill(shade(LIST, seen));
        canvas.drawRect(x, y, x + wide, y + high, paint);
        drawApp(canvas, item, x, y, high, high, seen);
        drawText(canvas, fit(LINE_NAME, item.name, 36, wide - high - 210), x + high + 24, y + 44, 36, normal, fade(LETTERS, seen), Paint.Align.LEFT);
        drawText(canvas, kinds.get(item.id), x + high + 24, y + 79, 27, normal, fade(SOFT_LETTERS, seen), Paint.Align.LEFT);
        drawText(canvas, sizes.get(item.id), x + wide - 24, y + 60, 30, normal, fade(SOFT_LETTERS, seen), Paint.Align.RIGHT);
    }

    /** It stays on the screen, also under the first and the last one. x is the middle. */
    private void drawNameUnder(Canvas canvas, float width, String name, float x, float y, float seen) {
        if (seen == 0) return;
        String shown = fit(SHORT_NAME, name, 34, width - 2 * SIDE);
        text.setTypeface(normal);
        text.setTextSize(34);
        float half = text.measureText(shown) / 2;
        drawText(canvas, shown, Math.max(SIDE + half, Math.min(width - SIDE - half, x)), y, 34, normal, fade(LETTERS, seen), Paint.Align.CENTER);
    }

    // ---- The trophies ----

    private float panelLeft() {
        return ofWhole ? SIDE_X : mix(BIG_X, SIDE_X, page);
    }

    /** The dark glass: to the right edge and to the bottom of the screen, and like a card when somebody is inside. */
    private void drawPanelBack(Canvas canvas, float width, float top, float seen) {
        fill(shade(PANEL, seen));
        canvas.drawRect(panelLeft(), top, mix(width, width - SIDE_X, ofWhole ? 1 : page), page > 0 ? top + 395 : 1080, paint);
    }

    private void drawPanel(Canvas canvas, float width, Tile tile, float top, float seen) {
        Panel panel = panelOf(tile);
        float left = panelLeft(), right = mix(width, width - SIDE_X, ofWhole ? 1 : page);
        if (page > 0) drawPanelBack(canvas, width, top, seen);
        int bright = fade(LETTERS, seen), soft = fade(SOFT_LETTERS, seen);
        fill(shade(PANEL_LINE, seen));
        canvas.drawRect(left + 6, top + 68, right, top + 70, paint);
        canvas.drawRect(left + 6, top + 290, right, top + 292, paint);
        drawText(canvas, panel.title, left + 14, top + 47, 33, normal, bright, Paint.Align.LEFT);

        drawText(canvas, panel.progressName, left + 45, top + 122, 27, normal, bright, Paint.Align.LEFT);
        drawText(canvas, panel.percent, left + 572, top + 122, 27, normal, bright, Paint.Align.RIGHT);
        drawProgress(canvas, left + 45, top + 134, 527, panel.progress * seen, seen);
        // From platinum to bronze
        for (int i = 0; i < 4; i++) {
            float x = left + 82 + i * 142;
            fill(fade(Color.WHITE, seen));
            drawInto(canvas, cups[3 - i], x - 31, top + 176, x + 31, top + 238);
            drawText(canvas, panel.count[3 - i], x + 38, top + 238, 34, normal, bright, Paint.Align.LEFT);
        }
        if (panel.trophy != null) drawLatest(canvas, panel, left + 699, top, right, seen);

        float gap = (right - left - 90) / 4;
        for (int i = 0; i < panel.names.size(); i++) {
            drawText(canvas, panel.names.get(i), left + 45 + i * gap, top + 332, 26, normal, soft, Paint.Align.LEFT);
            drawText(canvas, panel.values.get(i), left + 45 + i * gap, top + 372, 33, normal, bright, Paint.Align.LEFT);
        }
    }

    private void drawLatest(Canvas canvas, Panel panel, float x, float top, float right, float seen) {
        drawText(canvas, panel.trophyName, x, top + 122, 27, normal, fade(LETTERS, seen), Paint.Align.LEFT);
        boolean earned = panel.trophy.earned > 0;
        drawTrophyPicture(canvas, panel.app, panel.trophies.indexOf(panel.trophy), x + 2, top + 138, 104, seen);
        stroke(fade(FRAME, seen), 3);
        canvas.drawRect(x + 2, top + 138, x + 106, top + 242, paint);
        fill(fade(Color.WHITE, seen * (earned ? 1 : 0.35f)));
        drawInto(canvas, cups[panel.trophy.grade], x + 124, top + 158, x + 172, top + 206);
        float room = right - x - 190 - 24;
        drawText(canvas, fit(SHORT_NAME, panel.trophy.name, 34, room), x + 186, top + 184, 34, normal, fade(LETTERS, seen), Paint.Align.LEFT);
        drawText(canvas, fit(LINE_NAME, panel.trophyLine, 27, room), x + 186, top + 222, 27, normal, fade(SOFT_LETTERS, seen), Paint.Align.LEFT);
    }

    /** The picture of the app, or an icon for the trophies of the whole TV. @param app can be null */
    private void drawTrophyPicture(Canvas canvas, Apps.Item app, int number, float x, float y, float size, float seen) {
        if (app != null) {
            drawApp(canvas, app, x, y, size, size, seen);
            return;
        }
        fill(fade(Color.WHITE, seen));
        drawInto(canvas, blue, x, y, x + size, y + size);
        drawIcon(canvas, TROPHY_ICONS[number], x + size / 2, y + size / 2, size * 0.66f, fade(LETTERS, seen));
    }

    /** One of the list: with its date, or with how far it is. */
    private void drawTrophy(Canvas canvas, Tile tile, int number, float x, float y, float wide, float seen) {
        Panel panel = panelOf(tile);
        Facts.Trophy trophy = panel.trophies.get(number);
        boolean earned = trophy.earned > 0;
        float high = HIGH[PANELS] - 12, dim = seen * (earned ? 1 : 0.35f);
        fill(shade(PANEL, seen));
        canvas.drawRect(x, y, x + wide, y + high, paint);
        drawTrophyPicture(canvas, tile == whole ? null : tile.item, number, x, y, high, seen);
        if (!earned) {
            fill(fade(DARK_BLUE, 0.72f * seen));
            canvas.drawRect(x, y, x + high, y + high, paint);
        }
        fill(fade(Color.WHITE, dim));
        drawInto(canvas, cups[trophy.grade], x + high + 20, y + 16, x + high + 68, y + 64);
        drawText(canvas, trophy.name, x + high + 90, y + 37, 34, normal, fade(LETTERS, seen * (earned ? 1 : 0.7f)), Paint.Align.LEFT);
        drawText(canvas, trophy.about, x + high + 90, y + 69, 26, normal, fade(SOFT_LETTERS, seen * (earned ? 1 : 0.8f)), Paint.Align.LEFT);
        drawText(canvas, panel.when[number], x + wide - 24, y + 50, 29, normal, fade(earned ? LETTERS : SOFT_LETTERS, seen), Paint.Align.RIGHT);
        if (!earned) drawProgress(canvas, x + wide - 300, y + 35, 190, trophy.progress, seen);
    }

    private void drawProgress(Canvas canvas, float x, float y, float wide, float progress, float seen) {
        stroke(fade(FRAME, 0.9f * seen), 2);
        canvas.drawRect(x, y, x + wide, y + 11, paint);
        fill(fade(Color.WHITE, seen));
        canvas.drawRect(x, y, x + wide * progress, y + 11, paint);
    }

    // ---- The icons ----

    /** Where an icon is while the row is chosen, as a part of the width. The others are only there when they are down. */
    private static float restOf(String id) {
        switch (id) {
            case NOTES: return 0.0625f;
            case PADS: return 0.387f;
            case USER: return 0.4625f;
            case TROPHIES: return 0.7125f;
            default: return -1;
        }
    }

    private void drawIcons(Canvas canvas, float width, float move, long now) {
        List<Apps.Item> top = lines.get(ICONS);
        float gap = Math.min(OPEN_GAP, (width - 2 * OPEN_X) / Math.max(1, top.size() - 1)), start = (width - gap * (top.size() - 1)) / 2;
        float y = mix(ICON_Y, OPEN_Y, open) + move, shown = Math.max(0, 1 - (ofWhole ? 3 : 6) * page);
        for (int i = 0; i < top.size(); i++) {
            Apps.Item item = top.get(i);
            float rest = restOf(item.id), near = close(i, placePosition[ICONS]) * open;
            float seen = shown * (rest < 0 ? open : 1) * mix(1, mix(0.72f, 1, near), open);
            if (seen == 0) continue;
            float x = mix(rest < 0 ? start + i * gap : rest * width, start + i * gap, open);
            float size = mix(ICON_SIZE, mix(OPEN_SIZE, CHOSEN_SIZE, near) * Math.min(1, gap / 115), open);
            drawOneIcon(canvas, item.id, x, y, size, seen);
            drawBadge(canvas, item.id, x, y - mix(BADGE_Y, 52, open), seen);
            if (rest >= 0 && open < 0.4f) drawBeside(canvas, item.id, width, x, y, seen * (1 - 2.5f * open), now);
            if (line == ICONS && i == place[ICONS]) spot.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2);
            // Not before the icons are down, and only one at a time
            drawNameUnder(canvas, width, item.name, x, OPEN_Y + 108, shown * Math.max(0, 2 * close(i, placePosition[ICONS]) - 1) * Math.max(0, 4 * open - 3));
        }
    }

    private void drawOneIcon(Canvas canvas, String id, float x, float y, float size, float seen) {
        if (id.equals(USER)) {
            float half = size * mix(0.51f, 0.42f, open);
            fill(fade(USER_BACK, seen));
            canvas.drawRect(x - half, y - half, x + half, y + half, paint);
            if (!drawFace(canvas, x, y, 2 * half, false, seen)) drawIcon(canvas, R.drawable.line_user, x, y + half * 0.14f, half * 1.6f, fade(USER_COLOUR, seen));
            return;
        }
        for (Object[] icon : ICON_ROW) {
            if (icon[0].equals(id)) drawIcon(canvas, (int) icon[1], x, y, size, fade(LETTERS, seen));
        }
    }

    /** A small number over an icon: what is new, and how full the battery of the remote control is. */
    private void drawBadge(Canvas canvas, String id, float x, float y, float seen) {
        String number = id.equals(NOTES) ? newsCount : id.equals(PADS) ? battery :id.equals(TROPHIES) ? freshCount : "";
        if (number.isEmpty()) return;
        fill(fade(DOT, seen));
        canvas.drawCircle(x - 14, y - 9, 6.5f, paint);
        drawText(canvas, number, x, y, 26, normal, fade(SOFT_LETTERS, seen), Paint.Align.LEFT);
    }

    /** The small texts that are only there while the row is chosen: the newest message, the user, and the level. */
    private void drawBeside(Canvas canvas, String id, float width, float x, float y, float seen, long now) {
        int letters = fade(LETTERS, seen);
        if (id.equals(NOTES) && !messages.isEmpty()) {
            float room = width * (restOf(PADS) - restOf(NOTES)) - 84, time = now % MESSAGE_TIME;
            float soft = Math.min(1, Math.min(time, MESSAGE_TIME - time) / MESSAGE_FADE);
            drawText(canvas, fit(TITLE, messages.get((int) (now / MESSAGE_TIME % messages.size())), SMALL_LETTERS, room), x + 40, y + 10,
                    SMALL_LETTERS, thin, fade(LETTERS, seen * soft), Paint.Align.LEFT);
        } else if (id.equals(USER)) {
            fill(fade(facts.online ? DOT : 0xFF8A94AA, seen));
            canvas.drawCircle(x - 44, y, 7.5f, paint);
            drawText(canvas, status, x + 36, y + 10, SMALL_LETTERS, thin, letters, Paint.Align.LEFT);
        } else if (id.equals(TROPHIES)) {
            drawIcon(canvas, R.drawable.line_star, x + 42, y, 30, fade(STAR, seen));
            drawText(canvas, level, x + 62, y + 10, SMALL_LETTERS, thin, letters, Paint.Align.LEFT);
        }
    }

    // ---- Coming, going and telling ----

    @Override
    float startTime() {
        return 1.2f;
    }

    /** A line of light opens in the dark, and the menu comes out of it. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        float time = 1 - left, light = (float) Math.sin(Math.PI * Math.min(1, time * 1.15f));
        fill(fade(Color.BLACK, Math.min(1, left * 1.7f)));
        canvas.drawRect(0, 0, width, 1080, paint);
        float wide = width * mix(0.15f, 1.1f, time), high = mix(20, 900, time * time * time);
        fill(fade(Color.WHITE, 0.85f * light));
        drawInto(canvas, shine, width / 2 - wide, 540 - high, width / 2 + wide, 540 + high);
        fill(fade(Color.WHITE, 0.9f * light * left));
        drawInto(canvas, shine, width / 2 - wide * 0.7f, 540 - 9, width / 2 + wide * 0.7f, 540 + 9);
    }

    /** The picture of the app comes nearer while everything else gets dark, and then it is dark too. */
    @Override
    void drawGone(Canvas canvas, float width, float gone) {
        super.drawGone(canvas, width, gone);
        if (lines.isEmpty() || chosen().picture == null) return;
        float near = gone * gone * (3 - 2 * gone), bigger = mix(1, Math.max(1.4f, 760 / Math.max(1, spot.height())), near);
        float wide = spot.width() * bigger, high = spot.height() * bigger;
        float x = mix(spot.centerX(), width / 2, near), y = mix(spot.centerY(), 540, near);
        if (line == TILES) drawTile(canvas, source(), x - wide / 2, y - high / 2, wide, 1);
        else drawApp(canvas, chosen(), x - wide / 2, y - high / 2, wide, high, 1);
        super.drawGone(canvas, width, Math.max(0, 2 * gone - 1));
    }

    /** At the top left, it comes from the edge. */
    @Override
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        float left = mix(-700, 48, seen), top = 48, right = left + 640, bottom = top + 124;
        fill(0xF20A1540);
        canvas.drawRect(left, top, right, bottom, paint);
        fill(Color.WHITE);
        drawInto(canvas, blue, left, top, left + 124, bottom);
        drawIcon(canvas, note.icon, left + 62, top + 62, 76, Color.WHITE);
        stroke(0x66C9D8FB, 2);
        canvas.drawRect(left, top, right, bottom, paint);
        text.setTypeface(normal);
        drawNoteText(canvas, note, left + 148, top + 54, 470, 34, LETTERS, SOFT_LETTERS);
    }

    // ---- Texts and soft pictures ----

    /** Cuts a name to its place once and keeps it. The letters are always the normal ones, or the thin ones of a title. */
    private String fit(int where, String words, float size, float wide) {
        String shown = cut.get(where).get(words);
        if (shown != null) return shown;
        text.setTypeface(size == NAME_SIZE ? thin : normal);
        text.setTextSize(size);
        shown = shorten(words, wide);
        cut.get(where).put(words, shown);
        return shown;
    }

    private void drawText(Canvas canvas, String words, float x, float y, float size, Typeface letters, int colour, Paint.Align align) {
        text.setTypeface(letters);
        text.setTextSize(size);
        text.setTextAlign(align);
        text.setColor(colour);
        canvas.drawText(words, x, y, text);
    }

    /** Like fade, for a colour that is a bit transparent itself. */
    private static int shade(int colour, float seen) {
        return fade(colour, seen * (colour >>> 24) / 255);
    }

    private static Bitmap drawShades(int[] colours) {
        Bitmap bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 64, 64, new LinearGradient(10, 0, 30, 64, colours[0], colours[1], Shader.TileMode.CLAMP), null);
        return bitmap;
    }

    private static Bitmap drawShine() {
        Bitmap bitmap = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 128, 128, new RadialGradient(64, 64, 64, new int[]{0xFFE4F1FF, 0xC04F9DFF, 0x481E62F0, 0},
                new float[]{0, 0.16f, 0.5f, 1}, Shader.TileMode.CLAMP), null);
        return bitmap;
    }

    private static Bitmap drawArrow() {
        Bitmap bitmap = Bitmap.createBitmap(56, 72, Bitmap.Config.ARGB_8888);
        Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setColor(Color.WHITE);
        Path path = new Path();
        path.moveTo(18, 0);
        path.lineTo(38, 0);
        path.lineTo(38, 24);
        path.lineTo(56, 24);
        path.lineTo(28, 72);
        path.lineTo(0, 24);
        path.lineTo(18, 24);
        path.close();
        new Canvas(bitmap).drawPath(path, pen);
        return bitmap;
    }

    /** The shape of the icon, but it shines like metal. */
    private static Bitmap drawCup(Bitmap shape, int[] metal) {
        Bitmap bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawBitmap(shape, null, new RectF(0, 0, 96, 96), new Paint(Paint.FILTER_BITMAP_FLAG));
        cover(canvas, 96, 96, new LinearGradient(16, 0, 80, 96, new int[]{metal[1], metal[0], metal[1], metal[2]},
                new float[]{0.1f, 0.35f, 0.6f, 1}, Shader.TileMode.CLAMP), PorterDuff.Mode.SRC_IN);
        return bitmap;
    }
}
