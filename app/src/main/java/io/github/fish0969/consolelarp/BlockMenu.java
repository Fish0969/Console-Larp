package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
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
 * One big square with the app that was opened last, a row of smaller ones beside it, and four cards. Only the names of
 * the blocks are seen below: the one that is chosen opens, and the others make place for it. A page with all apps,
 * achievements and settings lies over everything. What is chosen has a frame that glows in the colour of the user.
 */
final class BlockMenu extends ScoreMenu {

    // Looks: change these freely. The colour of everything that is chosen, one for each version
    private static final int[] COLOURS = {0xFF107C10, 0xFF0F71D8, 0xFFE32233, 0xFF744DA9};
    private static final int PAGE = 0xFF252525, FIELD = 0xFF343434, LINE = 0xFF3D3D3D, GLASS = 0xD0404040, QUIET = 0xFFB8B8B8, OK_RING = 0xFF7CC552;
    // The first page: the square tiles, the big one, the cards, and the room at the right end
    private static final float LEFT = 145, RIGHT = 180, TILE = 200, GAP = 4, STEP = TILE + GAP;
    private static final float BIG = 336, ROW_Y = 601, ROW_X = 520, CARD_Y = 639, CARD_HIGH = 212, CARD_STEP = 408;
    // The blocks: where the name of the open one is, what is under it, and how far apart the names of the others are
    private static final float HEAD_Y = 215, BLOCK_Y = 255, HEAD_STEP = 61, HEAD = 35;
    // The page: the list on the left, and what is in it on the right
    private static final float NAV_WIDE = 482, NAV_Y = 202, NAV_STEP = 72, NAV_SPACE = 37, PAGE_X = 552, PAGE_RIGHT = 147, SORT_HIGH = 63, WIDE_HIGH = 130;
    private static final float FRAME = 8, BIG_FRAME = 12, LABEL = 26;
    /** How many layers the light around the chosen one has. */
    private static final int GLOW = 9;

    /** The lines, and the block of each. NAV, SORT and GRID are on the page that lies over the others. */
    private static final int USER = 0, ROW = 1, CARDS = 2, PINS = 3, NEWS = 4, SHOP = 5, SYSTEM = 6, NAV = 7, SORT = 8, GRID = 9;
    private static final int[] BLOCK = {0, 0, 0, 1, 2, 3, 4};
    private static final int[] NAMES = {0, R.string.pins, R.string.whats_new, R.string.store, R.string.this_tv};
    private static final String LIBRARY = "own:library", GEAR = "own:settings", KIND = "own:kind-", NEXT = "own:next", ORDER = "own:order";
    private static final int[] ORDERS = {R.string.order_last, R.string.order_names, R.string.order_own};
    /** The settings that are also on the first page, because they tell something. */
    private static final String[] TOLD = {Settings.ACTION_INTERNAL_STORAGE_SETTINGS, Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_BLUETOOTH_SETTINGS,
            Settings.ACTION_DISPLAY_SETTINGS, Settings.ACTION_SOUND_SETTINGS, Settings.ACTION_DEVICE_INFO_SETTINGS, Settings.ACTION_DATE_SETTINGS};

    private final int accent, light, dark;
    private final Typeface bold;
    private final Map<String, Integer> icons;
    private final Bitmap shade = ShelfMenu.drawShade();

    private List<Apps.Column> columns = new ArrayList<>();
    private final List<Apps.Item> recent = new ArrayList<>(), pages = new ArrayList<>();
    private Apps.Item store;
    /** The pictures of the apps, by how wide the tile is, made when they are seen for the first time. */
    private final Map<Apps.Item, Map<Integer, Bitmap>> pictures = new HashMap<>();
    /** How many apps every section has. */
    private final Map<String, Integer> sizes = new HashMap<>();
    private final Map<Apps.Item, String[]> abouts = new HashMap<>();
    /** The colours of the app that was opened last, behind everything. */
    private Bitmap back;

    /** The blocks that have something in them, and which of them is open, counted in this list. */
    private final List<Integer> blocks = new ArrayList<>();
    private float position;
    /** The line where the page was opened, whether it is there, and how much of it is seen. */
    private int from = ROW;
    private boolean open;
    private float over, scroll;
    /** From 0 to 1 since something else was chosen. */
    private float fresh = 1;
    private final RectF at = new RectF();

    BlockMenu(Context context, Consumer<Apps.Item> open, Runnable moved, int colour) {
        super(context, open, moved);
        accent = COLOURS[colour];
        light = blend(accent, Color.WHITE, 0.2f);
        dark = blend(accent, 0xFF202020, 0.42f);
        bold = Typeface.createFromAsset(context.getAssets(), "selawik-semibold.ttf");
        icons = loadPageIcons();
        for (int icon : new int[]{R.drawable.line_library, R.drawable.line_settings, R.drawable.line_network, R.drawable.line_wired, R.drawable.line_offline,
                R.drawable.line_star, R.drawable.icon_video, R.drawable.icon_games, R.drawable.icon_music, R.drawable.icon_photos, R.drawable.icon_apps}) loadIcon(icon);
    }

    private String say(int words, Object... parts) {
        return getContext().getString(words, parts);
    }

    // ---- What is where ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        this.columns = columns;
        abouts.clear();
        if (columns.isEmpty()) {
            setMenu(new ArrayList<>(), 0, -1, stayOn);
            return;
        }
        boolean first = lines.isEmpty();
        int[] before = place;
        String section = first ? LIBRARY : lines.get(NAV).get(before[NAV]).id;
        sort();
        List<List<Apps.Item>> loaded = new ArrayList<>();
        for (int i = 0; i <= GRID; i++) loaded.add(itemsOf(i));
        int start = 0;
        for (int i = 0; i < loaded.get(NAV).size(); i++) if (loaded.get(NAV).get(i).id.equals(section)) start = i;
        fill(loaded, loaded.get(NAV).get(start).id);
        blocks.clear();
        for (int i = 0; i < BLOCK.length; i++) if (!loaded.get(i).isEmpty() && !blocks.contains(BLOCK[i])) blocks.add(BLOCK[i]);

        setMenu(loaded, ROW, -1, stayOn);
        // The other lines stay where they were too, as far as they still go
        for (int i = 0; i <= GRID && !first; i++) if (i != line) place[i] = Math.max(0, Math.min(before[i], lines.get(i).size() - 1));
        if (line != NAV) place[NAV] = start;
        open = line >= NAV;
        if (!open) from = line;
        if (first) position = blocks.indexOf(BLOCK[from]);
    }

    private void sort() {
        List<Apps.Item> all = new ArrayList<>();
        recent.clear();
        pages.clear();
        sizes.clear();
        store = null;
        for (Apps.Column column : columns) {
            for (Apps.Item item : column.items) {
                all.add(item);
                if (item.about != null) pages.add(item.id.equals(Settings.ACTION_SETTINGS) ? 0 : pages.size(), item);
                else recent.add(item);
                if (item.id.equals(Apps.STORE)) store = item;
            }
        }
        pictures.keySet().retainAll(recent);
        recent.sort((a, b) -> facts.compare(a.id, a.name, b.id, b.name));
        prepare(all);
        back = null;
    }

    private int sizeOf(String section) {
        return sizes.computeIfAbsent(section, one -> gridOf(one).size());
    }

    private int kind(Apps.Item app) {
        for (Apps.Column column : columns) if (column.items.contains(app)) return column.kind;
        return Apps.APPS;
    }

    private List<Apps.Item> itemsOf(int line) {
        List<Apps.Item> list = new ArrayList<>(), kinds = new ArrayList<>();
        Apps.Item library = ShelfMenu.own(LIBRARY, say(line == NAV ? R.string.library : R.string.my_apps)), gear = ShelfMenu.own(GEAR, say(R.string.column_settings));
        for (Apps.Column column : columns) {
            for (Apps.Item item : column.items) {
                if (item.about != null) continue;
                kinds.add(ShelfMenu.own(KIND + column.kind, column.name));
                break;
            }
        }
        switch (line) {
            case USER:
                list.add(card);
                break;
            case ROW:
                // The settings are the last tile, because a remote control has no button for them
                int most = 1 + Math.max(1, (int) ((room() - ROW_X + LEFT + GAP) / STEP)) - (pages.isEmpty() ? 0 : 1);
                list.addAll(recent.subList(0, Math.min(most, recent.size())));
                if (!pages.isEmpty()) list.add(gear);
                break;
            case CARDS:
                list.add(library);
                if (!recent.isEmpty() && ShelfMenu.next(facts.app(recent.get(0).id).trophies) != null) list.add(ShelfMenu.own(NEXT, say(R.string.achievements)));
                if (!news.isEmpty()) list.add(news.get(0));
                if (store != null) list.add(ShelfMenu.own(Apps.STORE, say(R.string.more_in_store)));
                break;
            case PINS:
                list.addAll(recent.subList(0, Math.min(2 * across(PINS), recent.size())));
                break;
            case NEWS:
                list.addAll(news.subList(0, Math.min(across(NEWS), news.size())));
                break;
            case SHOP:
                if (store != null) list.add(store);
                list.addAll(kinds);
                break;
            case SYSTEM:
                if (!pages.isEmpty()) list.add(gear);
                for (String id : TOLD) for (Apps.Item item : pages) if (item.id.equals(id)) list.add(item);
                break;
            case NAV:
                list.addAll(kinds);
                list.add(library);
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

    private void fill(List<List<Apps.Item>> menu, String section) {
        menu.set(GRID, gridOf(section));
        List<Apps.Item> sort = new ArrayList<>();
        if (!section.equals(GEAR) && !section.equals(ACHIEVEMENTS)) sort.add(ShelfMenu.own(ORDER, say(R.string.order)));
        menu.set(SORT, sort);
    }

    // ---- Places on the screen ----

    private float room() {
        return width() - LEFT - RIGHT;
    }

    /** How many are beside each other in one row of this line. */
    private int across(int line) {
        float page = width() - PAGE_X - PAGE_RIGHT + GAP;
        switch (line) {
            case PINS: return Math.max(1, Math.round((room() + GAP) / STEP));
            case NEWS: case SHOP: case SYSTEM: return Math.max(1, Math.round((room() + GAP) / CARD_STEP));
            case GRID: return Math.max(1, lines.get(SORT).isEmpty() ? Math.round(page / CARD_STEP) : (int) (page / STEP));
            default: return Math.max(1, lines.get(line).size());
        }
    }

    /** Where something is while its block is open and nothing is scrolled. Always the same box, so it has to be read at once. */
    private RectF where(int line, int i) {
        int across = across(line);
        switch (line) {
            case USER:
                at.set(LEFT, 66, LEFT + 68, 134);
                break;
            case ROW:
                float x = ROW_X + (i - 1) * STEP;
                if (i == 0) at.set(LEFT, ROW_Y - BIG, LEFT + BIG, ROW_Y);
                else at.set(x, ROW_Y - TILE, x + TILE, ROW_Y);
                break;
            case CARDS:
                float wide = (room() - ROW_X + LEFT + GAP) / Math.max(1, across - 1);
                if (i == 0) at.set(LEFT, CARD_Y, LEFT + BIG, CARD_Y + CARD_HIGH);
                else at.set(ROW_X + (i - 1) * wide, CARD_Y, ROW_X + i * wide - GAP, CARD_Y + CARD_HIGH);
                break;
            case NAV:
                float y = NAV_Y + i * NAV_STEP + (i < lines.get(NAV).size() - lastOnes() ? 0 : NAV_SPACE);
                at.set(0, y, NAV_WIDE, y + NAV_STEP);
                break;
            case SORT:
                at.set(PAGE_X - 2, NAV_Y, PAGE_X + 398, NAV_Y + SORT_HIGH);
                break;
            case GRID:
                boolean apps = !lines.get(SORT).isEmpty();
                float step = apps ? STEP : (width() - PAGE_X - PAGE_RIGHT + GAP) / across;
                put(PAGE_X, gridY(), i, across, step, apps ? TILE : WIDE_HIGH);
                break;
            default:
                float tile = (room() + GAP) / across;
                put(LEFT, BLOCK_Y, i, across, tile, line == PINS ? tile - GAP : CARD_HIGH);
        }
        return at;
    }

    private void put(float left, float top, int i, int across, float step, float high) {
        float x = left + i % across * step, y = top + i / across * (high + GAP);
        at.set(x, y, x + step - GAP, y + high);
    }

    /** The library, the achievements and the settings are below a line. */
    private int lastOnes() {
        return pages.isEmpty() ? 2 : 3;
    }

    private float gridY() {
        return lines.get(SORT).isEmpty() ? NAV_Y : NAV_Y + SORT_HIGH + 31;
    }

    /** How much place a block needs when it is open, more than only its name. */
    private float high(int block) {
        int line = block == 0 ? CARDS : block + 2;
        return where(line, lines.get(line).size() - 1).bottom + 88 - HEAD_STEP - HEAD_Y;
    }

    // ---- Remote control ----

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        int across = across(line), now = place[line], last = lines.get(line).size() - 1, to = now + x + y * across;
        if (line == NAV) {
            if (x > 0) choose(GRID, place[GRID]);
            if (y == 0 || now + y < 0 || now + y > last) return;
            choose(NAV, now + y);
            fill(lines, chosen().id);
            place[GRID] = 0;
            scroll = 0;
        } else if (x != 0) {
            if (now % across != (x < 0 ? 0 : across - 1) && to <= last) choose(line, to);
            else if (x < 0 && open) choose(NAV, place[NAV]);
        } else if (to >= 0 && (to <= last || y > 0 && now / across < last / across)) {
            choose(line, Math.min(to, last));
        } else {
            int next = line + y;
            while (next > USER && next < GRID && next != NAV && lines.get(next).isEmpty()) next += y;
            if (next < USER || next > GRID || next == NAV) return;
            choose(next, near(next, y, where(line, now).centerX()));
        }
    }

    /** What is right below or above in the first or the last row of another line. */
    private int near(int line, int y, float x) {
        int across = across(line), size = lines.get(line).size(), start = y > 0 ? 0 : (size - 1) / across * across, near = start;
        float least = Float.MAX_VALUE;
        for (int i = start; i < Math.min(size, start + across); i++) {
            float away = Math.abs(where(line, i).centerX() - x);
            if (away < least) near = i;
            least = Math.min(least, away);
        }
        return near;
    }

    private void choose(int newLine, int newPlace) {
        if (lines.get(newLine).isEmpty()) return;
        line = newLine;
        place[line] = Math.max(0, Math.min(lines.get(newLine).size() - 1, newPlace));
        fresh = 0;
        changed();
    }

    @Override
    String lineName() {
        return line == GRID ? lines.get(NAV).get(place[NAV]).name : line >= PINS && line < NAV ? nameOf(BLOCK[line]) : null;
    }

    private String nameOf(int block) {
        return say(block == BLOCK[SHOP] && store == null ? R.string.browse_apps : NAMES[block]);
    }

    @Override
    void press() {
        if (lines.isEmpty()) return;
        String id = chosen().id;
        if (line == NAV) go(1, 0);
        else if (id.equals(ORDER)) arrange(Options.LAST_OPENED + (facts.order + 1) % ORDERS.length);
        else if (id.equals(LIBRARY) || id.equals(GEAR) || id.equals(ACHIEVEMENTS) || id.startsWith(KIND)) openPage(id);
        else if (id.equals(NEXT)) openPage(ACHIEVEMENTS);
        else if (id.equals(Apps.STORE)) launch(store);
        else if (!id.startsWith("own:")) launch(chosen());
    }

    private void openPage(String section) {
        from = line;
        open = true;
        List<Apps.Item> sections = lines.get(NAV);
        for (int i = 0; i < sections.size(); i++) if (sections.get(i).id.equals(section)) place[NAV] = i;
        fill(lines, section);
        place[GRID] = 0;
        scroll = 0;
        choose(lines.get(GRID).isEmpty() ? NAV : GRID, lines.get(GRID).isEmpty() ? place[NAV] : 0);
    }

    @Override
    boolean back() {
        if (lines.isEmpty() || !open && BLOCK[line] == 0) return false;
        int to = open && !lines.get(from).isEmpty() ? from : ROW;
        open = false;
        choose(to, place[to]);
        return true;
    }

    @Override
    boolean canArrange() {
        return !lines.isEmpty() && isApp(chosen());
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
        int block = Math.max(0, blocks.indexOf(BLOCK[open ? from : line]));
        position = Motion.approach(position, block, seconds);
        over = Motion.approach(over, open ? 1 : 0, seconds);
        fresh = Math.min(1, fresh + seconds * 7);
        int across = across(GRID), rows = (lines.get(GRID).size() + across - 1) / across;
        float step = (lines.get(SORT).isEmpty() ? WIDE_HIGH : TILE) + GAP, room = 1080 - gridY();
        float grid = Math.max(0, Math.min(rows * step + 50 - room, place[GRID] / across * step - (room - step) / 2));
        scroll = over == 0 ? grid : Motion.approach(scroll, grid, seconds);
        return moving || position != block || over != (open ? 1 : 0) || fresh < 1 || scroll != grid;
    }

    // ---- Drawing ----

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        // The page covers it
        if (alone && (over < 1 || lines.isEmpty())) drawBack(canvas, width);
        if (lines.isEmpty()) return;
        if (over < 1) {
            // The names of the blocks from above to below, and what is in the open one
            float y = HEAD_Y - HEAD_STEP * position;
            for (int i = 0; i < blocks.size(); i++) {
                float much = close(i, position);
                if (much > 0) drawBlock(canvas, blocks.get(i), y - HEAD_Y - 250 * Math.max(0, position - i), much, width);
                if (i > 0 && i > position - 1 && y < 1130) {
                    write(canvas, nameOf(blocks.get(i)), LEFT + 2, y, HEAD, bold, fade(Color.WHITE, mix(0.62f, 1, much) * Math.min(1, i - position + 1)), Paint.Align.LEFT);
                }
                y += HEAD_STEP + much * high(blocks.get(i));
            }
            drawTop(canvas, width);
            if (canArrange()) drawHint(canvas, width);
        }
        if (over > 0) drawPage(canvas, width);
        if (options.seen > 0) drawSheet(canvas, width, 0, 0xFF2B2B2B, Color.WHITE, QUIET, light);
    }

    /** The colours of the last app and of the user, dark at the lower edge. */
    private void drawBack(Canvas canvas, float width) {
        if (back == null) {
            back = Bitmap.createBitmap(96, 54, Bitmap.Config.ARGB_8888);
            Canvas small = new Canvas(back);
            small.drawColor(0xFF1B1C1E);
            // The store has a white picture on most TVs, that would only be grey
            Apps.Item last = recent.isEmpty() ? null : recent.get(recent.get(0) == store && recent.size() > 1 ? 1 : 0);
            if (last != null) {
                Paint soft = new Paint(Paint.FILTER_BITMAP_FLAG);
                soft.setAlpha(80);
                small.drawBitmap(coloursOf(last.picture.bitmap), null, new RectF(0, 0, 96, 54), soft);
            }
            cover(small, 96, 54, new LinearGradient(0, 0, 80, 54, fade(accent, 0.5f), fade(accent, 0.12f), Shader.TileMode.CLAMP), null);
            cover(small, 96, 54, new LinearGradient(0, 0, 40, 54, 0x20000000, 0xC0000000, Shader.TileMode.CLAMP), null);
        }
        fill(Color.WHITE);
        drawInto(canvas, back, 0, 0, width, 1080);
    }

    /** The user, the network and the clock. */
    private void drawTop(Canvas canvas, float width) {
        RectF box = where(USER, 0);
        boolean here = line == USER;
        float x = box.centerX(), y = box.centerY(), words = box.right + 20;
        if (here) {
            for (int i = GLOW; i > 0; i--) {
                fill(glow(i));
                canvas.drawCircle(x, y, 42 + i * 4, paint);
            }
            fill(light);
            canvas.drawCircle(x, y, 42, paint);
        }
        fill(accent);
        canvas.drawCircle(x, y, 34, paint);
        if (!drawFace(canvas, x, y, 68, true, 1)) drawIcon(canvas, R.drawable.line_user, x, y, 48, Color.WHITE);
        write(canvas, player(), words, 94, 24, normal, Color.WHITE, Paint.Align.LEFT);
        fill(Color.WHITE);
        canvas.drawCircle(words + 10, 119, 10, paint);
        drawIcon(canvas, R.drawable.line_star, words + 10, 119, 14, 0xFF303030);
        float wide = write(canvas, score, words + 27, 127, 24, normal, Color.WHITE, Paint.Align.LEFT);
        // What OK opens there
        if (here) write(canvas, say(R.string.achievements) + ": " + earned, words + wide + 56, 127, 24, normal, fade(Color.WHITE, fresh), Paint.Align.LEFT);

        float clock = write(canvas, clock(), width - 148, 99, 25, normal, Color.WHITE, Paint.Align.RIGHT);
        drawIcon(canvas, facts.online ? facts.cable ? R.drawable.line_wired : R.drawable.line_network : R.drawable.line_offline, width - 184 - clock, 90, 32, Color.WHITE);
    }

    /** At the lower right, what else can be done with an app. */
    private void drawHint(Canvas canvas, float width) {
        String words = say(options.carrying ? R.string.carry : R.string.hold_options);
        text.setTypeface(normal);
        text.setTextSize(LABEL);
        float right = width - 60, left = right - text.measureText(words) - 82;
        fill(0xB0202020);
        canvas.drawRect(left, 973, right, 1030, paint);
        stroke(OK_RING, 3);
        canvas.drawCircle(left + 32, 1001.5f, 17, paint);
        text.setTypeface(bold);
        drawKey(canvas, false, left + 32, 1001.5f, 15, OK_RING);
        write(canvas, words, left + 60, 1010, LABEL, normal, Color.WHITE, Paint.Align.LEFT);
    }

    private void drawBlock(Canvas canvas, int block, float down, float seen, float width) {
        int layer = seen < 1 ? canvas.saveLayerAlpha(0, 0, width, 1080, (int) (255 * seen)) : canvas.save();
        canvas.translate(0, down);
        for (int i = ROW; i < NAV; i++) {
            // The chosen one is the last, because its light lies over the others
            if (BLOCK[i] != block || i == line) continue;
            for (int j = 0; j < lines.get(i).size(); j++) drawTile(canvas, i, j);
        }
        if (line < NAV && line != USER && BLOCK[line] == block) drawLine(canvas, line);
        canvas.restoreToCount(layer);
    }

    /** The line where something is chosen. */
    private void drawLine(Canvas canvas, int line) {
        for (int i = 0; i < lines.get(line).size(); i++) if (i != place[line]) drawTile(canvas, line, i);
        drawTile(canvas, line, place[line]);
    }

    private void drawTile(Canvas canvas, int line, int i) {
        Apps.Item item = lines.get(line).get(i);
        RectF box = where(line, i);
        if (line == GRID) box.offset(0, -scroll);
        if (box.top > 1080 || box.bottom < 0) return;
        boolean here = line == this.line && i == place[line], big = line == ROW && i == 0;
        if (here) drawGlow(canvas, box, big ? BIG_FRAME : FRAME);
        if (line == GRID && lines.get(SORT).isEmpty()) drawWide(canvas, box, item, here);
        else if (line == ROW || line == PINS || line == GRID) drawSquare(canvas, box, item, here);
        else drawCard(canvas, box, item, line, here);
        if (here) drawFrame(canvas, box, big ? BIG_FRAME : FRAME);
        if (here && options.carrying) drawArrows(canvas, box.left, box.right, box.centerY(), accent);
    }

    /** The light around what is chosen, has to be drawn before it. */
    private void drawGlow(Canvas canvas, RectF box, float frame) {
        for (int i = GLOW; i > 0; i--) {
            float soft = i * 4.5f, out = frame + soft;
            fill(glow(i));
            canvas.drawRoundRect(box.left - out, box.top - out, box.right + out, box.bottom + out, soft, soft, paint);
        }
    }

    /** One of the layers of the light, the first one is the brightest. */
    private int glow(int layer) {
        return fade(accent, 0.024f * (GLOW + 1 - layer) * fresh);
    }

    private void drawFrame(Canvas canvas, RectF box, float frame) {
        float out = frame / 2 + 10 * (1 - ease(fresh));
        stroke(fade(light, 0.4f + 0.6f * fresh), frame);
        canvas.drawRect(box.left - out, box.top - out, box.right + out, box.bottom + out, paint);
    }

    /** An app, or something of our own with an icon. Its name is only seen while it is chosen. */
    private void drawSquare(Canvas canvas, RectF box, Apps.Item item, boolean here) {
        boolean big = box.height() > BIG - 1;
        float plate = big ? 51 : 40, size = big ? LABEL : 20;
        if (isApp(item) && item != store) {
            fill(Color.WHITE);
            canvas.drawBitmap(picture(item, big ? (int) BIG : (int) TILE, big ? (int) BIG : (int) TILE), null, box, paint);
        } else {
            fill(dark);
            canvas.drawRect(box, paint);
            drawIcon(canvas, iconOf(item), box.centerX(), box.centerY(), box.width() * 0.37f, Color.WHITE);
        }
        if (!here) return;
        fill(fade(accent, fresh));
        canvas.drawRect(box.left, box.bottom - plate, box.right, box.bottom, paint);
        write(canvas, item.name, box.left + 13, box.bottom - plate / 2 + size * 0.36f, size, normal, fade(Color.WHITE, fresh), box.width() - 26);
    }

    private int iconOf(Apps.Item item) {
        switch (item.id) {
            case LIBRARY: return R.drawable.line_library;
            case GEAR: return R.drawable.line_settings;
            case KIND + Apps.VIDEO: return R.drawable.icon_video;
            case KIND + Apps.GAMES: return R.drawable.icon_games;
            case KIND + Apps.MUSIC: return R.drawable.icon_music;
            case KIND + Apps.PHOTOS: return R.drawable.icon_photos;
            default: return icons.containsKey(item.id) ? icons.get(item.id) : R.drawable.icon_apps;
        }
    }

    /** A wide card: a picture with words on it, or an icon on glass. */
    private void drawCard(Canvas canvas, RectF box, Apps.Item item, int line, boolean here) {
        boolean next = item.id.equals(NEXT), wide = line == CARDS;
        String name = item.name, about = null;
        if (next || isApp(item) && item != store) {
            fill(Color.WHITE);
            canvas.drawBitmap(picture(next ? recent.get(0) : item, Math.round(box.width()), (int) CARD_HIGH), null, box, paint);
            fill(fade(Color.BLACK, 0.25f));
            canvas.drawRect(box, paint);
            fill(Color.WHITE);
            canvas.drawBitmap(shade, null, box, paint);
            about = next ? say(R.string.achievements) : newsLines.get(news.indexOf(item));
        } else {
            boolean shop = item.id.equals(Apps.STORE);
            fill(shop ? accent : here ? 0xFF404040 : GLASS);
            canvas.drawRect(box, paint);
            drawIcon(canvas, iconOf(item), box.centerX(), box.top + (wide ? 105 : 78), wide ? 52 : 60, Color.WHITE);
            if (item.id.startsWith(KIND)) {
                int many = sizeOf(item.id);
                about = many == 1 ? say(R.string.item_one) : say(R.string.items, many);
            } else if (line == SYSTEM) {
                about = item.about.isEmpty() ? say(R.string.items, pages.size()) : factOf(item);
            }
        }
        if (next) {
            Facts.Trophy trophy = ShelfMenu.next(facts.app(recent.get(0).id).trophies);
            name = trophy.name;
            about += ": " + (int) (100 * trophy.progress) + "%";
            String points = String.valueOf(Facts.points(java.util.Collections.singletonList(trophy)));
            float x = box.right - 18 - write(canvas, points, box.right - 18, box.top + 38, 22, normal, Color.WHITE, Paint.Align.RIGHT) - 18;
            fill(Color.WHITE);
            canvas.drawCircle(x, box.top + 30, 10, paint);
            drawIcon(canvas, R.drawable.line_star, x, box.top + 30, 14, 0xFF303030);
        }
        float x = box.left + (wide ? 22 : 18), y = box.bottom - 20;
        if (about != null) {
            write(canvas, about, x, y, 24, normal, 0xFFD2D2D2, box.width() - 36);
            y -= 34;
        }
        write(canvas, name, x, y, LABEL, normal, Color.WHITE, box.width() - 36);
    }

    // ---- The page with all apps, achievements and settings ----

    private void drawPage(Canvas canvas, float width) {
        int layer = over < 1 ? canvas.saveLayerAlpha(0, 0, width, 1080, (int) (255 * over)) : canvas.save();
        fill(PAGE);
        canvas.drawRect(0, 0, width, 1080, paint);
        canvas.translate(60 * (1 - over), 0);
        canvas.save();
        canvas.clipRect(NAV_WIDE + 1, gridY() - 24, width, 1080);
        if (!lines.get(GRID).isEmpty()) drawLine(canvas, GRID);
        canvas.restore();

        List<Apps.Item> sections = lines.get(NAV);
        Apps.Item section = sections.get(place[NAV]);
        write(canvas, section.name, PAGE_X - 3, 111, 46, bold, Color.WHITE, Paint.Align.LEFT);
        if (section.id.equals(ACHIEVEMENTS)) {
            write(canvas, level + "  |  " + say(R.string.points, Integer.parseInt(score)) + "  |  " + earned, PAGE_X, 156, 24, normal, QUIET, Paint.Align.LEFT);
        }
        if (!lines.get(SORT).isEmpty()) drawSort(canvas);

        fill(LINE);
        canvas.drawRect(NAV_WIDE - 2, 0, NAV_WIDE, 1080, paint);
        drawIcon(canvas, R.drawable.line_library, 130, 102, 36, QUIET);
        fill(accent);
        canvas.drawCircle(179, 102, 20, paint);
        if (!drawFace(canvas, 179, 102, 40, true, 1)) drawIcon(canvas, R.drawable.line_user, 179, 102, 28, Color.WHITE);
        write(canvas, player(), 211, 111, LABEL, normal, QUIET, NAV_WIDE - 230);
        for (int n = 0; n <= sections.size(); n++) {
            int i = n < sections.size() ? n : place[NAV];
            if (n == place[NAV]) continue;
            drawSection(canvas, where(NAV, i), sections.get(i), i == place[NAV]);
        }
        float y = where(NAV, sections.size() - lastOnes()).top - NAV_SPACE / 2;
        fill(0xFF4A4A4A);
        canvas.drawRect(114, y - 1, 412, y + 1, paint);
        if (facts.space > 0) drawStorage(canvas);
        canvas.restoreToCount(layer);
    }

    private void drawSection(Canvas canvas, RectF box, Apps.Item item, boolean here) {
        if (here && line == NAV) {
            for (int i = GLOW; i > 0; i--) {
                fill(glow(i));
                canvas.drawRect(0, box.top - i * 4, box.right + i * 4, box.bottom + i * 4, paint);
            }
        }
        if (here) {
            fill(line == NAV ? accent : FIELD);
            canvas.drawRect(box, paint);
            fill(accent);
            canvas.drawRect(0, box.top, 8, box.bottom, paint);
        }
        write(canvas, item.name, 111, box.centerY() + 9, LABEL, normal, Color.WHITE, 250f);
        write(canvas, String.valueOf(sizeOf(item.id)), 413, box.centerY() + 9, LABEL, normal, here ? Color.WHITE : QUIET, Paint.Align.RIGHT);
    }

    /** Which order the apps have. OK takes the next one. */
    private void drawSort(Canvas canvas) {
        RectF box = where(SORT, 0);
        boolean here = line == SORT;
        if (here) drawGlow(canvas, box, 5);
        fill(FIELD);
        canvas.drawRect(box, paint);
        if (here) drawFrame(canvas, box, 5);
        write(canvas, say(ORDERS[facts.order]), box.left + 26, box.centerY() + 9, LABEL, normal, Color.WHITE, 300f);
        stroke(Color.WHITE, 2.5f);
        canvas.drawLine(box.right - 50, box.centerY() - 6, box.right - 38, box.centerY() + 6, paint);
        canvas.drawLine(box.right - 38, box.centerY() + 6, box.right - 26, box.centerY() - 6, paint);
    }

    private void drawStorage(Canvas canvas) {
        float used = 1 - facts.free / (float) facts.space;
        write(canvas, say(R.string.all_storage), 111, 942, LABEL, normal, Color.WHITE, 220f);
        write(canvas, getContext().getString(R.string.free, Facts.size(facts.free)), 111, 977, 24, normal, QUIET, 220f);
        box.set(345, 912, 411, 978);
        stroke(FIELD, 5);
        canvas.drawOval(box, paint);
        stroke(light, 5);
        canvas.drawArc(box, -90, 360 * used, false, paint);
        write(canvas, Math.round(100 * used) + "%", 378, 951, 18, normal, Color.WHITE, Paint.Align.CENTER);
    }

    /** An achievement or a settings page, with a line that tells more. */
    private void drawWide(Canvas canvas, RectF box, Apps.Item item, boolean here) {
        Goal goal = null;
        for (Goal one : goals) if (one.item == item) goal = one;
        fill(here ? accent : FIELD);
        canvas.drawRect(box, paint);
        float x = box.left + 92, wide = box.right - x - 16;
        int quiet = here ? 0xFFE8E8E8 : QUIET;
        drawIcon(canvas, goal == null ? iconOf(item) : R.drawable.line_trophy, box.left + 46, box.centerY(), 50, goal == null || goal.earned || here ? Color.WHITE : 0xFF777777);
        String[] about = abouts.get(item);
        if (about == null) {
            text.setTypeface(normal);
            text.setTextSize(20);
            abouts.put(item, about = wrap(goal == null ? factOf(item) : item.about, wide, goal == null ? 2 : 1));
        }
        for (int i = 0; i < about.length; i++) write(canvas, about[i], x, box.top + 74 + 26 * i, 20, normal, quiet, Paint.Align.LEFT);
        if (goal != null) {
            wide -= 16 + write(canvas, goal.points, box.right - 16, box.top + 43, 24, bold, Color.WHITE, Paint.Align.RIGHT);
            write(canvas, goal.state, x, box.top + 100, 20, normal, quiet, wide);
            fill(0x40FFFFFF);
            canvas.drawRect(box.left, box.bottom - 6, box.right, box.bottom, paint);
            fill(here ? Color.WHITE : light);
            canvas.drawRect(box.left, box.bottom - 6, box.left + box.width() * goal.progress, box.bottom, paint);
        }
        write(canvas, item.name, x, box.top + 43, 24, normal, Color.WHITE, wide);
    }

    // ---- Coming and going ----

    @Override
    void drawGone(Canvas canvas, float width, float gone) {
        drawLaunch(canvas, width, gone);
    }

    private Bitmap picture(Apps.Item app, int wide, int high) {
        Map<Integer, Bitmap> made = pictures.computeIfAbsent(app, one -> new HashMap<>());
        Bitmap picture = made.get(wide);
        if (picture == null) {
            // On a card it is a bit higher, because there are words below it
            int up = wide > high ? 44 : 0;
            picture = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
            drawPicture(new Canvas(picture), app.picture.bitmap, softColours(app.picture.bitmap, wide / (float) (high + up)), 0, -up, wide, high, up > 0 ? 0.42f : 0.62f, 0.5f);
            made.put(wide, picture);
        }
        return picture;
    }
}
