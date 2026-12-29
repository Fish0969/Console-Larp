package io.github.fish0969.consolelarp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.format.DateFormat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The second style: a light or black screen with a row of square apps, the ones that were opened last, and round buttons
 * for the settings under it. A page with all apps is behind the button at the end of the row, and the one of the user
 * is behind the picture at the top left.
 */
final class TileMenu extends Menu {

    // Looks: change these freely. The light screen first, then the black one
    private static final int[] BACKGROUND = {0xFFECEDEF, 0xFF2D2D2D};
    private static final int[] EMPTY = {0xFFEFF0F2, 0xFF323232}, EMPTY_EDGE = {0xFFF8F9F9, 0xFF3E3E3E};
    private static final int[] LETTERS = {0xFF2D2D2D, Color.WHITE}, DIVIDER = {0xFF8E8F91, 0xFFB4B4B4};
    private static final int[] NAME = {0xFF27B6C0, 0xFF2BBCF5};
    private static final int[] RING = {0xFF2FBAC2, 0xFF4FC4DC}, RING_LIGHT = {0xFF6CEDEB, 0xFF96E9F2};
    private static final int USER_COLOUR = 0xFF4F8FD0, GREY = 0xFF6E7171, BLACK_CIRCLE = 0xFF4F4F4F, BLACK_GREY = 0xFFEBEBEB;
    private static final float TILE_X = 161, TILE_Y = 291, TILE_SIZE = 384, TILE_GAP = 405;
    private static final float BUTTON_Y = 816, BUTTON_GAP = 135, BUTTON_SIZE = 53, CHOSEN_BUTTON_SIZE = 60;
    private static final float USER_X = 136, USER_Y = 98, USER_SIZE = 43;
    /** How many apps are in the row, and how big the round button after them is. */
    private static final int MOST_TILES = 12;
    private static final float ALL_SIZE = 104;
    // The two pages: their edge, the line under their title, and the colours of lines and small words
    private static final float EDGE = 120, HEAD_Y = 140, FOOT_Y = 970;
    private static final int[] SOFT_LINE = {0xFFCFD1D3, 0xFF4A4A4A}, SMALL_LETTERS = {0xFF77797C, 0xFFA8AAAC}, PAPER = {Color.WHITE, 0xFF464646};
    // All apps: how big a tile is, from one to the next, and where the first row is
    private static final float GRID_SIZE = 246, GRID_STEP = 268, GRID_Y = 236;
    // The page of the user: the list at the left, the first app that is used a lot, and how high its row is
    private static final float SIDE_WIDE = 440, SIDE_Y = 220, SIDE_ROW = 92, USED_X = 640, USED_Y = 478, USED_ROW = 118, USED_SIZE = 92;
    private static final int MOST_USED = 20;
    /** In seconds, how long a page needs to come. */
    private static final float PAGE_TIME = 0.22f;

    /**
     * The round ones: the id from Apps, icon, colour of the circle, and of the icon on the light and on the black screen. The first is at the top left.
     * Other styles with small buttons take the ids and the icons from here.
     */
    static final Object[][] BUTTONS = {
            {Settings.ACTION_SYNC_SETTINGS, R.drawable.line_user, USER_COLOUR, Color.WHITE, Color.WHITE},
            {Settings.ACTION_WIFI_SETTINGS, R.drawable.line_network, 0xFFE71A26, Color.WHITE, Color.WHITE},
            {Settings.ACTION_DEVICE_INFO_SETTINGS, R.drawable.line_about, Color.WHITE, 0xFF55AF3C, 0xFF6CC94E},
            {Apps.STORE, R.drawable.line_store, Color.WHITE, 0xFFE34A3C, 0xFFFF6048},
            {Settings.ACTION_SOUND_SETTINGS, R.drawable.line_sound, Color.WHITE, 0xFFF09A1A, 0xFFFFBB1C},
            {Settings.ACTION_DREAM_SETTINGS, R.drawable.line_dream, Color.WHITE, 0xFF3C69B0, 0xFF45A5F5},
            {Settings.ACTION_CAST_SETTINGS, R.drawable.line_cast, Color.WHITE, 0xFF2CB0BC, 0xFF35CBD8},
            {Settings.ACTION_BLUETOOTH_SETTINGS, R.drawable.line_controller, Color.WHITE, GREY, BLACK_GREY},
            {Settings.ACTION_INTERNAL_STORAGE_SETTINGS, R.drawable.line_storage, Color.WHITE, GREY, BLACK_GREY},
            {Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS, R.drawable.line_apps, Color.WHITE, GREY, BLACK_GREY},
            {Settings.ACTION_DATE_SETTINGS, R.drawable.line_date, Color.WHITE, GREY, BLACK_GREY},
            {Settings.ACTION_SETTINGS, R.drawable.line_settings, Color.WHITE, GREY, BLACK_GREY},
            {Apps.STYLE, R.drawable.line_style, Color.WHITE, GREY, BLACK_GREY},
    };

    /** The rows from top to bottom. */
    private static final int USER = 0, TILES = 1, ROUND = 2;
    /** Our own buttons, which open the two pages, and the one for the page that is already open. */
    private static final String PLAYER = "own:user", ALL = "own:all", PROFILE = "own:profile";

    /** 0 is light, 1 is black. */
    private final int theme;
    private final Map<String, Object[]> looks = new HashMap<>();
    private final Map<Apps.Item, Bitmap> backs = new HashMap<>();

    /** The first tile on the screen, and where the drawing is on its way there. */
    private int first;
    private float scroll;

    /** Which page is open: the menu itself, all apps, or the user. How far it has come, from 0 to 1. */
    private String page = "";
    private float seen = 1;
    private final List<List<Apps.Item>> home = new ArrayList<>(), profile = new ArrayList<>();
    private final List<Apps.Item> all = new ArrayList<>();
    /** The words of the pages. */
    private String count = "", played = "";
    private final List<String> times = new ArrayList<>(), lasts = new ArrayList<>();
    /** Where the frame is on the page with all apps, in rows and columns, and the first row that is seen. */
    private float gridX, gridY;
    private int firstRow;
    private float rowScroll;
    /** The tile hops when it is opened, the frame gets smaller around a new one, and is pushed where the row ends. */
    private float hop, settle, pushX, pushY;
    /** How full the battery of a controller is, or -1. */
    private int battery;
    private String batteryText = "";

    private String[] clock = {};
    private int network = R.drawable.line_offline;

    TileMenu(Context context, Consumer<Apps.Item> open, Runnable moved, int theme) {
        super(context, open, moved);
        this.theme = theme;
        for (Object[] button : BUTTONS) {
            looks.put((String) button[0], button);
            loadIcon((int) button[1]);
        }
        looks.put(PLAYER, BUTTONS[0]);
        looks.put(ALL, new Object[]{ALL, R.drawable.line_apps, Color.WHITE, GREY, BLACK_GREY});
        loadIcon(R.drawable.line_wired);
        loadIcon(R.drawable.line_offline);
    }

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        Map<String, Apps.Item> pages = new HashMap<>();
        for (Apps.Column column : columns) {
            for (Apps.Item item : column.items) if (looks.containsKey(item.id)) pages.put(item.id, item);
        }
        // The other settings pages are all behind the button of the TV settings
        List<Apps.Item> round = new ArrayList<>(), accounts = new ArrayList<>();
        for (Object[] button : BUTTONS) {
            Apps.Item item = pages.get((String) button[0]);
            if (item != null) (button == BUTTONS[0] ? accounts : round).add(item);
        }

        List<Apps.Item> recent = ScoreMenu.recent(columns, facts), tiles = new ArrayList<>(recent);
        if (recent.isEmpty() && round.isEmpty()) {
            lines = Collections.emptyList();
            return;
        }
        backs.clear();
        for (Apps.Item item : recent) backs.put(item, softColours(item.picture.bitmap, 1));
        if (tiles.size() > MOST_TILES) tiles.subList(MOST_TILES, tiles.size()).clear();
        if (!tiles.isEmpty()) tiles.add(own(ALL, R.string.all_software));
        home.clear();
        home.add(Collections.singletonList(own(PLAYER, R.string.player)));
        home.add(tiles);
        home.add(round);

        // By name, because the row already has the ones that were opened last
        all.clear();
        all.addAll(recent);
        all.sort(Comparator.comparing(item -> item.name.toLowerCase(Locale.ROOT)));
        count = all.size() == 1 ? getContext().getString(R.string.item_one) : getContext().getString(R.string.items, all.size());

        accounts.add(0, own(PROFILE, R.string.profile));
        profile.clear();
        profile.add(accounts);
        profile.add(mostUsed(recent));

        battery = -1;
        for (Facts.Controller controller : facts.controllers) if (battery < 0) battery = controller.battery;
        batteryText = battery + "%";
        show(page.equals(ALL) && all.isEmpty() ? "" : page, stayOn);
    }

    private Apps.Item own(String id, int name) {
        return new Apps.Item(id, getContext().getString(name), "", new Intent(), null);
    }

    /** Also writes the words for the page of the user. */
    private List<Apps.Item> mostUsed(List<Apps.Item> apps) {
        List<Apps.Item> used = new ArrayList<>(apps);
        used.removeIf(item -> facts.app(item.id).opened == 0);
        used.sort((a, b) -> facts.app(b.id).opened - facts.app(a.id).opened);
        if (used.size() > MOST_USED) used.subList(MOST_USED, used.size()).clear();
        times.clear();
        lasts.clear();
        for (Apps.Item item : used) {
            times.add(times(facts.app(item.id).opened));
            lasts.add(ago(facts.app(item.id).last));
        }
        played = facts.opened == 0 ? "" : facts.days < 2 ? times(facts.opened)
                : getContext().getString(R.string.opened_on_days, facts.opened, facts.days);
        return used;
    }

    private String times(int opened) {
        return opened == 1 ? getContext().getString(R.string.opened_once) : getContext().getString(R.string.opened_times, opened);
    }

    /** Puts one of the pages on the screen. */
    private void show(String page, String stayOn) {
        if (!page.equals(this.page)) seen = 0;
        this.page = page;
        if (page.equals(ALL)) {
            setLines(Collections.singletonList(all), 0, stayOn);
            firstRow = Motion.firstSeen(firstRow, place[0] / across(), 2);
            rowScroll = firstRow;
            gridX = place[0] % across();
            gridY = place[0] / across();
        } else if (page.equals(PROFILE)) {
            setLines(profile, 0, stayOn);
            firstRow = Motion.firstSeen(firstRow, place[1], usedSeen());
            rowScroll = firstRow;
        } else {
            setLines(home, TILES, stayOn);
            first = firstTile();
            scroll = first;
        }
    }

    @Override
    void go(int x, int y) {
        String before = chosenId();
        if (page.equals(ALL)) moveGrid(x, y);
        else if (page.equals(PROFILE)) move(x, y);
        else move(y, x);
        if (lines.isEmpty()) return;
        if (before.equals(chosenId())) {
            pushX = 14 * x;
            pushY = 14 * y;
        } else {
            settle = 1;
        }
    }

    private void moveGrid(int x, int y) {
        int across = across(), from = place[0], to = from + x + y * across, last = all.size() - 1;
        if (x != 0 && (to < 0 || to / across != from / across)) return;
        // Down from above the empty end of the last row goes to its last tile
        if (y > 0 && to > last && last / across > from / across) to = last;
        if (to >= 0 && to <= last) move(0, to - from);
    }

    @Override
    void press() {
        if (lines.isEmpty()) return;
        hop = 1;
        switch (chosenId()) {
            case PLAYER: open(PROFILE); break;
            case ALL: open(ALL); break;
            case PROFILE: go(1, 0); break;
            default: super.press();
        }
    }

    private void open(String page) {
        firstRow = 0;
        show(page, null);
        changed();
    }

    @Override
    boolean back() {
        if (page.isEmpty()) return false;
        show("", page.equals(ALL) ? ALL : PLAYER);
        return true;
    }

    /** How many tiles are beside each other on the page with all apps. */
    private int across() {
        return Math.max(3, (int) ((width() - 2 * EDGE + GRID_STEP - GRID_SIZE) / GRID_STEP));
    }

    private static int usedSeen() {
        return (int) ((FOOT_Y - USED_Y) / USED_ROW);
    }

    private int firstTile() {
        return Motion.firstSeen(first, place[TILES], tilesSeen());
    }

    private int tilesSeen() {
        return (int) ((width() - TILE_X - TILE_SIZE) / TILE_GAP) + 1;
    }

    // ---- Drawing ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        if (lines.isEmpty()) return moving;
        seen = Math.min(1, seen + seconds / PAGE_TIME);
        hop = Math.max(0, hop - seconds / 0.25f);
        settle = Motion.approach(settle, 0, seconds);
        pushX = Motion.approach(pushX, 0, seconds);
        pushY = Motion.approach(pushY, 0, seconds);
        moving |= seen < 1 || hop > 0 || settle != 0 || pushX != 0 || pushY != 0;
        if (page.isEmpty()) {
            first = firstTile();
            scroll = Motion.approach(scroll, first, seconds);
            return moving || scroll != first;
        }
        boolean grid = page.equals(ALL);
        int row = place[0] / across(), column = place[0] % across();
        gridX = Motion.approach(gridX, column, 2 * seconds);
        gridY = Motion.approach(gridY, row, 2 * seconds);
        firstRow = grid ? Motion.firstSeen(firstRow, row, 2) : Motion.firstSeen(firstRow, place[1], usedSeen());
        rowScroll = Motion.approach(rowScroll, firstRow, seconds);
        return moving || rowScroll != firstRow || grid && (gridX != column || gridY != row);
    }

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        canvas.drawColor(BACKGROUND[theme]);
        if (lines.isEmpty()) return;
        float light = 0.5f + 0.5f * (float) Math.sin(now / 250.0);
        if (page.isEmpty()) {
            drawStatus(canvas, width);
            drawHome(canvas, width, light);
        } else {
            // The page comes up a bit while it gets clear
            float away = 1 - ScoreMenu.ease(seen);
            canvas.save();
            canvas.translate(0, 36 * away);
            if (page.equals(ALL)) drawAll(canvas, width, light);
            else drawProfile(canvas, width, light);
            canvas.restore();
        }
        if (seen < 1) {
            fill(fade(BACKGROUND[theme], 1 - ScoreMenu.ease(seen)));
            canvas.drawRect(0, 0, width, 1080, paint);
        }
        drawFooter(canvas, width);
    }

    private void drawHome(Canvas canvas, float width, float light) {
        drawTiles(canvas, width, light);

        float user = close(USER, linePosition), jump = user * jump();
        fill(Color.WHITE);
        canvas.drawCircle(USER_X, USER_Y, USER_SIZE + 4 + jump * USER_SIZE, paint);
        drawRound(canvas, home.get(USER).get(0), USER_X, USER_Y, USER_SIZE * (1 + jump), 56, user, light);
        drawName(canvas, home.get(USER).get(0).name, USER_X, 196, 34, user, width);

        List<Apps.Item> round = lines.get(ROUND);
        for (int i = 0; i < round.size(); i++) {
            float x = buttonX(i, width);
            float chosen = close(i, placePosition[ROUND]) * close(ROUND, linePosition);
            float size = mix(BUTTON_SIZE, CHOSEN_BUTTON_SIZE, chosen) * pop(0.3f + 0.03f * i) * (1 + chosen * jump());
            fill(0x0C000000);
            canvas.drawCircle(x, BUTTON_Y + 2, size + 2, paint);
            drawRound(canvas, round.get(i), x, BUTTON_Y, size, Math.min(56, size), chosen, light);
            drawName(canvas, round.get(i).name, x, 928, 38.5f, chosen, width);
        }
    }

    /** The middle of a round button. On a narrow screen they are closer together. */
    private float buttonX(int index, float width) {
        int count = home.get(ROUND).size();
        return width / 2 + (index - (count - 1) / 2f) * Math.min(BUTTON_GAP, (width - 60) / count);
    }

    /** At the start everything jumps out of its middle, one after the other. @param when it begins, from 0 to 1 */
    private float pop(float when) {
        float t = Math.max(0, Math.min(1, (started - when) / 0.35f)) - 1;
        return 1 + 2.4f * t * t * t + 1.4f * t * t;
    }

    /** True for the tile that opens now, because drawGone draws it. */
    private boolean isGoing(int row, int index) {
        return gone > 0 && line == row && place[row] == index && chosen().about == null;
    }

    /** How much bigger the tile is that was just opened. */
    private float jump() {
        return 0.07f * (float) Math.sin(Math.PI * hop);
    }

    private void drawTiles(Canvas canvas, float width, float light) {
        List<Apps.Item> tiles = lines.get(TILES);
        // Empty places fill a short row up to the right edge
        for (int i = Math.max(0, (int) scroll - 1); TILE_X + (i - scroll) * TILE_GAP < width; i++) {
            float x = TILE_X + (i - scroll) * TILE_GAP;
            float middle = x + TILE_SIZE / 2, chosen = close(i, placePosition[TILES]) * close(TILES, linePosition);
            float size = pop(0.08f + 0.09f * (i - scroll)) * (1 + chosen * jump());
            if (size <= 0 || isGoing(TILES, i)) continue;
            if (i < tiles.size() && tiles.get(i).id.equals(ALL)) {
                size *= ALL_SIZE;
                fill(0x0C000000);
                canvas.drawCircle(middle, TILE_Y + TILE_SIZE / 2 + 3, size + 3, paint);
                drawRound(canvas, tiles.get(i), middle, TILE_Y + TILE_SIZE / 2, size, size, chosen, light);
            } else if (i < tiles.size()) {
                drawTile(canvas, tiles.get(i), middle, TILE_Y + TILE_SIZE / 2, size * TILE_SIZE);
            } else if (tiles.size() <= tilesSeen()) {
                fill(EMPTY[theme]);
                canvas.drawRect(x, TILE_Y, x + TILE_SIZE, TILE_Y + TILE_SIZE, paint);
                stroke(EMPTY_EDGE[theme], 4);
                canvas.drawRect(x + 2, TILE_Y + 2, x + TILE_SIZE - 2, TILE_Y + TILE_SIZE - 2, paint);
            }
        }

        float row = close(TILES, linePosition) * Math.max(0, 3 * started - 2) * Math.max(0, 1 - 4 * gone);
        if (row == 0 || tiles.isEmpty()) return;
        // The round button at the end has its own ring
        float frame = row * (1 - close(tiles.size() - 1, placePosition[TILES]));
        if (frame > 0) {
            float x = TILE_X + (placePosition[TILES] - scroll) * TILE_GAP + TILE_SIZE / 2;
            drawFrame(canvas, x, TILE_Y + TILE_SIZE / 2, TILE_SIZE * (1 + jump()), frame, light);
        }
        for (int i = 0; i < tiles.size(); i++) {
            float x = TILE_X + (i - scroll) * TILE_GAP + TILE_SIZE / 2, seen = row * close(i, placePosition[TILES]);
            float half = drawName(canvas, tiles.get(i).name, x, 257, 46.4f, seen, width);
            // A dot before the name of an app that was never opened
            if (half == 0 || tiles.get(i).id.equals(ALL) || facts.app(tiles.get(i).id).opened > 0) continue;
            fill(fade(RING[theme], seen * seen));
            canvas.drawCircle(Math.max(64 + half, Math.min(width - 64 - half, x)) - half - 24, 241, 8, paint);
        }
    }

    /** Wide pictures reach from edge to edge, icons are in the middle. x and y are the middle. */
    private void drawTile(Canvas canvas, Apps.Item item, float x, float y, float size) {
        float half = size / 2;
        drawPicture(canvas, item.picture.bitmap, backs.get(item), x - half, y - half, x + half, y + half, 0.62f, 0.5f);
    }

    /** The lively frame around the chosen tile. x and y are the middle of the tile. */
    private void drawFrame(Canvas canvas, float x, float y, float size, float seen, float light) {
        x += pushX;
        y += pushY;
        float half = size / 2 + 8 * settle;
        drawRing(canvas, x, y, half + 1.5f, 3, fade(BACKGROUND[theme] | 0x131210, seen));
        drawRing(canvas, x, y, half + 6.5f, 7, fade(RING[theme], seen));
        drawRing(canvas, x, y, half + 6.5f, 7, fade(RING_LIGHT[theme], seen * light));
    }

    private void drawRing(Canvas canvas, float x, float y, float half, float thick, int colour) {
        stroke(colour, thick);
        canvas.drawRoundRect(x - half, y - half, x + half, y + half, 6, 6, paint);
    }

    /** @param icon how big the icon in it is */
    private void drawRound(Canvas canvas, Apps.Item item, float x, float y, float size, float icon, float chosen, float light) {
        Object[] look = looks.get(item.id);
        int circle = (int) look[2];
        fill(theme == 1 && circle == Color.WHITE ? BLACK_CIRCLE : circle);
        canvas.drawCircle(x, y, size, paint);
        drawIcon(canvas, (int) look[1], x, y, icon, (int) look[3 + theme]);
        if (chosen == 0) return;
        size += 3 + 6 * settle * chosen;
        stroke(fade(RING[theme], chosen), 7);
        canvas.drawCircle(x + pushX * chosen, y + pushY * chosen, size, paint);
        stroke(fade(RING_LIGHT[theme], chosen * light), 7);
        canvas.drawCircle(x + pushX * chosen, y + pushY * chosen, size, paint);
    }

    /**
     * The name of what is chosen. It stays on the screen even when it is wider than its picture.
     *
     * @return half of its width, or 0 when it is not seen
     */
    private float drawName(Canvas canvas, String name, float x, float y, float size, float alpha, float width) {
        if (alpha <= 0) return 0;
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(size);
        text.setColor(fade(NAME[theme], alpha * alpha)); // so two names are hardly seen at the same time
        String shown = TextUtils.ellipsize(name, text, 800, TextUtils.TruncateAt.END).toString();
        float half = text.measureText(shown) / 2;
        canvas.drawText(shown, Math.max(64 + half, Math.min(width - 64 - half, x)), y, text);
        return half;
    }

    // ---- The two pages ----

    /** The icon and the name of a page, and something at the right. Lies over what is scrolled up. */
    private void drawHead(Canvas canvas, float width, int icon, String title, String right) {
        fill(BACKGROUND[theme]);
        canvas.drawRect(0, 0, width, HEAD_Y, paint);
        fill(DIVIDER[theme]);
        canvas.drawRect(45, HEAD_Y - 1, width - 45, HEAD_Y + 1, paint);
        drawIcon(canvas, icon, EDGE + 6, 84, 60, LETTERS[theme]);
        text.setTextSize(44);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(LETTERS[theme]);
        canvas.drawText(title, EDGE + 62, 100, text);
        text.setTextSize(34);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setColor(SMALL_LETTERS[theme]);
        canvas.drawText(right, width - EDGE, 97, text);
    }

    private void drawAll(Canvas canvas, float width, float light) {
        int across = across(), chosen = place[0];
        float left = (width - across * GRID_STEP + GRID_STEP) / 2, top = GRID_Y + GRID_SIZE / 2 - rowScroll * GRID_STEP;
        int from = Math.max(0, (int) rowScroll - 1) * across, to = Math.min(all.size(), ((int) rowScroll + 4) * across);
        for (int i = from; i < to; i++) {
            if (isGoing(0, i)) continue;
            float size = GRID_SIZE * (i == chosen ? 1 + jump() : 1);
            drawTile(canvas, all.get(i), left + i % across * GRID_STEP, top + i / across * GRID_STEP, size);
        }
        float x = left + gridX * GRID_STEP, y = top + gridY * GRID_STEP;
        drawFrame(canvas, x, y, GRID_SIZE * (1 + jump()), Math.max(0, 1 - 4 * gone), light);

        // The name is on a small paper above the tile
        text.setTextSize(36);
        String name = shorten(all.get(chosen).name, 700);
        float half = text.measureText(name) / 2 + 26, middle = Math.max(50 + half, Math.min(width - 50 - half, x));
        y -= GRID_SIZE / 2 + 54;
        fill(0x30000000);
        canvas.drawRoundRect(middle - half - 2, y - 32, middle + half + 2, y + 36, 8, 8, paint);
        fill(PAPER[theme]);
        canvas.drawRoundRect(middle - half, y - 34, middle + half, y + 32, 6, 6, paint);
        for (int i = 0; i < 14; i++) canvas.drawRect(x - 14 + i, y + 31 + i, x + 14 - i, y + 33 + i, paint); // its point
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(NAME[theme]);
        canvas.drawText(name, middle, y + 12, text);
        drawHead(canvas, width, R.drawable.line_apps, getContext().getString(R.string.all_software), count);
    }

    /** The page of the user: a short list at the left, and beside it what this user opens most. */
    private void drawProfile(Canvas canvas, float width, float light) {
        List<Apps.Item> side = lines.get(0), used = lines.get(1);
        for (int i = 0; i < used.size(); i++) {
            float y = USED_Y + (i - rowScroll) * USED_ROW;
            if (y > HEAD_Y - USED_ROW && y < FOOT_Y) drawUsed(canvas, used.get(i), i, y, width - EDGE);
        }
        float list = used.isEmpty() ? 0 : linePosition;
        if (list > 0) {
            float y = USED_Y + (placePosition[1] - rowScroll) * USED_ROW, away = 4 + 6 * settle;
            box.set(USED_X - 16 - away + pushX, y - away + pushY, width - EDGE + 16 + away + pushX, y + USED_ROW + away + pushY);
            stroke(fade(RING[theme], list), 7);
            canvas.drawRoundRect(box, 6, 6, paint);
            stroke(fade(RING_LIGHT[theme], list * light), 7);
            canvas.drawRoundRect(box, 6, 6, paint);
        }

        // The upper part stays when the list moves
        fill(BACKGROUND[theme]);
        canvas.drawRect(SIDE_WIDE + 60, HEAD_Y, width, USED_Y - 14, paint);
        fill(USER_COLOUR);
        canvas.drawCircle(USED_X + 74, 268, 74, paint);
        drawIcon(canvas, R.drawable.line_user, USED_X + 74, 268, 98, Color.WHITE);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(50);
        text.setColor(LETTERS[theme]);
        canvas.drawText(home.get(USER).get(0).name, USED_X + 188, played.isEmpty() ? 285 : 258, text);
        text.setTextSize(34);
        text.setColor(SMALL_LETTERS[theme]);
        canvas.drawText(played, USED_X + 188, 312, text);
        text.setTextSize(36);
        text.setColor(LETTERS[theme]);
        canvas.drawText(getContext().getString(R.string.activity), USED_X, 424, text);
        fill(SOFT_LINE[theme]);
        canvas.drawRect(USED_X, 446, width - EDGE, 448, paint);
        if (used.isEmpty()) {
            text.setTextSize(34);
            text.setColor(SMALL_LETTERS[theme]);
            canvas.drawText(getContext().getString(R.string.activity_none), USED_X, 510, text);
        }

        fill(SOFT_LINE[theme]);
        canvas.drawRect(SIDE_WIDE + 80, HEAD_Y, SIDE_WIDE + 82, FOOT_Y, paint);
        for (int i = 0; i < side.size(); i++) drawSide(canvas, side.get(i), i, light);
        drawHead(canvas, width, R.drawable.line_user, getContext().getString(R.string.profile), "");
    }

    private void drawSide(Canvas canvas, Apps.Item item, int index, float light) {
        float y = SIDE_Y + index * SIDE_ROW, chosen = close(0, linePosition) * close(index, placePosition[0]);
        boolean open = index == 0; // this page
        if (chosen > 0) {
            fill(fade(PAPER[theme], chosen));
            box.set(EDGE - 40 + pushX, y - SIDE_ROW / 2 + 4 + pushY, SIDE_WIDE + 50 + pushX, y + SIDE_ROW / 2 - 4 + pushY);
            canvas.drawRect(box, paint);
            stroke(fade(RING[theme], chosen), 7);
            canvas.drawRoundRect(box, 6, 6, paint);
            stroke(fade(RING_LIGHT[theme], chosen * light), 7);
            canvas.drawRoundRect(box, 6, 6, paint);
        }
        if (open) {
            fill(NAME[theme]);
            canvas.drawRect(EDGE - 18, y - 27, EDGE - 12, y + 27, paint);
        }
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(36);
        text.setColor(open ? NAME[theme] : LETTERS[theme]);
        canvas.drawText(shorten(item.name, SIDE_WIDE + 40 - EDGE), EDGE + 6, y + 13, text);
    }

    /** One of the apps that are opened a lot. */
    private void drawUsed(Canvas canvas, Apps.Item item, int index, float y, float right) {
        float middle = y + USED_ROW / 2, chosen = close(1, linePosition) * close(index, placePosition[1]);
        drawTile(canvas, item, USED_X + USED_SIZE / 2, middle, USED_SIZE * (1 + chosen * jump()));
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(30);
        text.setColor(SMALL_LETTERS[theme]);
        canvas.drawText(lasts.get(index), right, middle + 11, text);
        float wide = right - USED_X - USED_SIZE - 60 - text.measureText(lasts.get(index));
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(38);
        text.setColor(LETTERS[theme]);
        canvas.drawText(shorten(item.name, wide), USED_X + USED_SIZE + 30, middle - 6, text);
        text.setTextSize(30);
        text.setColor(NAME[theme]);
        canvas.drawText(times.get(index), USED_X + USED_SIZE + 30, middle + 36, text);
        fill(SOFT_LINE[theme]);
        canvas.drawRect(USED_X, y + USED_ROW - 1, right, y + USED_ROW + 1, paint);
    }

    // ---- The edges of the screen ----

    /** The time, how the TV is connected, and the battery of a controller when it is known, at the top right. */
    private void drawStatus(Canvas canvas, float width) {
        if (isNewMinute()) {
            // AM and PM are smaller than the numbers
            clock = DateFormat.getTimeFormat(getContext()).format(new Date()).split("\\p{Z}+");
            network = networkIcon();
        }
        if (battery >= 0) {
            drawBattery(canvas, width - 148);
            width -= 236;
        }
        text.setTextAlign(Paint.Align.RIGHT);
        text.setColor(LETTERS[theme]);
        float x = width - 152;
        for (int i = clock.length - 1; i >= 0; i--) {
            text.setTextSize(i == 0 ? 43 : 28);
            text.setLetterSpacing(i == 0 ? 0.1f : 0.04f);
            canvas.drawText(clock[i], x, 113, text);
            x -= text.measureText(clock[i]) + 2;
        }
        text.setLetterSpacing(0);
        drawIcon(canvas, network, width - 97, 98, 42, LETTERS[theme]);
    }

    /** It belongs to a controller, so there is a small one before it. */
    private void drawBattery(Canvas canvas, float x) {
        int colour = LETTERS[theme];
        stroke(colour, 4);
        canvas.drawRoundRect(x + 2, 85, x + 52, 111, 4, 4, paint);
        fill(colour);
        canvas.drawRect(x + 54, 92, x + 59, 104, paint);
        canvas.drawRect(x + 7, 90, mix(x + 9, x + 47, battery / 100f), 106, paint);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(34);
        text.setColor(colour);
        canvas.drawText(batteryText, x - 12, 110, text);
        drawIcon(canvas, R.drawable.line_controller, x - 42 - text.measureText(batteryText), 98, 42, colour);
    }

    private int networkIcon() {
        ConnectivityManager manager = getContext().getSystemService(ConnectivityManager.class);
        NetworkCapabilities current = manager.getNetworkCapabilities(manager.getActiveNetwork());
        if (current == null) return R.drawable.line_offline;
        return current.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                ? R.drawable.line_wired : R.drawable.line_network;
    }

    /** The line at the bottom, what the TV is controlled with, and what the buttons do. */
    private void drawFooter(Canvas canvas, float width) {
        fill(BACKGROUND[theme]);
        canvas.drawRect(0, FOOT_Y, width, 1080, paint);
        fill(DIVIDER[theme]);
        canvas.drawRect(45, FOOT_Y - 1, width - 45, FOOT_Y + 1, paint);
        if (facts.controllers.isEmpty()) {
            drawRemote(canvas);
        } else {
            // One light for every controller
            for (int i = 0; i < 4; i++) {
                fill(i < facts.controllers.size() ? 0xFF7DC832 : 0xFFB9BABB);
                canvas.drawRect(80, 996 + i * 15, 90, 1006 + i * 15, paint);
            }
            drawIcon(canvas, R.drawable.line_controller, 138, 1025, 68, LETTERS[theme]);
        }

        float x = drawHint(canvas, width - 94, "A", chosen().about == null ? R.string.start : R.string.ok);
        if (!page.isEmpty()) drawHint(canvas, x - 60, "B", R.string.back);
    }

    /** A remote control that lies on its side. */
    private void drawRemote(Canvas canvas) {
        stroke(LETTERS[theme], 5);
        canvas.drawRoundRect(82, 1006, 186, 1044, 19, 19, paint);
        canvas.drawCircle(106, 1025, 9, paint);
        fill(LETTERS[theme]);
        for (int i = 0; i < 3; i++) canvas.drawCircle(134 + i * 16, 1025, 4.5f, paint);
    }

    /** @return where it begins, from the left */
    private float drawHint(Canvas canvas, float right, String letter, int words) {
        String hint = getContext().getString(words);
        text.setColor(LETTERS[theme]);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(37);
        canvas.drawText(hint, right, 1038, text);
        float x = right - 37 - text.measureText(hint);
        fill(LETTERS[theme]);
        canvas.drawCircle(x, 1025, 19, paint);
        text.setColor(BACKGROUND[theme]);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(27);
        canvas.drawText(letter, x, 1034.5f, text);
        return x - 19;
    }

    // ---- Coming, going and telling ----

    @Override
    float startTime() {
        return 0.9f;
    }

    /** Only the empty screen, the tiles come by themselves. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        fill(fade(BACKGROUND[theme], ScoreMenu.ease(5 * left - 4)));
        canvas.drawRect(0, 0, width, 1080, paint);
    }

    /** The chosen tile gets a bit smaller, and then grows over the whole screen. */
    @Override
    void drawGone(Canvas canvas, float width, float gone) {
        if (gone < 1 && !lines.isEmpty() && chosen().about == null) {
            Apps.Item item = chosen();
            boolean store = looks.containsKey(item.id);
            float x, y, size;
            if (page.equals(ALL)) {
                x = (width - across() * GRID_STEP + GRID_STEP) / 2 + place[0] % across() * GRID_STEP;
                y = GRID_Y + GRID_SIZE / 2 + (place[0] / across() - rowScroll) * GRID_STEP;
                size = GRID_SIZE;
            } else if (page.equals(PROFILE)) {
                x = USED_X + USED_SIZE / 2;
                y = USED_Y + USED_ROW / 2 + (place[1] - rowScroll) * USED_ROW;
                size = USED_SIZE;
            } else if (store) {
                x = buttonX(place[ROUND], width);
                y = BUTTON_Y;
                size = 2 * CHOSEN_BUTTON_SIZE;
            } else {
                x = TILE_X + (place[TILES] - scroll) * TILE_GAP + TILE_SIZE / 2;
                y = TILE_Y + TILE_SIZE / 2;
                size = TILE_SIZE;
            }
            float way = gone * gone * (2 * gone - 1), full = Math.max(width, 1080);
            x = mix(x, width / 2, Math.max(0, way));
            y = mix(y, 540, Math.max(0, way));
            if (store) drawRound(canvas, item, x, y, mix(size, 1.5f * full, way) / 2, mix(56, 500, way), 0, 0);
            else drawTile(canvas, item, x, y, mix(size, full, way));
        }
        fill(fade(Color.BLACK, ScoreMenu.ease(2.5f * gone - 1.5f)));
        canvas.drawRect(0, 0, width, 1080, paint);
    }

    /** A small box of paper that slides in at the top left. */
    @Override
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        text.setTextSize(34);
        float wide = text.measureText(note.title);
        text.setTextSize(34 * 0.85f);
        wide = Math.min(680, Math.max(wide, text.measureText(note.line)) + 4);
        float left = mix(-wide - 170, 40, ScoreMenu.ease(seen)), right = left + wide + 142;
        fill(0x38000000);
        canvas.drawRoundRect(left - 2, 40, right + 3, 153, 10, 10, paint);
        fill(PAPER[theme]);
        canvas.drawRoundRect(left, 38, right, 148, 8, 8, paint);
        fill(RING[theme]);
        canvas.drawCircle(left + 60, 93, 36, paint);
        drawIcon(canvas, note.icon, left + 60, 93, 44, Color.WHITE);
        drawNoteText(canvas, note, left + 114, 84, wide, 34, LETTERS[theme], SMALL_LETTERS[theme]);
    }
}
