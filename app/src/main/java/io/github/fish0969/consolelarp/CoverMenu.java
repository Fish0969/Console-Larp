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

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A row of small tiles at the top. The first one shows cards that tell about this system, an app shows its big picture
 * and cards about itself, and the last one opens all apps. Behind everything is the living background of CoverArt.
 */
final class CoverMenu extends Menu {

    // Looks: change these freely
    private static final int WHITE = Color.WHITE, GREY = 0xFFB6BCCE, BUTTON_TEXT = 0xFF14161F;
    private static final int CARD = 0xE00E1220, CARD_CHOSEN = 0xF01B2238, EDGE = 0x1FFFFFFF, EMPTY_BAR = 0xFF3A4054;
    private static final int GREEN = 0xFF1FE08F, BAR_BLUE = 0xFF5AA9FF, BAR_PURPLE = 0xFF7A3CF0, PAGE_SHADE = 0xD6060A1E;
    private static final int USER_TOP = 0xFF7FA6E8, USER_BOTTOM = 0xFF2B4A9C;
    /** The colours of the trophies, from bronze to platinum. */
    private static final int[] GRADES = {0xFFD9875A, 0xFFC3CCDB, 0xFFF2C14E, 0xFF9FDDF5};
    private static final float WORD_X = 93, WORD_Y = 76, WORD_SIZE = 37, WORD_GAP = 82;
    private static final float TILE_X = 171, TILE_Y = 126, TILE_SIZE = 168;
    private static final float SMALL_X = 357, SMALL_SIZE = 105, SMALL_GAP = 114;
    private static final float NAME_Y = 274, NAME_SIZE = 34;
    private static final float TOP_Y = 64, TOP_GAP = 103, TOP_ICON = 35, USER_SIZE = 21;
    // The greeting, or the big name of an app with its kind and the button
    private static final float LEFT = 180, RIGHT = 90, HELLO_Y = 424, HELLO_SIZE = 66;
    private static final float KIND_Y = 478, BIG_Y = 578, BIG_SIZE = 104, LEAST_BIG_SIZE = 62, START_Y = 634, START_HIGH = 74;
    /** How much of the screen a big name may take. The picture of the app is right of it. */
    private static final float NAME_PART = 0.45f;
    // The cards: three on top of each other on the first page, one row for an app
    private static final float CARD_Y = 528, CARD_WIDE = 503, CARD_HIGH = 150, CARD_GAP = 26, CORNER = 18;
    private static final float APP_CARD_Y = 800, APP_CARD_WIDE = 356, APP_CARD_HIGH = 226;
    // The pages with all apps, with the trophies and with the settings
    private static final float TITLE_Y = 152, KINDS_Y = 236, GRID_Y = 296, GRID_SIZE = 180, GRID_GAP = 208, INFO_Y = 980;
    private static final float OPTIONS_WIDE = 520, OPTION_HIGH = 76, ORDER_HIGH = 78;
    private static final float LIST_Y = 218, LIST_WIDE = 480, LIST_HIGH = 108, CUP_HIGH = 124, CUP_GAP = 136;

    /** How many apps are in the first row, how many news there are, and how many seconds each one stays. */
    private static final int MOST_TILES = 12, MOST_NEWS = 5;
    private static final float NEWS_TIME = 7;

    /** The lines. HOME, GAMES and MEDIA are the rows of tiles, and only one of them is seen. */
    private static final int TOP = 0, HOME = 1, GAMES = 2, MEDIA = 3, CARDS = 4, KINDS = 5, GRID = 6, LIST = 7;
    /** What lies over the first page. */
    private static final int NONE = 0, LIBRARY = 1, TROPHIES = 2, SETTINGS = 3;
    /** The things that are no apps and no pages of Android. OWN is how all of them begin. */
    private static final String OWN = "own:", WELCOME = OWN + "welcome", ALL_APPS = OWN + "library", GEAR = OWN + "settings",
            CUPS = OWN + "trophies", LATEST = OWN + "latest", KIND = OWN + "kind-", CUPS_OF = OWN + "cups-";
    /** How a card looks. */
    private static final int WORDS = 0, NAME = 1, COUNTS = 2, STORAGE = 3, NEWS = 4, PAD = 5, APP_CUPS = 6, NUMBER = 7;

    /** One card: what it opens, and its texts, which are already cut to its width. */
    private static final class Card {
        final int look, icon;
        final Apps.Item item;
        final String title;
        String side = "", first = "", second = "";
        Bitmap picture;
        /** Left, top, right and bottom on the screen, before anything is scrolled. */
        float[] box;

        Card(int look, int icon, Apps.Item item, String title) {
            this.look = look;
            this.icon = icon;
            this.item = item;
            this.title = title;
        }
    }

    private final CoverArt art = new CoverArt();
    private final Typeface light, plain, bold;
    private final Map<String, Integer> icons;
    private final Bitmap frame = drawFrame(true), frameLight = drawFrame(false), shade = drawShade();
    private final Bitmap welcomeTile, libraryTile;
    private final String[] words;
    private final String libraryTitle, trophiesTitle, settingsTitle, enter;
    private final String hold = say(R.string.hold_ok), carry = say(R.string.carry), order = say(R.string.order);

    private final Map<String, Apps.Item> items = new HashMap<>();
    private final Map<Apps.Item, Bitmap> tiles = new HashMap<>();
    private final Map<Apps.Item, Apps.Column> kinds = new HashMap<>();
    /** All apps in the chosen order (the last opened first, if nobody changed it), and all settings pages. */
    private final List<Apps.Item> recent = new ArrayList<>(), pages = new ArrayList<>();
    private List<Facts.Trophy> earned = new ArrayList<>();
    /** How much all apps need together. */
    private long appBytes;

    /** The row that is seen, whether its word is chosen and not a tile, and the page that lies over it. */
    private int row = HOME, page = NONE;
    private boolean word;
    /** The line where a page was opened, and the page that is still seen while it closes. */
    private int from = HOME, pageDrawn;

    /** These follow softly: which row is seen, and how much a part of the screen is used, from 0 to 1. */
    private static final int ROW = 0, WORD = 1, TOPS = 2, TILES = 3, CARD_LINE = 4, PAGE = 5, CARD_SCROLL = 6, PAGE_SCROLL = 7, KIND_LINE = 8;
    private final float[] soft = {HOME, 0, 0, 1, 0, 0, 0, 0, 0};
    private float cardScroll, pageScroll;
    /** The light frame on its way to the chosen card, and to what is chosen on a page. */
    private final RectF cardFrame = new RectF(), pageFrame = new RectF();
    /** How much everything is seen that is drawn now. */
    private float see = 1;

    /** The cards of the chosen tile, and those that are still seen while the row moves. */
    private List<Card> cards = new ArrayList<>(), cardsSeen = cards;
    /** The tile that the background and the big name belong to. */
    private Apps.Item shown;
    private String shownName = "", shownKind = "", button = "";
    private float shownSize, bigSeen;
    /** The name beside the tile, cut to the screen, and whose it is. */
    private Apps.Item named;
    private String namedText;
    private int[] counts = new int[4];
    private final String[] countTexts = new String[4];
    private String level = "";
    private float nextLevel;

    private Bitmap newsPicture, newsBefore;
    private int newsPlace;
    private float newsTime, newsSeen = 1;

    /** What the right side of a page is about, and its texts. */
    private Apps.Item detail;
    private float detailSeen;
    private String detailName = "", detailFirst = "", detailSecond = "";
    private List<Facts.Trophy> cups = new ArrayList<>();
    private String[] cupNames = {}, cupAbouts = {}, cupDates = {}, listNames = {}, listCounts = {};
    private float[] listParts = {};
    private boolean listReady;

    /** The app that opens now: where it was, and its picture. */
    private final RectF start = new RectF();
    private Bitmap leaving, leavingColours;

    CoverMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        light = Typeface.createFromAsset(context.getAssets(), "selawik-light.ttf");
        plain = Typeface.createFromAsset(context.getAssets(), "selawik.ttf");
        bold = Typeface.createFromAsset(context.getAssets(), "selawik-semibold.ttf");
        words = new String[]{say(R.string.column_home), say(R.string.column_games), say(R.string.media)};
        libraryTitle = say(R.string.library);
        trophiesTitle = say(R.string.trophies);
        settingsTitle = say(R.string.column_settings);
        enter = say(R.string.enter);
        icons = loadPageIcons();
        for (Object[] button : TileMenu.BUTTONS) {
            icons.put((String) button[0], (Integer) button[1]);
            loadIcon((int) button[1]);
        }
        for (int icon : new int[]{R.drawable.line_trophy, R.drawable.line_crown, R.drawable.line_drive, R.drawable.line_news, R.drawable.line_offline,
                R.drawable.line_wired, R.drawable.line_gallery, R.drawable.line_clock, R.drawable.line_download,
                R.drawable.line_library}) loadIcon(icon);
        welcomeTile = drawOwnTile(-1);
        libraryTile = drawOwnTile(R.drawable.line_library);
    }

    private String say(int name, Object... parts) {
        return getContext().getString(name, parts);
    }

    // ---- What is where ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        List<List<Apps.Item>> before = lines;
        int[] placeBefore = place;
        int lineBefore = line;
        if (before.isEmpty()) {
            row = HOME;
            word = false;
        }
        sort(columns);
        List<List<Apps.Item>> loaded = new ArrayList<>();
        for (int i = 0; i <= LIST; i++) loaded.add(new ArrayList<>());
        loaded.get(HOME).add(own(WELCOME, R.string.welcome));
        setLines(loaded, HOME, null);
        // Every line stays where it was, also those that are not chosen
        for (int i = 0; i <= LIST; i++) {
            if (i == CARDS && lines.get(row).isEmpty()) row = HOME;
            lines.set(i, itemsOf(i));
            if (i >= before.size() || before.get(i).isEmpty()) continue;
            jump(i, find(i, before.get(i).get(placeBefore[i]).id, placeBefore[i]));
        }
        Apps.Item tileBefore = tile();
        line = row;
        for (int i = -1; i <= LIST && stayOn != null; i++) {
            // The line where it was comes first, because an app can be in many of them
            int index = i < 0 ? lineBefore : i, found = find(index, stayOn, before.isEmpty() ? 0 : placeBefore[index]);
            if (found < 0) continue;
            line = index;
            jump(index, found);
            break;
        }
        int pageBefore = page;
        page = line == KINDS || line == GRID ? LIBRARY : line != LIST ? NONE : page == TROPHIES ? TROPHIES : SETTINGS;
        if (pageBefore == NONE) from = isRow(line) ? line : row;
        if (page != NONE) pageDrawn = page;
        else soft[PAGE] = 0;
        linePosition = line;
        if (isRow(line)) row = line;
        else word = false;
        soft[ROW] = row;
        if (tile() != tileBefore) newCards();
        listReady = false;
        detail = null;
        // Nothing blinks when the same app is still chosen after coming back
        shown = shown != null && shown.id.equals(tile().id) ? tile() : null;
        if (shown != null) prepareBig();
        else bigSeen = 0; // the cards that are still seen belong to an app that is not shown any more
    }

    /** Puts the apps and the pages into the lists that the lines are made of. */
    private void sort(List<Apps.Column> columns) {
        items.clear();
        kinds.clear();
        recent.clear();
        pages.clear();
        appBytes = 0;
        // Videos first, because this is a TV
        List<Apps.Column> order = new ArrayList<>(columns);
        order.sort(Comparator.comparing(column -> column.kind != Apps.VIDEO));
        for (Apps.Column column : order) {
            for (Apps.Item item : column.items) {
                items.put(item.id, item);
                if (item.about != null) {
                    // The page with all settings is the first
                    pages.add(item.id.equals(Settings.ACTION_SETTINGS) ? 0 : pages.size(), item);
                    continue;
                }
                recent.add(item);
                appBytes += facts.app(item.id).size;
                kinds.put(item, column);
                tiles.computeIfAbsent(item, this::drawTile);
            }
        }
        tiles.keySet().retainAll(recent);
        recent.sort((a, b) -> facts.compare(a.id, a.name, b.id, b.name));
        earned = facts.earned();
        counts = Facts.count(earned);
        for (int i = 0; i < counts.length; i++) countTexts[i] = String.valueOf(counts[i]);
        level = say(R.string.level, Facts.level(Facts.points(earned)));
        nextLevel = Facts.toNextLevel(Facts.points(earned));
    }

    private List<Apps.Item> itemsOf(int index) {
        List<Apps.Item> list = new ArrayList<>();
        switch (index) {
            case TOP:
                if (items.containsKey(Settings.ACTION_WIFI_SETTINGS)) list.add(items.get(Settings.ACTION_WIFI_SETTINGS));
                if (!pages.isEmpty()) list.add(own(GEAR, R.string.column_settings));
                if (items.containsKey(Settings.ACTION_SYNC_SETTINGS)) list.add(items.get(Settings.ACTION_SYNC_SETTINGS));
                break;
            case HOME:
                list.add(own(WELCOME, R.string.welcome));
                list.addAll(recent.subList(0, Math.min(MOST_TILES, recent.size())));
                break;
            case GAMES:
                for (Apps.Item app : recent) if (kinds.get(app).kind == Apps.GAMES) list.add(app);
                break;
            case MEDIA:
                for (Apps.Item app : recent) {
                    int kind = kinds.get(app).kind;
                    if (kind == Apps.VIDEO || kind == Apps.MUSIC || kind == Apps.PHOTOS) list.add(app);
                }
                break;
            case CARDS:
                cards = cardsOf(tile());
                for (Card card : cards) list.add(card.item);
                break;
            case KINDS:
                list.add(own(KIND, R.string.all_kinds));
                for (int i = 0; i < Apps.NAMES.length; i++) {
                    for (Apps.Item app : recent) {
                        if (kinds.get(app).kind != i) continue;
                        list.add(own(KIND + i, Apps.NAMES[i]));
                        break;
                    }
                }
                break;
            case GRID:
                String kind = lines.get(KINDS).get(place[KINDS]).id;
                for (Apps.Item app : recent) if (kind.equals(KIND) || kind.equals(KIND + kinds.get(app).kind)) list.add(app);
                break;
            case LIST:
                if (page != TROPHIES) return new ArrayList<>(pages);
                list.add(own(CUPS_OF, R.string.whole_system));
                for (Apps.Item app : recent) {
                    Apps.Item item = new Apps.Item(CUPS_OF + app.id, app.name, "", new Intent(), app.picture);
                    tiles.put(item, tiles.get(app));
                    list.add(item);
                }
        }
        if (isRow(index) && !recent.isEmpty() && !list.isEmpty()) list.add(own(ALL_APPS, R.string.library));
        return list;
    }

    private Apps.Item own(String id, int name) {
        Apps.Item item = new Apps.Item(id, say(name), "", new Intent(), null);
        if (id.equals(WELCOME)) tiles.put(item, welcomeTile);
        if (id.equals(ALL_APPS)) tiles.put(item, libraryTile);
        return item;
    }

    /** @param where the place to look at first */
    private int find(int index, String id, int where) {
        List<Apps.Item> list = lines.get(index);
        if (where < list.size() && list.get(where).id.equals(id)) return where;
        for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(id)) return i;
        return -1;
    }

    private void jump(int index, int where) {
        placePosition[index] = place[index] = Math.max(0, where);
    }

    private static boolean isRow(int index) {
        return index >= HOME && index <= MEDIA;
    }

    /** The tile that is chosen in the row, also while something else is used. */
    private Apps.Item tile() {
        return lines.get(row).get(place[row]);
    }

    /** A settings page, or all settings when this TV does not have it. Null when it has none at all. */
    private Apps.Item page(String id) {
        return items.containsKey(id) ? items.get(id) : items.get(Settings.ACTION_SETTINGS);
    }

    // ---- The cards ----

    private List<Card> cardsOf(Apps.Item tile) {
        List<Card> all = new ArrayList<>();
        if (tile.id.equals(WELCOME)) addSystem(all);
        else if (!tile.id.equals(ALL_APPS)) addApp(all, tile);
        all.removeIf(card -> card.item == null);
        // The first page is filled column by column, and the news are two cards high
        float x = LEFT, y = tile.id.equals(WELCOME) ? CARD_Y : APP_CARD_Y;
        for (Card card : all) {
            float wide = card.look == NUMBER ? APP_CARD_WIDE : CARD_WIDE;
            float high = card.look == NEWS ? 2 * CARD_HIGH + CARD_GAP : y >= APP_CARD_Y && card.look >= APP_CUPS ? APP_CARD_HIGH : CARD_HIGH;
            if (y + high > 1050) {
                x += CARD_WIDE + CARD_GAP;
                y = CARD_Y;
            }
            card.box = new float[]{x, y, x + wide, y + high};
            if (card.look >= APP_CUPS) x += wide + CARD_GAP;
            else y += high + CARD_GAP;
        }
        return all;
    }

    private Card add(List<Card> all, int look, int icon, Apps.Item item, String title) {
        Card card = new Card(look, icon, item, title);
        all.add(card);
        return card;
    }

    /** Cuts the two texts of a card. The first one is a name, or the beginning of a sentence. */
    private void tell(Card card, String first, String second, float wide) {
        text.setTypeface(card.look == WORDS ? plain : bold);
        text.setTextSize(card.look == WORDS ? 28 : 34);
        card.first = shorten(first, wide);
        text.setTypeface(plain);
        text.setTextSize(card.look == WORDS ? 28 : 27);
        card.second = shorten(second, wide);
    }

    /** What the first page tells about this system. */
    private void addSystem(List<Card> all) {
        float wide = CARD_WIDE - 48;
        add(all, COUNTS, R.drawable.line_trophy, own(CUPS, R.string.trophies), say(R.string.trophies)).side = level;
        Card latest = add(all, earned.isEmpty() ? WORDS : NAME, R.drawable.line_crown, own(LATEST, R.string.latest_trophy), say(R.string.latest_trophy));
        if (earned.isEmpty()) split(latest, say(R.string.trophies_none), wide);
        else tell(latest, earned.get(0).name, ago(earned.get(0).earned), wide - 90);
        if (facts.space > 0) {
            Card storage = add(all, STORAGE, R.drawable.line_drive, page(Settings.ACTION_INTERNAL_STORAGE_SETTINGS), say(R.string.console_storage));
            tell(storage, "", say(R.string.free_space, Facts.size(facts.free), Facts.size(facts.space)), wide);
        }
        if (newsCount() > 0) {
            newsPlace %= newsCount();
            all.add(newsCard());
        }

        Card pad = add(all, PAD, R.drawable.line_remote, page(Settings.ACTION_BLUETOOTH_SETTINGS), "");
        tell(pad, facts.remote == null ? say(R.string.remote) : facts.remote,
                facts.battery < 0 ? say(R.string.connected) : say(R.string.battery, facts.battery), wide - 130);

        Apps.Item store = items.get(Apps.STORE), gallery = null;
        Card shop = add(all, NAME, R.drawable.line_store, store, say(R.string.store));
        if (store != null) {
            shop.picture = tiles.get(store);
            tell(shop, say(R.string.apps_installed, recent.size()),
                    facts.news.isEmpty() ? "" : say(R.string.updated) + ": " + ago(facts.news.get(0).when), wide - 130);
        }
        for (Apps.Item app : recent) if (gallery == null && kinds.get(app).kind == Apps.PHOTOS) gallery = app;
        Card photos = add(all, NAME, R.drawable.line_gallery, gallery, say(R.string.media_gallery));
        if (gallery != null) {
            photos.picture = tiles.get(gallery);
            tell(photos, gallery.name, say(R.string.last_opened) + ": " + ago(facts.app(gallery.id).last), wide - 130);
        }
        Card internet = add(all, NAME, network(), page(Settings.ACTION_WIFI_SETTINGS), say(R.string.internet));
        internet.side = facts.online ? say(R.string.connected) : "";
        tell(internet, say(facts.online ? facts.cable ? R.string.cable : R.string.wifi_short : R.string.offline), say(R.string.wifi_about), wide);
        for (String id : new String[]{Settings.ACTION_SYNC_SETTINGS, Settings.ACTION_DREAM_SETTINGS, Settings.ACTION_CAST_SETTINGS}) {
            Apps.Item item = items.get(id);
            Card card = add(all, WORDS, icons.get(id), item, item == null ? "" : item.name);
            if (item != null) split(card, item.about, wide);
        }
    }

    private int network() {
        return !facts.online ? R.drawable.line_offline : facts.cable ? R.drawable.line_wired : R.drawable.line_network;
    }

    /** Writes a sentence into two lines. */
    private void split(Card card, String sentence, float wide) {
        int end = endOfLine(sentence, wide, plain, 28);
        tell(card, sentence.substring(0, end), sentence.substring(end).trim(), wide);
    }

    /** How many letters fit into one line, without cutting a word. */
    private int endOfLine(String sentence, float wide, Typeface face, float size) {
        text.setTypeface(face);
        text.setTextSize(size);
        int end = sentence.length();
        while (text.measureText(sentence.substring(0, end)) > wide && sentence.lastIndexOf(' ', end - 1) > 0) end = sentence.lastIndexOf(' ', end - 1);
        return end;
    }

    /** What an app tells about itself. */
    private void addApp(List<Card> all, Apps.Item app) {
        Facts.App about = facts.app(app.id);
        float wide = CARD_WIDE - 48;
        if (!about.trophies.isEmpty()) {
            Card card = add(all, APP_CUPS, R.drawable.line_trophy, own(CUPS, R.string.trophies), say(R.string.trophies));
            int have = Facts.earned(about.trophies).size();
            card.side = say(R.string.place_of, have, about.trophies.size());
            Facts.Trophy next = next(about.trophies);
            tell(card, "", next == null ? about.trophies.get(have - 1).name : say(R.string.next_trophy, next.about), wide);
        }
        wide = APP_CARD_WIDE - 48;
        Card last = add(all, NUMBER, R.drawable.line_clock, app, say(R.string.last_opened));
        tell(last, ago(about.last), say(R.string.times_opened) + ": " + about.opened, wide);
        if (about.updated > 0) {
            Card fresh = add(all, NUMBER, R.drawable.line_download, items.containsKey(Apps.STORE) ? items.get(Apps.STORE) : app,
                    say(about.updated == about.installed ? R.string.installed : R.string.updated));
            tell(fresh, ago(about.updated), about.version.isEmpty() ? "" : say(R.string.version) + " " + about.version, wide);
        }
        if (about.size > 0) {
            Card size = add(all, NUMBER, R.drawable.line_drive, page(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS), say(R.string.size));
            tell(size, Facts.size(about.size), facts.space == 0 ? "" : say(R.string.free_space, Facts.size(facts.free), Facts.size(facts.space)), wide);
        }
    }

    /** The trophy that is the nearest, or null when all are there. */
    private static Facts.Trophy next(List<Facts.Trophy> trophies) {
        Facts.Trophy next = null;
        for (Facts.Trophy trophy : trophies) {
            if (trophy.earned == 0 && (next == null || trophy.progress > next.progress)) next = trophy;
        }
        return next;
    }

    // ---- The news, one after the other ----

    private int newsCount() {
        int count = 0;
        while (count < facts.news.size() && count < MOST_NEWS && items.containsKey(facts.news.get(count).id)) count++;
        return count;
    }

    private Card newsCard() {
        Facts.News news = facts.news.get(newsPlace);
        Apps.Item app = items.get(news.id);
        Card card = new Card(NEWS, R.drawable.line_news, app, say(R.string.news));
        tell(card, app.name, say(news.added ? R.string.installed : R.string.updated) + ": " + ago(news.when), CARD_WIDE - 56);
        newsPicture = drawNews(app.picture.bitmap);
        return card;
    }

    /** Goes to the next one after some seconds, but not while somebody looks at it. */
    private void stepNews(float seconds) {
        newsSeen = Math.min(1, newsSeen + seconds * 2);
        newsTime += seconds;
        if (newsTime < NEWS_TIME || cardsSeen != cards || newsCount() < 2) return;
        for (int i = 0; i < cards.size(); i++) {
            if (cards.get(i).look != NEWS || line == CARDS && place[CARDS] == i) continue;
            newsTime = newsSeen = 0;
            newsPlace = (newsPlace + 1) % newsCount();
            newsBefore = newsPicture;
            Card card = newsCard();
            card.box = cards.get(i).box;
            cards.set(i, card);
            lines.get(CARDS).set(i, card.item);
        }
    }

    // ---- Remote control ----

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        if (line == LIST) {
            choose(LIST, place[LIST] + y);
        } else if (line == GRID) {
            int all = lines.get(GRID).size(), wide = gridWide(), now = place[GRID];
            boolean inside = now % wide + x >= 0 && now % wide + x < wide && now / wide + y <= (all - 1) / wide;
            if (now + y * wide < 0) choose(KINDS, place[KINDS]);
            else if (inside) choose(GRID, now + x + y * wide);
        } else if (line == KINDS) {
            if (y > 0) choose(GRID, place[GRID]);
            else if (x != 0) chooseKind(place[KINDS] + x);
        } else if (line == CARDS) {
            List<float[]> boxes = new ArrayList<>();
            for (Card card : cards) boxes.add(card.box);
            int next = Motion.next(boxes, boxes.get(place[CARDS]), x, y);
            if (next >= 0) choose(CARDS, next);
            else if (y < 0) choose(row, place[row]);
        } else if (word) {
            int other = row + x;
            while (isRow(other) && lines.get(other).isEmpty()) other += x;
            if (y > 0) chooseWord(row, false);
            else if (x != 0 && isRow(other)) chooseWord(other, true);
            else if (x > 0) choose(TOP, 0);
        } else if (line == TOP) {
            if (y > 0) choose(row, place[row]);
            else if (x < 0 && place[TOP] == 0) chooseWord(row, true);
            else choose(TOP, place[TOP] + x);
        } else if (x != 0) {
            chooseTile(row, place[row] + x);
        } else if (y > 0) {
            choose(CARDS, place[CARDS]);
        } else {
            chooseWord(row, true);
        }
    }

    private void choose(int newLine, int newPlace) {
        if (lines.get(newLine).isEmpty()) return;
        newPlace = Math.max(0, Math.min(lines.get(newLine).size() - 1, newPlace));
        if (newLine == line && newPlace == place[line] && !word) return;
        line = newLine;
        place[line] = newPlace;
        word = false;
        changed();
    }

    private void chooseWord(int newRow, boolean newWord) {
        word = newWord;
        line = newRow;
        if (newRow != row) {
            row = newRow;
            newCards();
        }
        changed();
    }

    private void chooseTile(int newRow, int newPlace) {
        int before = place[newRow];
        choose(newRow, newPlace);
        if (place[newRow] != before) newCards();
    }

    /** Another tile has other cards. The old ones are still seen until the row stands still. */
    private void newCards() {
        lines.set(CARDS, itemsOf(CARDS));
        jump(CARDS, 0);
    }

    private void chooseKind(int newPlace) {
        int before = place[KINDS];
        choose(KINDS, newPlace);
        if (place[KINDS] == before) return;
        lines.set(GRID, itemsOf(GRID));
        jump(GRID, 0);
        detail = null;
    }

    private int gridWide() {
        return Math.max(1, (int) ((width() - LEFT - RIGHT + GRID_GAP - GRID_SIZE) / GRID_GAP));
    }

    @Override
    String spoken() {
        if (word) return words[row - HOME];
        if (line != CARDS) return super.spoken();
        Card card = cards.get(place[CARDS]);
        return card.title + " " + card.side + ", " + card.first + " " + card.second;
    }

    @Override
    void press() {
        if (lines.isEmpty() || word) return; // A word has nothing to open: its row is already there
        Apps.Item item = chosen();
        if (item.id.equals(WELCOME) || item.id.startsWith(KIND)) go(0, 1);
        else if (item.id.equals(ALL_APPS)) openPage(LIBRARY, "");
        else if (item.id.equals(GEAR)) openPage(SETTINGS, "");
        else if (item.id.equals(LATEST)) openPage(TROPHIES, CUPS_OF + ownerOf(earned.isEmpty() ? null : earned.get(0)));
        else if (item.id.equals(CUPS)) openPage(TROPHIES, CUPS_OF + (tile().id.equals(WELCOME) ? "" : tile().id));
        if (item.id.startsWith(OWN)) return;
        if (item.about == null) prepareLeaving(item);
        super.press();
    }

    // ---- The order of the apps ----

    @Override
    boolean canArrange() {
        return !lines.isEmpty() && !word && (isRow(line) || line == GRID) && isApp(chosen());
    }

    @Override
    boolean canCarry() {
        return isRow(line);
    }

    @Override
    List<Apps.Item> sortedApps() {
        return recent;
    }

    @Override
    void arranged(String stayOn) {
        Apps.Item before = tile();
        recent.sort((a, b) -> facts.compare(a.id, a.name, b.id, b.name));
        for (int index : new int[]{HOME, GAMES, MEDIA, GRID}) {
            String id = index == line ? stayOn : lines.get(index).isEmpty() ? "" : lines.get(index).get(place[index]).id;
            lines.set(index, itemsOf(index));
            jump(index, find(index, id, 0));
        }
        if (!tile().id.equals(before.id)) newCards();
        else if (shown == before) shown = tile();
        detail = null;
    }

    /** The id of the app that a trophy is from, or nothing when it is one of the whole system. */
    private String ownerOf(Facts.Trophy trophy) {
        for (Map.Entry<String, Facts.App> app : facts.apps.entrySet()) if (app.getValue().trophies.contains(trophy)) return app.getKey();
        return "";
    }

    private void openPage(int which, String id) {
        page = pageDrawn = which;
        from = line;
        jump(KINDS, 0);
        line = which == LIBRARY ? GRID : LIST;
        lines.set(line, itemsOf(line));
        jump(line, find(line, id, 0));
        listReady = false;
        detail = null;
        changed();
    }

    @Override
    boolean back() {
        if (page != NONE) {
            page = NONE;
            choose(lines.get(from).isEmpty() ? row : from, place[from]);
            return true;
        }
        if (line != CARDS) return false;
        choose(row, place[row]);
        return true;
    }

    // ---- Movement ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds) | art.animate(seconds);
        if (lines.isEmpty()) return moving;
        moving |= follow(ROW, row, seconds) | follow(WORD, word ? 1 : 0, seconds) | follow(TOPS, line == TOP ? 1 : 0, seconds)
                | follow(TILES, isRow(line) && !word ? 1 : 0, seconds) | follow(KIND_LINE, line == KINDS ? 1 : 0, seconds);
        moving |= moveCards(seconds) | movePage(seconds);

        // The background waits until the row stands nearly still, so that making it is never seen in the movement
        Apps.Item tile = tile();
        boolean still = Math.abs(placePosition[row] - place[row]) < 0.03f && Math.abs(soft[ROW] - row) < 0.03f;
        if (tile != shown) bigSeen = Math.max(0, bigSeen - seconds * 6);
        else if (started > 0.55f) bigSeen = Math.min(1, bigSeen + seconds * 1.8f);
        if (tile != shown && still && bigSeen == 0 && art.isReady()) {
            shown = tile;
            prepareBig();
            art.show(tile.picture == null ? null : CoverArt.lookOf(tile.picture.bitmap));
        }
        stepNews(seconds);
        return moving || tile != shown || bigSeen < 1 || newsSeen < 1;
    }

    private boolean follow(int which, float target, float seconds) {
        soft[which] = Motion.approach(soft[which], target, seconds);
        return soft[which] != target;
    }

    private boolean moveCards(float seconds) {
        boolean first = soft[CARD_LINE] == 0;
        float[] box = line == CARDS && cardsSeen == cards ? cards.get(place[CARDS]).box : null;
        // Only as far as it has to be, so that the chosen card is seen
        if (box != null) cardScroll = Math.max(box[2] - width() + RIGHT, Math.min(cardScroll, box[0] - LEFT));
        else if (line != CARDS && page == NONE) cardScroll = 0;
        boolean moving = follow(CARD_LINE, line == CARDS ? 1 : 0, seconds) | follow(CARD_SCROLL, cardScroll, seconds);
        return box != null && glide(cardFrame, box[0], box[1], box[2], box[3], first ? 1 : seconds) | moving;
    }

    private boolean movePage(float seconds) {
        boolean first = soft[PAGE] == 0;
        boolean moving = follow(PAGE, page == NONE ? 0 : 1, seconds);
        if (soft[PAGE] == 0 && page == NONE) return moving;
        if (first) seconds = 1;
        float left = LEFT, top = LIST_Y + place[LIST] * LIST_HIGH, wide = listWide(), high = LIST_HIGH - 8, end = 1050;
        if (pageDrawn == LIBRARY) {
            left += place[GRID] % gridWide() * GRID_GAP;
            top = GRID_Y + place[GRID] / gridWide() * GRID_GAP;
            wide = high = GRID_SIZE;
            end = INFO_Y - 70;
        }
        // The line before the chosen one is also seen
        float before = pageDrawn == LIBRARY ? GRID_Y : LIST_Y + (place[LIST] > 0 ? LIST_HIGH : 0);
        pageScroll = Math.max(0, Math.max(top + high - end, Math.min(first ? 0 : pageScroll, top - before)));
        Apps.Item now = lines.get(pageDrawn == LIBRARY ? GRID : LIST).get(place[pageDrawn == LIBRARY ? GRID : LIST]);
        if (!listReady) prepareList();
        if (now != detail) {
            detail = now;
            detailSeen = 0;
            prepareDetail();
        }
        detailSeen = Math.min(1, detailSeen + seconds * 5);
        return moving | follow(PAGE_SCROLL, pageScroll, seconds) | glide(pageFrame, left, top, left + wide, top + high, seconds) | detailSeen < 1;
    }

    /** Moves a frame a bit closer to what is chosen. */
    private static boolean glide(RectF box, float left, float top, float right, float bottom, float seconds) {
        box.set(Motion.approach(box.left, left, seconds), Motion.approach(box.top, top, seconds),
                Motion.approach(box.right, right, seconds), Motion.approach(box.bottom, bottom, seconds));
        return box.left != left || box.top != top || box.right != right || box.bottom != bottom;
    }

    // ---- Texts, made only when something else is chosen ----

    /** The big name of a tile, or the greeting. */
    private void prepareBig() {
        cardsSeen = cards;
        boolean welcome = shown.id.equals(WELCOME), library = shown.id.equals(ALL_APPS);
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String name = !welcome ? shown.name
                : say(hour >= 5 && hour < 12 ? R.string.good_morning : hour >= 12 && hour < 18 ? R.string.good_afternoon : R.string.good_evening);
        shownKind = welcome ? DateFormat.getDateInstance(DateFormat.FULL).format(new Date())
                : library ? say(R.string.apps_installed, recent.size()) : kinds.get(shown).name;
        button = library ? enter : say(R.string.start);
        text.setTypeface(bold);
        text.setTextSize(BIG_SIZE);
        float wide = width() * NAME_PART;
        shownSize = welcome ? HELLO_SIZE : Math.max(LEAST_BIG_SIZE, Math.min(1, wide / text.measureText(name)) * BIG_SIZE);
        text.setTextSize(shownSize);
        shownName = shorten(name, wide);
    }

    private float listWide() {
        return Math.min(LIST_WIDE, width() * 0.25f);
    }

    /** Where the right side of a page begins. */
    private float detailLeft() {
        return LEFT + listWide() + 40;
    }

    private void prepareList() {
        listReady = true;
        List<Apps.Item> list = lines.get(LIST);
        listNames = new String[list.size()];
        listCounts = new String[list.size()];
        listParts = new float[list.size()];
        text.setTypeface(plain);
        text.setTextSize(NAME_SIZE);
        for (int i = 0; i < listNames.length; i++) {
            listNames[i] = shorten(list.get(i).name, listWide() - 122);
            if (pageDrawn != TROPHIES) continue;
            List<Facts.Trophy> trophies = trophiesOf(list.get(i));
            int have = Facts.earned(trophies).size();
            listCounts[i] = say(R.string.place_of, have, trophies.size());
            listParts[i] = have / (float) Math.max(1, trophies.size());
        }
    }

    private List<Facts.Trophy> trophiesOf(Apps.Item item) {
        return item.id.equals(CUPS_OF) ? facts.trophies : facts.app(item.id.substring(CUPS_OF.length())).trophies;
    }

    private void prepareDetail() {
        if (pageDrawn == TROPHIES) {
            cups = trophiesOf(detail);
            cupNames = new String[cups.size()];
            cupAbouts = new String[cups.size()];
            cupDates = new String[cups.size()];
            float wide = (width() - RIGHT - detailLeft() - CARD_GAP) / 2 - 116;
            for (int i = 0; i < cupNames.length; i++) {
                Facts.Trophy cup = cups.get(i);
                cupDates[i] = cup.earned == 0 ? "" : ago(cup.earned);
                text.setTypeface(plain);
                text.setTextSize(26);
                cupAbouts[i] = shorten(cup.about, wide);
                text.setTypeface(bold);
                text.setTextSize(NAME_SIZE);
                cupNames[i] = shorten(cup.name, wide);
            }
            return;
        }
        float wide = pageDrawn == LIBRARY ? width() - LEFT - RIGHT : width() - RIGHT - detailLeft() - 100;
        text.setTypeface(bold);
        text.setTextSize(pageDrawn == LIBRARY ? 48 : 60);
        detailName = shorten(detail.name, wide);
        if (pageDrawn == LIBRARY) {
            Facts.App about = facts.app(detail.id);
            detailFirst = kinds.get(detail).name + "   |   " + say(R.string.last_opened) + ": " + ago(about.last)
                    + (about.size == 0 ? "" : "   |   " + Facts.size(about.size));
        } else {
            int end = endOfLine(detail.about, wide, plain, 36);
            detailFirst = detail.about.substring(0, end);
            detailSecond = shorten(detail.about.substring(end).trim(), wide);
        }
    }

    // ---- Drawing ----

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        float over = soft[PAGE], shine = 0.5f + 0.5f * (float) Math.sin(now / 900.0);
        art.draw(canvas, width, now, soft[CARD_LINE], LEFT + width * NAME_PART + 30, 1 - over);
        see = 1;
        if (over > 0) {
            fill(in(PAGE_SHADE, over));
            canvas.drawRect(0, 0, width, 1080, paint);
        }
        write(canvas, clock(), width - 85, WORD_Y, 38, light, WHITE, Paint.Align.RIGHT);
        if (lines.isEmpty()) return;

        // One goes before the other comes, so that no words lie on others
        if (over < 0.5f) {
            see = 1 - 2 * over;
            canvas.save();
            canvas.translate(0, -90 * over);
            drawTop(canvas, width, drawWords(canvas));
            for (int i = HOME; i <= MEDIA; i++) {
                float there = 2 * close(i, soft[ROW]) - 1;
                if (there > 0) drawRow(canvas, i, width, there, shine);
            }
            if (shown != null) drawBig(canvas);
            drawCards(canvas, width, shine);
            canvas.restore();
        }
        if (over > 0.5f) {
            see = 2 * over - 1;
            canvas.save();
            canvas.translate(0, 120 * (1 - over));
            if (pageDrawn == LIBRARY) drawLibrary(canvas, width, shine);
            else drawList(canvas, width, shine);
            canvas.restore();
        }
        see = options.seen;
        if (see > 0) drawOptions(canvas, width);
        see = 1;
    }

    /** A card beside the chosen app, with one line for everything that can be done. */
    private void drawOptions(Canvas canvas, float width) {
        fill(in(0x99000000, 1));
        canvas.drawRect(0, 0, width, 1080, paint);
        boolean grid = page == LIBRARY;
        float high = options.down(options.rows.size(), OPTION_HIGH, ORDER_HIGH) + 32;
        float left = grid ? pageFrame.right + 28 : TILE_X + TILE_SIZE + 28, top = grid ? pageFrame.top - soft[PAGE_SCROLL] : TILE_Y;
        if (left + OPTIONS_WIDE > width - 40) left = pageFrame.left - 28 - OPTIONS_WIDE;
        top = Math.min(top, 1040 - high);
        // The app itself stays bright
        fill(in(WHITE, 1));
        Bitmap tile = tiles.get(options.app);
        if (grid) drawInto(canvas, tile, pageFrame.left, pageFrame.top - soft[PAGE_SCROLL], pageFrame.right, pageFrame.bottom - soft[PAGE_SCROLL]);
        else drawInto(canvas, tile, TILE_X, TILE_Y, TILE_X + TILE_SIZE, TILE_Y + TILE_SIZE);
        left -= 40 * (1 - see);
        plate(canvas, left, top, left + OPTIONS_WIDE, top + high, 28, 0xFF20242F);
        float y = top + 16 + options.down(options.position, OPTION_HIGH, ORDER_HIGH);
        plate(canvas, left + 16, y, left + OPTIONS_WIDE - 16, y + OPTION_HIGH, 16, 0xFF3A4052);
        box.set(left + 21, y + 5, left + OPTIONS_WIDE - 21, y + OPTION_HIGH - 5);
        ring(canvas, box, 12, 1, 0);
        for (int i = 0; i < options.rows.size(); i++) {
            float middle = top + 16 + options.down(i, OPTION_HIGH, ORDER_HIGH) + OPTION_HIGH / 2;
            write(canvas, options.name(i), left + 48, middle + 12, 34, plain, WHITE);
            if (options.rows.get(i) == Options.LAST_OPENED) {
                fill(in(0x30FFFFFF, 1));
                canvas.drawRect(left + 32, middle - OPTION_HIGH / 2 - 72, left + OPTIONS_WIDE - 32, middle - OPTION_HIGH / 2 - 70, paint);
                write(canvas, order, left + 48, middle - OPTION_HIGH / 2 - 18, 27, plain, GREY);
            }
            if (!options.isMarked(i)) continue;
            stroke(in(WHITE, 1), 5);
            float x = left + OPTIONS_WIDE - 76;
            canvas.drawLine(x, middle + 1, x + 9, middle + 10, paint);
            canvas.drawLine(x + 9, middle + 10, x + 27, middle - 10, paint);
        }
    }

    /** A colour that is as clear as the part of the screen that is drawn now. */
    private int in(int colour, float alpha) {
        return colour & 0xFFFFFF | (int) ((colour >>> 24) * alpha * see) << 24;
    }

    private void write(Canvas canvas, String words, float x, float y, float size, Typeface face, int colour, Paint.Align align) {
        text.setTypeface(face);
        text.setTextSize(size);
        text.setTextAlign(align);
        text.setColor(in(colour, 1));
        canvas.drawText(words, x, y, text);
    }

    private void write(Canvas canvas, String words, float x, float y, float size, Typeface face, int colour) {
        write(canvas, words, x, y, size, face, colour, Paint.Align.LEFT);
    }

    private void plate(Canvas canvas, float left, float top, float right, float bottom, float corner, int colour) {
        fill(in(colour, 1));
        canvas.drawRoundRect(left, top, right, bottom, corner, corner, paint);
    }

    private void bar(Canvas canvas, float left, float top, float right, float high, float part, int colour) {
        plate(canvas, left, top, right, top + high, high / 2, EMPTY_BAR);
        if (part > 0) plate(canvas, left, top, left + Math.max(high, (right - left) * part), top + high, high / 2, colour);
    }

    /** The frame around what is chosen: a bright line, and a wide thin light that comes and goes. */
    private void ring(Canvas canvas, RectF around, float corner, float alpha, float shine) {
        if (alpha <= 0) return;
        stroke(in(0x38FFFFFF, alpha * (0.4f + 0.6f * shine)), 9);
        canvas.drawRoundRect(around.left - 9, around.top - 9, around.right + 9, around.bottom + 9, corner + 9, corner + 9, paint);
        stroke(in(0xF2FFFFFF, alpha), 3);
        canvas.drawRoundRect(around.left - 5, around.top - 5, around.right + 5, around.bottom + 5, corner + 5, corner + 5, paint);
    }

    /** @return where they end */
    private float drawWords(Canvas canvas) {
        float x = WORD_X;
        for (int i = HOME; i <= MEDIA; i++) {
            if (lines.get(i).isEmpty()) continue;
            String name = words[i - HOME];
            text.setTypeface(bold);
            text.setTextSize(WORD_SIZE);
            float wide = text.measureText(name), here = soft[WORD] * close(i, soft[ROW]);
            if (here > 0) {
                fill(in(0x2BFFFFFF, here));
                canvas.drawRoundRect(x - 26, 34, x + wide + 26, 94, 18, 18, paint);
                stroke(in(0xC0FFFFFF, here), 3);
                canvas.drawRoundRect(x - 26, 34, x + wide + 26, 94, 18, 18, paint);
            }
            write(canvas, name, x, WORD_Y, WORD_SIZE, i == row ? bold : light, i == row ? WHITE : 0xB8FFFFFF);
            x += wide + WORD_GAP;
        }
        return x;
    }

    /** The internet, the settings and the user at the top right. @param free where the words on the left end */
    private void drawTop(Canvas canvas, float width, float free) {
        List<Apps.Item> top = lines.get(TOP);
        float left = width - 340 - (top.size() - 1) * TOP_GAP;
        for (int i = 0; i < top.size(); i++) {
            Apps.Item item = top.get(i);
            float x = left + i * TOP_GAP, chosen = soft[TOPS] * close(i, placePosition[TOP]);
            if (chosen > 0) {
                fill(in(0x40FFFFFF, chosen));
                canvas.drawCircle(x, TOP_Y, 38, paint);
                stroke(in(0xD0FFFFFF, chosen), 3);
                canvas.drawCircle(x, TOP_Y, 38, paint);
            }
            if (item.id.equals(Settings.ACTION_SYNC_SETTINGS)) drawUser(canvas, x);
            else drawIcon(canvas, item.id.equals(GEAR) ? R.drawable.line_settings : network(), x, TOP_Y, TOP_ICON, in(WHITE, 1));
            // Left of the icons, because the row is right below them. Very narrow screens have no place for it
            text.setTypeface(light);
            text.setTextSize(NAME_SIZE);
            if (chosen > 0.5f && left - 62 - text.measureText(item.name) > free - 40) write(canvas, item.name, left - 62, WORD_Y, NAME_SIZE, light, fade(WHITE, 2 * chosen - 1), Paint.Align.RIGHT);
        }
    }

    private void drawUser(Canvas canvas, float x) {
        fill(in(USER_BOTTOM, 1));
        canvas.drawCircle(x, TOP_Y, USER_SIZE, paint);
        if (!drawFace(canvas, x, TOP_Y, 2 * USER_SIZE, true, Color.alpha(in(Color.WHITE, 1)) / 255f)) drawIcon(canvas, R.drawable.line_user, x, TOP_Y, 34, in(USER_TOP, 1));
        fill(in(0xFF101020, 1));
        canvas.drawCircle(x + 17, TOP_Y + 17, 9, paint);
        fill(in(facts.online ? GREEN : GREY, 1));
        canvas.drawCircle(x + 17, TOP_Y + 17, 6.5f, paint);
    }

    /** @param there less than 1 while another row comes or goes */
    private void drawRow(Canvas canvas, int index, float width, float there, float shine) {
        List<Apps.Item> row = lines.get(index);
        float position = placePosition[index], aside = (index - soft[ROW]) * 200;
        // The chosen one is the last, because the others go under it while it is moved to another place
        for (int n = Math.max(0, (int) position - 4); n <= row.size(); n++) {
            int i = n < row.size() ? n : place[index];
            if (n == place[index]) continue;
            float away = i - position + shift(index, i), chosen = close(i, position);
            // At the start they come in from the right, one after the other
            float come = started == 1 ? 1 : CoverArt.soft(started * 2.6f - 0.9f - 0.09f * Math.max(0, away));
            float x = (away <= 0 ? TILE_X + away * SMALL_GAP : away < 1 ? mix(TILE_X, SMALL_X, away) : SMALL_X + (away - 1) * SMALL_GAP)
                    + aside + 260 * (1 - come);
            if (x > width) continue;
            float size = mix(SMALL_SIZE, TILE_SIZE, chosen), y = TILE_Y, alpha = there * come;
            fill(in(WHITE, alpha));
            drawInto(canvas, tiles.get(row.get(i)), x, y, x + size, y + size);
            if (chosen > 0.5f) {
                // Only the bigger one of two neighbours has it while they change
                float edge = size * 0.06f, framed = alpha * (2 * chosen - 1) * mix(0.35f, 1, soft[TILES]);
                fill(in(WHITE, framed));
                drawInto(canvas, frame, x - edge, y - edge, x + size + edge, y + size + edge);
                fill(in(WHITE, framed * shine));
                drawInto(canvas, frameLight, x - edge, y - edge, x + size + edge, y + size + edge);
                if (options.carrying) drawCarried(canvas, x + size / 2, y + size / 2, size / 2 + 14);
            }
            // Only when it has nearly arrived, so that no name is ever under the next tile
            if (chosen > 0.8f) {
                if (named != row.get(i)) {
                    named = row.get(i);
                    text.setTypeface(light);
                    text.setTextSize(NAME_SIZE);
                    namedText = shorten(named.name, width - SMALL_X - 90);
                }
                write(canvas, namedText, x + size + SMALL_X - TILE_X - TILE_SIZE, NAME_Y, NAME_SIZE, light,
                        fade(WHITE, (chosen - 0.8f) / 0.2f * alpha));
            }
        }
    }

    /** An arrow on both sides of the app that is moved to another place. */
    private void drawCarried(Canvas canvas, float x, float y, float far) {
        for (int side = -1; side <= 1; side += 2) {
            float middle = x + side * far;
            fill(in(WHITE, 1));
            canvas.drawCircle(middle, y, 26, paint);
            stroke(in(BUTTON_TEXT, 1), 5);
            canvas.drawLine(middle - side * 5, y - 11, middle + side * 6, y, paint);
            canvas.drawLine(middle + side * 6, y, middle - side * 5, y + 11, paint);
        }
    }

    /** The greeting, or the name of the app like the title of a film with what OK does. */
    private void drawBig(Canvas canvas) {
        float seen = CoverArt.soft(bigSeen * 1.3f), x = LEFT - 40 * (1 - seen);
        if (seen == 0) return;
        if (shown.id.equals(WELCOME)) {
            write(canvas, shownName, x - 3, HELLO_Y, HELLO_SIZE, light, fade(WHITE, seen));
            write(canvas, shownKind, x, HELLO_Y + 50, NAME_SIZE, light, fade(WHITE, 0.8f * seen));
            return;
        }
        write(canvas, shownKind, x, KIND_Y, 36, plain, fade(WHITE, 0.85f * seen));
        write(canvas, shownName, x - 5, BIG_Y, shownSize, bold, fade(WHITE, seen));
        // Full while the tile is chosen, because then OK does it
        float full = soft[TILES];
        text.setTypeface(bold);
        text.setTextSize(34);
        float wide = text.measureText(button) + 124;
        plate(canvas, x, START_Y, x + wide, START_Y + START_HIGH, START_HIGH / 2, fade(WHITE, mix(0.16f, 0.96f, full) * seen));
        write(canvas, button, x + wide / 2, START_Y + START_HIGH / 2 + 12, 34, bold,
                fade(full > 0.5f ? BUTTON_TEXT : WHITE, seen), Paint.Align.CENTER);
        if (!isApp(shown)) return;
        // The three dots, and how to get to what is behind them
        float dots = x + wide + 24 + START_HIGH / 2, middle = START_Y + START_HIGH / 2;
        plate(canvas, dots - START_HIGH / 2, START_Y, dots + START_HIGH / 2, START_Y + START_HIGH, START_HIGH / 2, fade(WHITE, 0.16f * seen));
        fill(in(WHITE, seen));
        for (int i = -1; i <= 1; i++) canvas.drawCircle(dots + i * 15, middle, 4.5f, paint);
        write(canvas, options.carrying ? carry : hold, dots + START_HIGH / 2 + 24, middle + 10, 28, plain, fade(WHITE, 0.75f * full * seen));
    }

    // ---- Cards ----

    private void drawCards(Canvas canvas, float width, float shine) {
        float full = see;
        for (int i = 0; i < cardsSeen.size(); i++) {
            Card card = cardsSeen.get(i);
            // They rise one after the other
            float seen = CoverArt.soft(bigSeen * 1.9f - 0.07f * i);
            float left = card.box[0] - soft[CARD_SCROLL], right = left + card.box[2] - card.box[0], top = card.box[1] + 70 * (1 - seen);
            if (seen == 0 || right < 0 || left > width) continue;
            see = full * seen;
            drawCard(canvas, card, left, top, right, top + card.box[3] - card.box[1], line == CARDS && place[CARDS] == i);
        }
        see = full * CoverArt.soft(bigSeen);
        if (soft[CARD_LINE] == 0) return;
        canvas.save();
        canvas.translate(-soft[CARD_SCROLL], 0);
        ring(canvas, cardFrame, CORNER, soft[CARD_LINE], shine);
        canvas.restore();
    }

    private void drawCard(Canvas canvas, Card card, float left, float top, float right, float bottom, boolean chosen) {
        plate(canvas, left, top, right, bottom, CORNER, chosen ? CARD_CHOSEN : CARD);
        if (card.look == NEWS) drawNewsPictures(canvas, left, top, right, bottom);
        stroke(in(EDGE, 1), 1.5f);
        canvas.drawRoundRect(left + 0.75f, top + 0.75f, right - 0.75f, bottom - 0.75f, CORNER, CORNER, paint);
        if (card.look == PAD) {
            drawPad(canvas, card, left, top);
            return;
        }
        float x = left + 24, end = right - 24;
        drawIcon(canvas, card.icon, x + 17, top + 41, 34, in(WHITE, 1));
        write(canvas, card.title, x + 48, top + 52, 30, bold, WHITE);
        write(canvas, card.side, end, top + 52, 29, bold, WHITE, Paint.Align.RIGHT);
        switch (card.look) {
            case COUNTS:
                drawCounts(canvas, x, top + 95, 118);
                bar(canvas, x, top + 128, end, 6, nextLevel, WHITE);
                return;
            case STORAGE:
                write(canvas, card.second, x, top + 96, 28, plain, WHITE);
                drawStorage(canvas, x, top + 114, end);
                return;
            case APP_CUPS:
                drawAppCups(canvas, x, top + 112, end);
                write(canvas, card.second, x, top + 180, 27, plain, GREY);
                return;
            case NUMBER:
                write(canvas, card.first, x - 2, top + 132, 48, light, WHITE);
                write(canvas, card.second, x, top + 184, 27, plain, GREY);
                return;
            case NEWS:
                drawNewsDots(canvas, end, top + 41);
                write(canvas, card.first, x, bottom - 62, 34, bold, WHITE);
                write(canvas, card.second, x, bottom - 26, 27, plain, 0xFFD5D9E6);
                return;
            case NAME:
                boolean cup = card.item.id.equals(LATEST);
                if (cup) drawIcon(canvas, R.drawable.line_trophy, x + 34, top + 101, 58, in(GRADES[earned.get(0).grade], 1));
                if (cup) x += 88;
                if (card.picture != null) {
                    fill(in(WHITE, 1));
                    drawInto(canvas, card.picture, right - 132, top + 18, right - 18, top + 132);
                }
                write(canvas, card.first, x, top + 98, 34, bold, WHITE);
                write(canvas, card.second, x, top + 132, 27, plain, GREY);
                return;
            default:
                write(canvas, card.first, x, top + 95, 28, plain, GREY);
                write(canvas, card.second, x, top + 129, 28, plain, GREY);
        }
    }

    /** How many trophies there are, the best first. */
    private void drawCounts(Canvas canvas, float x, float y, float gap) {
        for (int i = 0; i < 4; i++) {
            int grade = Facts.PLATINUM - i;
            drawIcon(canvas, R.drawable.line_trophy, x + 17 + i * gap, y, 36, in(GRADES[grade], 1));
            write(canvas, countTexts[grade], x + 46 + i * gap, y + 11, 30, bold, WHITE);
        }
    }

    /** The five trophies of an app, and how far the next one is. */
    private void drawAppCups(Canvas canvas, float x, float y, float end) {
        List<Facts.Trophy> own = facts.app(shown.id).trophies;
        for (int i = 0; i < own.size(); i++) {
            Facts.Trophy trophy = own.get(i);
            float left = x + i * (end - x + 14) / own.size();
            drawIcon(canvas, R.drawable.line_trophy, left + 38, y - 4, 50, in(trophy.earned > 0 ? GRADES[trophy.grade] : 0x40FFFFFF, 1));
            bar(canvas, left, y + 30, left + 77, 5, trophy.progress, GRADES[trophy.grade]);
        }
    }

    /** What the apps need, what everything else needs, and what is free. */
    private void drawStorage(Canvas canvas, float x, float y, float end) {
        float used = 1 - facts.free / (float) facts.space, apps = Math.min(used, appBytes / (float) facts.space);
        bar(canvas, x, y, end, 13, used, BAR_PURPLE);
        if (apps > 0) plate(canvas, x, y, x + Math.max(13, (end - x) * apps), y + 13, 6.5f, BAR_BLUE);
    }

    /** The remote control in a green ring, which is as long as its battery is full. */
    private void drawPad(Canvas canvas, Card card, float left, float top) {
        float x = left + 80, y = top + 75;
        stroke(in(fade(GREEN, 0.25f), 1), 6);
        canvas.drawCircle(x, y, 53, paint);
        stroke(in(GREEN, 1), 6);
        canvas.drawArc(x - 53, y - 53, x + 53, y + 53, -90, facts.battery < 0 ? 360 : 3.6f * facts.battery, false, paint);
        drawIcon(canvas, card.icon, x, y, 66, in(WHITE, 1));
        write(canvas, card.first, left + 156, top + 70, 34, bold, WHITE);
        write(canvas, card.second, left + 156, top + 108, 27, plain, GREY);
    }

    private void drawNewsPictures(Canvas canvas, float left, float top, float right, float bottom) {
        fill(in(WHITE, 1));
        if (newsSeen < 1 && newsBefore != null) drawInto(canvas, newsBefore, left, top, right, bottom);
        fill(in(WHITE, newsBefore == null ? 1 : newsSeen));
        drawInto(canvas, newsPicture, left, top, right, bottom);
    }

    private void drawNewsDots(Canvas canvas, float end, float y) {
        int all = newsCount();
        for (int i = 0; i < all && all > 1; i++) {
            fill(in(i == newsPlace ? WHITE : 0x66FFFFFF, 1));
            canvas.drawCircle(end - 5 - (all - 1 - i) * 20, y, i == newsPlace ? 5.5f : 4, paint);
        }
    }

    // ---- Pages ----

    /** All apps, and the kinds to choose from. */
    private void drawLibrary(Canvas canvas, float width, float shine) {
        write(canvas, libraryTitle, LEFT - 3, TITLE_Y, 62, light, WHITE);
        List<Apps.Item> tabs = lines.get(KINDS), apps = lines.get(GRID);
        float x = LEFT;
        for (int i = 0; i < tabs.size(); i++) {
            boolean chosen = i == place[KINDS];
            text.setTypeface(bold);
            text.setTextSize(36);
            float wide = text.measureText(tabs.get(i).name);
            if (chosen) {
                plate(canvas, x, KINDS_Y + 14, x + wide, KINDS_Y + 18, 2, WHITE);
                box.set(x - 14, KINDS_Y - 40, x + wide + 14, KINDS_Y + 20);
                ring(canvas, box, 8, soft[KIND_LINE], shine);
            }
            write(canvas, tabs.get(i).name, x, KINDS_Y, 36, chosen ? bold : light, chosen ? WHITE : 0xB8FFFFFF);
            x += wide + 56;
        }
        float all = see;
        int wide = gridWide();
        for (int i = 0; i < apps.size(); i++) {
            float left = LEFT + i % wide * GRID_GAP, top = GRID_Y + i / wide * GRID_GAP - soft[PAGE_SCROLL];
            // They get thinner before they reach the names above and below
            float seen = Math.min(1, Math.min((top - GRID_Y + 60) / 50, (INFO_Y - 60 - top) / GRID_SIZE));
            if (seen <= 0) continue;
            fill(in(WHITE, seen));
            drawInto(canvas, tiles.get(apps.get(i)), left, top, left + GRID_SIZE, top + GRID_SIZE);
        }
        canvas.save();
        canvas.translate(0, -soft[PAGE_SCROLL]);
        ring(canvas, pageFrame, GRID_SIZE * 0.15f, 1 - soft[KIND_LINE], shine);
        canvas.restore();
        fill(in(WHITE, 1));
        drawInto(canvas, shade, 0, INFO_Y - 120, width, 1080);
        see = all * detailSeen;
        write(canvas, detailName, LEFT - 2, INFO_Y, 48, bold, WHITE);
        write(canvas, detailFirst, LEFT, INFO_Y + 46, 30, plain, GREY);
        see = all;
    }

    /** The settings, or whose trophies they are, on the left. More about the chosen one on the right. */
    private void drawList(Canvas canvas, float width, float shine) {
        boolean trophies = pageDrawn == TROPHIES;
        write(canvas, trophies ? trophiesTitle : settingsTitle, LEFT - 3, TITLE_Y, 62, light, WHITE);
        if (trophies) {
            float x = width - RIGHT - 4 * 112;
            drawCounts(canvas, x, TITLE_Y - 18, 116);
            write(canvas, level, x - 60, TITLE_Y - 10, NAME_SIZE, bold, WHITE, Paint.Align.RIGHT);
            bar(canvas, x - 260, TITLE_Y + 8, x - 60, 6, nextLevel, WHITE);
        }
        List<Apps.Item> list = lines.get(LIST);
        float all = see, wide = listWide();
        for (int i = 0; i < listNames.length; i++) {
            float top = LIST_Y + i * LIST_HIGH - soft[PAGE_SCROLL], y = top + (LIST_HIGH - 8) / 2;
            float seen = Math.min(1, Math.min((top - LIST_Y + 60) / 50, (1075 - top) / LIST_HIGH));
            if (seen <= 0) continue;
            see = all * seen;
            plate(canvas, LEFT, top, LEFT + wide, top + LIST_HIGH - 8, CORNER, i == place[LIST] ? 0x33FFFFFF : 0x12FFFFFF);
            Apps.Item item = list.get(i);
            float x = LEFT + 112;
            if (!trophies || item.picture == null) {
                drawIcon(canvas, trophies ? R.drawable.line_trophy : icons.get(item.id), LEFT + 58, y, 46, in(WHITE, 1));
            } else {
                fill(in(WHITE, 1));
                drawInto(canvas, tiles.get(item), LEFT + 20, top + 12, LEFT + 96, top + 88);
            }
            write(canvas, listNames[i], x, trophies ? top + 44 : y + 12, NAME_SIZE, plain, WHITE);
            if (!trophies) continue;
            write(canvas, listCounts[i], LEFT + wide - 22, top + 80, 26, plain, GREY, Paint.Align.RIGHT);
            bar(canvas, x, top + 68, LEFT + wide - 130, 6, listParts[i], WHITE);
        }
        see = all;
        canvas.save();
        canvas.translate(0, -soft[PAGE_SCROLL]);
        ring(canvas, pageFrame, CORNER, 1, shine);
        canvas.restore();
        see = all * detailSeen;
        if (trophies) drawCups(canvas, width);
        else drawSetting(canvas, width);
        see = all;
    }

    /** All trophies of one app or of the system: the icon in the colour of its grade, and how far it is. */
    private void drawCups(Canvas canvas, float width) {
        float first = detailLeft(), wide = (width - RIGHT - first - CARD_GAP) / 2;
        for (int i = 0; i < cupNames.length; i++) {
            Facts.Trophy cup = cups.get(i);
            float left = first + i % 2 * (wide + CARD_GAP), top = LIST_Y + i / 2 * CUP_GAP, right = left + wide;
            boolean there = cup.earned > 0;
            plate(canvas, left, top, right, top + CUP_HIGH, CORNER, there ? 0x26FFFFFF : 0x10FFFFFF);
            drawIcon(canvas, R.drawable.line_trophy, left + 50, top + CUP_HIGH / 2, 60, in(there ? GRADES[cup.grade] : fade(GRADES[cup.grade], 0.3f), 1));
            write(canvas, cupNames[i], left + 96, top + 43, NAME_SIZE, bold, there ? WHITE : GREY);
            write(canvas, cupAbouts[i], left + 96, top + 77, 26, plain, GREY);
            if (there) write(canvas, cupDates[i], left + 96, top + 109, 26, plain, GRADES[cup.grade]);
            else bar(canvas, left + 96, top + 98, right - 24, 6, cup.progress, GRADES[cup.grade]);
        }
    }

    private void drawSetting(Canvas canvas, float width) {
        if (detail == null) return;
        float left = detailLeft(), x = left + 60;
        plate(canvas, left, LIST_Y, width - RIGHT, LIST_Y + 540, CORNER, 0x12FFFFFF);
        plate(canvas, x, LIST_Y + 60, x + 150, LIST_Y + 210, 30, 0x24FFFFFF);
        drawIcon(canvas, icons.get(detail.id), x + 75, LIST_Y + 135, 84, in(WHITE, 1));
        write(canvas, detailName, x - 3, LIST_Y + 296, 60, bold, WHITE);
        write(canvas, detailFirst, x, LIST_Y + 354, 36, plain, GREY);
        write(canvas, detailSecond, x, LIST_Y + 400, 36, plain, GREY);
        text.setTypeface(bold);
        text.setTextSize(34);
        float wide = text.measureText(enter) + 124, top = LIST_Y + 430;
        plate(canvas, x, top, x + wide, top + START_HIGH, START_HIGH / 2, 0xF5FFFFFF);
        write(canvas, enter, x + wide / 2, top + START_HIGH / 2 + 12, 34, bold, BUTTON_TEXT, Paint.Align.CENTER);
    }

    // ---- Coming, going and telling ----

    @Override
    float startTime() {
        return 1.3f;
    }

    /** Out of the dark comes a line of light, and dots of light fly away from it to all sides. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        float way = 1 - left, x = width / 2, bright = (float) Math.sin(Math.PI * Math.min(1, way * 1.25f));
        fill(fade(0xFF02040E, CoverArt.soft(left * 1.9f - 0.35f)));
        canvas.drawRect(0, 0, width, 1080, paint);
        float wide = width * (0.15f + 0.75f * CoverArt.soft(way * 1.4f)), high = 40 + 420 * way * way;
        fill(fade(0xFF6E9BFF, 0.5f * bright));
        drawInto(canvas, art.glow, x - wide, 540 - high, x + wide, 540 + high);
        fill(fade(WHITE, 0.9f * bright));
        drawInto(canvas, art.glow, x - wide * 0.8f, 536 - high * 0.03f, x + wide * 0.8f, 544 + high * 0.03f);
        for (int i = 0; i < 36; i++) {
            double angle = i * 2.4;
            float far = (0.12f + i % 7 * 0.16f) * CoverArt.soft(way * 1.2f), size = (6 + i % 5 * 7) * (0.6f + way);
            float dotX = x + (float) Math.cos(angle) * far * width * 0.62f, dotY = 540 + (float) Math.sin(angle) * far * 560;
            fill(fade(i % 3 == 0 ? 0xFFFFD9A0 : i % 3 == 1 ? 0xFFBFD3FF : WHITE, 0.8f * bright));
            drawInto(canvas, art.glow, dotX - size, dotY - size, dotX + size, dotY + size);
        }
    }

    /** Remembers where the app was, because its picture grows from there. */
    private void prepareLeaving(Apps.Item item) {
        leaving = round(item.picture.bitmap, 14);
        leavingColours = round(Bitmap.createScaledBitmap(coloursOf(item.picture.bitmap), 320, 180, true), 26);
        if (line == GRID) {
            float left = LEFT + place[GRID] % gridWide() * GRID_GAP, top = GRID_Y + place[GRID] / gridWide() * GRID_GAP - soft[PAGE_SCROLL];
            start.set(left, top, left + GRID_SIZE, top + GRID_SIZE);
        } else if (line == CARDS) {
            float[] card = cards.get(place[CARDS]).box;
            start.set(card[0] - soft[CARD_SCROLL], card[1], card[2] - soft[CARD_SCROLL], card[3]);
        } else {
            start.set(TILE_X, TILE_Y, TILE_X + TILE_SIZE, TILE_Y + TILE_SIZE);
        }
    }

    /** The colours of the app grow over the screen, and its picture comes to the middle. */
    @Override
    void drawGone(Canvas canvas, float width, float gone) {
        if (leaving == null) {
            super.drawGone(canvas, width, gone);
            return;
        }
        float way = CoverArt.soft(gone);
        fill(fade(WHITE, Math.min(1, gone * 4)));
        // Its round corners end outside of the screen
        drawInto(canvas, leavingColours, mix(start.left, -80, way), mix(start.top, -80, way), mix(start.right, width + 80, way), mix(start.bottom, 1160, way));
        fill(fade(0xFF04060F, 0.72f * way * way));
        canvas.drawRect(0, 0, width, 1080, paint);
        float shape = leaving.getWidth() / (float) leaving.getHeight();
        float high = mix(Math.min(start.height(), start.width() / shape), 420, way), wide = high * shape;
        float x = mix(start.centerX(), width / 2, way), y = mix(start.centerY(), 540, way);
        fill(fade(WHITE, 0.22f * way));
        drawInto(canvas, art.glow, x - wide, y - high, x + wide, y + high);
        fill(fade(WHITE, Math.min(1, gone * 4)));
        drawInto(canvas, leaving, x - wide / 2, y - high / 2, x + wide / 2, y + high / 2);
    }

    /** A dark plate that slides in at the top right, with the icon in a round light. */
    @Override
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        boolean cup = note.icon == R.drawable.line_trophy;
        int colour = cup ? GRADES[Facts.GOLD] : BAR_BLUE;
        float left = width - 610 + 90 * (1 - seen), top = 40, high = 132;
        see = seen;
        plate(canvas, left, top, left + 570, top + high, 26, 0xFD141828);
        stroke(in(0x40FFFFFF, 1), 1.5f);
        canvas.drawRoundRect(left, top, left + 570, top + high, 26, 26, paint);
        fill(in(fade(colour, 0.5f), 1));
        drawInto(canvas, art.glow, left - 6, top - 6, left + 138, top + high + 6);
        drawIcon(canvas, note.icon, left + 66, top + 66, 66, in(colour, 1));
        text.setTypeface(plain);
        drawNoteText(canvas, note, left + 132, top + 58, 410, 36, fade(WHITE, seen), fade(0xFFC4CADA, seen));
        see = 1;
    }

    // ---- Small pictures, made once ----

    /** A tile with round corners. An icon lies on a dark tile, a wide picture is as wide as the tile. */
    private Bitmap drawTile(Apps.Item item) {
        int size = (int) TILE_SIZE;
        Bitmap square = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(square);
        Bitmap picture = item.picture.bitmap;
        if (isBanner(picture)) {
            drawPicture(canvas, picture, softColours(picture, 1), 0, 0, size, size, 1, 0.5f);
        } else {
            drawDark(canvas, size);
            fill(WHITE);
            float edge = size * 0.21f;
            drawInto(canvas, picture, edge, edge, size - edge, size - edge);
        }
        return round(square, size * 0.15f);
    }

    /** @param icon or -1 for the first tile: four small cards of different sizes, like on its page */
    private Bitmap drawOwnTile(int icon) {
        int size = (int) TILE_SIZE;
        Bitmap square = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(square);
        drawDark(canvas, size);
        if (icon >= 0) {
            drawIcon(canvas, icon, size / 2f, size / 2f, size * 0.48f, WHITE);
        } else {
            fill(WHITE);
            canvas.drawRoundRect(50, 50, 80, 72, 7, 7, paint);
            canvas.drawRoundRect(50, 80, 80, 118, 7, 7, paint);
            canvas.drawRoundRect(88, 50, 118, 88, 7, 7, paint);
            canvas.drawRoundRect(88, 96, 118, 118, 7, 7, paint);
        }
        return round(square, size * 0.15f);
    }

    private static void drawDark(Canvas canvas, int size) {
        cover(canvas, size, size, new LinearGradient(0, 0, size, size, 0xFF2A3350, 0xFF0B0E1C, Shader.TileMode.CLAMP), null);
    }

    /** The picture for the news, darker where the words are. */
    private Bitmap drawNews(Bitmap picture) {
        int wide = (int) CARD_WIDE, high = (int) (2 * CARD_HIGH + CARD_GAP);
        Bitmap card = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(card);
        drawPicture(canvas, picture, softColours(picture, wide / (float) high), 0, 0, wide, high, 0.5f, 0.46f);
        cover(canvas, wide, high, new LinearGradient(0, 0, 0, high, new int[]{0xC00A0E1C, 0x000A0E1C, 0x000A0E1C, 0xE60A0E1C, 0xFA0A0E1C},
                new float[]{0, 0.32f, 0.5f, 0.76f, 1}, Shader.TileMode.CLAMP), null);
        return round(card, CORNER);
    }

    private static Bitmap round(Bitmap picture, float corner) {
        Bitmap round = Bitmap.createBitmap(picture.getWidth(), picture.getHeight(), Bitmap.Config.ARGB_8888);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);
        cut.setShader(new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        new Canvas(round).drawRoundRect(0.5f, 0.5f, round.getWidth() - 0.5f, round.getHeight() - 0.5f, corner, corner, cut);
        round.setHasMipMap(true);
        return round;
    }

    /** The thin line around the chosen tile, brighter at one corner. Two of them make a light that wanders. */
    private static Bitmap drawFrame(boolean fromRight) {
        float size = TILE_SIZE * 1.12f, edge = TILE_SIZE * 0.06f - 4.5f;
        Bitmap bitmap = Bitmap.createBitmap(Math.round(size), Math.round(size), Bitmap.Config.ARGB_8888);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f);
        line.setShader(new LinearGradient(fromRight ? size : 0, 0, fromRight ? 0 : size, size,
                new int[]{0xD9FFFFFF, 0x66FFFFFF, 0x33FFFFFF}, null, Shader.TileMode.CLAMP));
        new Canvas(bitmap).drawRoundRect(edge, edge, size - edge, size - edge, TILE_SIZE * 0.17f, TILE_SIZE * 0.17f, line);
        return bitmap;
    }

    /** Makes the lower edge of a page dark, so that its words can be read. */
    private static Bitmap drawShade() {
        Bitmap bitmap = Bitmap.createBitmap(8, 64, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 8, 64, new LinearGradient(0, 0, 0, 64, new int[]{0x00050818, 0xB0050818, 0xF0050818},
                new float[]{0, 0.4f, 1}, Shader.TileMode.CLAMP), null);
        return bitmap;
    }
}
