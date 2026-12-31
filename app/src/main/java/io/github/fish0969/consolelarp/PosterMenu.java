package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.provider.Settings;
import android.text.format.DateFormat;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Apps as high posters, the last one is wide, with its picture and colours behind everything. Below them are cards with
 * news, achievements or settings, and at the bottom a black bar tells what the buttons do. Up opens a menu on the left
 * side with a page for all apps, one for achievements and one for settings.
 */
final class PosterMenu extends ScoreMenu {

    // Looks: change these freely
    private static final int BASE = 0xFF152534, FLOOR_LEFT = 0xFF20333F, FLOOR_RIGHT = 0xFF17232F, DEEP = 0xFF0D131A;
    private static final int QUIET = 0xFF8F989F, FRAME = 0xFFAEB4B9, PILL = 0xFF455360, PLATE = 0xFF2C3C4A, CHOSEN = 0xFF3D4754;
    private static final int BLUE = 0xFF1A9FFF, UPDATE = 0xFF67A6D8, CREAM = 0xFFF1DBB0, GREEN = 0xFF59BF40, BADGE = 0xFF226C3B;
    private static final int DARK = 0xFF0E141B, PANEL = 0xFF23262E, PALE = 0xFFDCDEDF, FAINT = 0xFF8B929A;
    /** The icon and the colour of every achievement, in the order of the rules in Facts. */
    private static final int[][] BADGES = {{R.drawable.line_play, 0xFF3DDC84}, {R.drawable.line_library, 0xFF4FA3FF}, {R.drawable.line_clock, 0xFFFFB238},
            {R.drawable.page_dream, 0xFF8C7BFF}, {R.drawable.line_bell, 0xFFFF7A59}, {R.drawable.icon_network, 0xFF25C2D6}, {R.drawable.line_folder, 0xFFE5C04B},
            {R.drawable.line_style, 0xFFF06BB2}, {R.drawable.line_remote, 0xFFE8504F}, {R.drawable.line_friends, 0xFF7FD34E}, {R.drawable.line_star, 0xFFFFC93C},
            {R.drawable.line_crown, 0xFFB9D7F0}};
    // The first page
    private static final float LEFT = 54, ROW_Y = 139, HIGH = 363, WIDE = 243, FIRST = 776, GAP = 17, TITLE = 31;
    private static final float FLOOR_Y = 600, TABS_Y = 641, CARD_Y = 725, CARD_WIDE = 427, CARD_HIGH = 240, CARD_STEP = 444.5f, CARD_ALL = 366;
    /** How far the first page goes up, so that the cards can be seen whole. */
    private static final float SCROLL = 84;
    private static final float FOOT_Y = 1023;
    // The other pages
    private static final float SIDE = 420, SIDE_Y = 96, SIDE_STEP = 80, GRID_Y = 200, GRID_STEP = 438, GRID_GAP = 57;
    private static final float GOAL_Y = 176, GOAL_STEP = 170, GOAL_HIGH = 154, PAGE_Y = 150, PAGE_STEP = 68, PAGE_WIDE = 600;
    private static final int MOST_ROW = 12;

    private static final int ROW = 0, TABS = 1, CARDS = 2, MENU = 3, SECTIONS = 4, GRID = 5;
    /** The pages. The last three are all in the line GRID. */
    private static final int HOME = 0, LIBRARY = 1, GOALS = 2, PAGES = 3;
    private static final String TO_HOME = "own:home", TO_LIBRARY = "own:library", TO_SETTINGS = "own:settings", NEW = "own:new", KIND = "own:kind-";

    /** How the picture of an app becomes a high poster. The pictures of apps for a TV are wide, often a small logo on one colour. */
    private static final class Poster {
        /** The colour around the logo, how much larger it gets, and where its middle is in the picture, from 0 to 1. */
        int back;
        float zoom, x, y;
        /** For the others: the colours of its edges, which fill the poster above and below it. Null when there is only a logo. */
        final Bitmap soft;
        /** The own colour of the app, dark, below the logo. */
        final Bitmap shade = Bitmap.createBitmap(1, 64, Bitmap.Config.ARGB_8888);
        /** The own colour of the app. */
        final int colour;

        Poster(Bitmap picture) {
            int wide = 48, high = Math.max(8, 48 * picture.getHeight() / picture.getWidth());
            int[] dots = new int[wide * high];
            Bitmap.createScaledBitmap(picture, wide, high, true).getPixels(dots, 0, wide, 0, 0, wide, high);
            back = dots[wide + 1];
            boolean plain = isBanner(picture) && Color.alpha(back) > 250;
            int left = wide, top = high, right = 0, bottom = 0;
            float red = 0, green = 0, blue = 0, all = 0.01f;
            for (int i = 0; i < dots.length; i++) {
                int dot = dots[i], x = i % wide, y = i / wide, r = Color.red(dot), g = Color.green(dot), b = Color.blue(dot);
                // Strong colours count more: the green of a logo and not the black around it
                float weight = (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b))) * Color.alpha(dot) / 65025f;
                red += r * weight;
                green += g * weight;
                blue += b * weight;
                all += weight;
                int other = Math.abs(r - Color.red(back)) + Math.abs(g - Color.green(back)) + Math.abs(b - Color.blue(back));
                if (other < 45) continue;
                left = Math.min(left, x);
                right = Math.max(right, x + 1);
                top = Math.min(top, y);
                bottom = Math.max(bottom, y + 1);
            }
            colour = all < 0.02f * dots.length ? 0xFF56636F : Color.rgb((int) (red / all), (int) (green / all), (int) (blue / all));
            plain &= left > 1 && top > 1 && right < wide - 1 && bottom < high - 1 && right > left;
            soft = plain ? null : softColours(picture, WIDE / HIGH);
            x = (left + right) / 2f / wide;
            y = (top + bottom) / 2f / high;
            zoom = plain ? Math.min(2.4f, Math.min(0.84f * wide / (right - left), 0.5f * HIGH / WIDE * wide / (bottom - top))) : 1;
            int dark = blend(Color.BLACK, colour, 0.42f) & 0xFFFFFF;
            cover(new Canvas(shade), 1, 64, new LinearGradient(0, 36, 0, 64, dark, dark | 0xF0000000, Shader.TileMode.CLAMP), null);
        }
    }

    private final Typeface bold, heavy;
    private final Map<String, Integer> icons;
    private final Bitmap floor = Bitmap.createBitmap(64, 1, Bitmap.Config.ARGB_8888), night = Bitmap.createBitmap(1, 64, Bitmap.Config.ARGB_8888);

    private List<Apps.Column> columns = new ArrayList<>();
    private final List<Apps.Item> recent = new ArrayList<>(), pages = new ArrayList<>();
    private final Map<Apps.Item, Poster> posters = new HashMap<>();
    /** When every achievement was unlocked, in words. Empty for the others. */
    private final List<String> dates = new ArrayList<>();
    /** The numbers behind the names of the tabs, and how wide the tabs are. */
    private final Map<Apps.Item, String> counts = new HashMap<>();
    private final Map<Apps.Item, Float> tabWides = new HashMap<>();
    private Apps.Item store;

    private int page = HOME;
    /** The line where the menu on the left was opened. */
    private int from = ROW;
    private float menu, scroll, gridScroll;
    /** From 0 to 1 after something else was chosen, and after another page was opened. */
    private float fresh = 1, turned = 1;
    private final RectF at = new RectF(), at2 = new RectF();
    private final Path triangle = new Path();
    /** The picture behind everything, the one before it, and how much of the new one is seen. */
    private Apps.Item artOf;
    private Bitmap art, artBefore;
    private float artSeen = 1;
    /** The settings page on the right side, with its words already cut into lines. */
    private Apps.Item told;
    private String[] toldLines;

    PosterMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        bold = Typeface.createFromAsset(context.getAssets(), "selawik-semibold.ttf");
        heavy = Typeface.createFromAsset(context.getAssets(), "selawik-bold.ttf");
        icons = loadPageIcons();
        for (int icon : new int[]{R.drawable.line_library, R.drawable.line_settings, R.drawable.line_network, R.drawable.line_wired,
                R.drawable.line_offline, R.drawable.icon_home}) loadIcon(icon);
        for (int[] badge : BADGES) loadIcon(badge[0]);
        cover(new Canvas(floor), 64, 1, new LinearGradient(0, 0, 64, 0, FLOOR_LEFT, FLOOR_RIGHT, Shader.TileMode.CLAMP), null);
        cover(new Canvas(night), 1, 64, new LinearGradient(0, 0, 0, 64, 0xFF2B5B86, 0xFF14283C, Shader.TileMode.CLAMP), null);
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
        String tab = first ? NEW : lines.get(TABS).get(before[TABS]).id, open = first ? TO_LIBRARY : lines.get(SECTIONS).get(before[SECTIONS]).id;
        List<Apps.Item> all = new ArrayList<>();
        recent.clear();
        pages.clear();
        store = artOf = null;
        for (Apps.Column column : columns) {
            for (Apps.Item item : column.items) {
                all.add(item);
                if (item.about == null) recent.add(item);
                else pages.add(item.id.equals(Settings.ACTION_SETTINGS) ? 0 : pages.size(), item);
                if (item.id.equals(Apps.STORE)) store = item;
            }
        }
        posters.keySet().retainAll(recent);
        recent.sort((a, b) -> facts.compare(a.id, a.name, b.id, b.name));
        prepare(all);
        dates.clear();
        for (Facts.Trophy trophy : facts.trophies) {
            Date when = new Date(trophy.earned);
            dates.add(trophy.earned == 0 ? "" : say(R.string.unlocked) + " " + DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "yMMMd"), when)
                    + ", " + DateFormat.getTimeFormat(getContext()).format(when));
        }

        List<List<Apps.Item>> loaded = new ArrayList<>();
        Apps.Item library = ShelfMenu.own(TO_LIBRARY, say(R.string.library)), settings = ShelfMenu.own(TO_SETTINGS, say(R.string.column_settings));
        List<Apps.Item> row = new ArrayList<>(recent.subList(0, Math.min(MOST_ROW, recent.size())));
        row.add(library);
        loaded.add(row);
        List<Apps.Item> tabs = new ArrayList<>();
        tabs.add(ShelfMenu.own(NEW, say(R.string.whats_new)));
        tabs.add(card);
        if (!pages.isEmpty()) tabs.add(settings);
        loaded.add(tabs);
        int tabPlace = find(tabs, tab);
        loaded.add(cardsOf(tabs.get(tabPlace).id));
        List<Apps.Item> side = new ArrayList<>();
        side.add(ShelfMenu.own(TO_HOME, say(R.string.column_home)));
        side.add(library);
        if (store != null) side.add(store);
        side.add(card);
        for (Apps.Item item : pages) if (item.id.equals(Settings.ACTION_WIFI_SETTINGS)) side.add(item);
        if (!pages.isEmpty()) side.add(settings);
        loaded.add(side);
        List<Apps.Item> sections = new ArrayList<>();
        sections.add(ShelfMenu.own(TO_LIBRARY, say(R.string.all_kinds)));
        counts.clear();
        tabWides.clear();
        counts.put(card, String.valueOf(Facts.earned(facts.trophies).size()));
        counts.put(sections.get(0), String.valueOf(recent.size()));
        for (Apps.Column column : columns) {
            int apps = 0;
            for (Apps.Item item : column.items) if (item.about == null) apps++;
            if (apps == 0) continue;
            Apps.Item section = ShelfMenu.own(KIND + column.kind, column.name);
            sections.add(section);
            counts.put(section, String.valueOf(apps));
        }
        loaded.add(sections);
        int sectionPlace = find(sections, open);
        loaded.add(gridOf(sections.get(sectionPlace).id));

        setMenu(loaded, ROW, -1, stayOn);
        // The other lines stay where they were too, as far as they still go
        for (int i = 0; i <= GRID && !first; i++) {
            if (i != line) placePosition[i] = place[i] = Math.max(0, Math.min(before[i], lines.get(i).size() - 1));
        }
        if (line != TABS) placePosition[TABS] = place[TABS] = tabPlace;
        if (line != SECTIONS) placePosition[SECTIONS] = place[SECTIONS] = sectionPlace;
        if (line <= CARDS) page = HOME;
        else if (line == SECTIONS) page = LIBRARY;
        showArt();
        artSeen = 1;
    }

    private static int find(List<Apps.Item> items, String id) {
        for (int i = 0; i < items.size(); i++) if (items.get(i).id.equals(id)) return i;
        return 0;
    }

    private List<Apps.Item> cardsOf(String tab) {
        if (tab.equals(NEW)) return new ArrayList<>(news);
        if (tab.equals(TO_SETTINGS)) return new ArrayList<>(pages);
        return sortedGoals(false);
    }

    /** The unlocked ones with the newest first, and the locked ones with those first that are nearly there. */
    private List<Apps.Item> sortedGoals(boolean unlockedFirst) {
        List<Apps.Item> done = new ArrayList<>(), near = new ArrayList<>();
        for (Goal goal : goals) (goal.earned ? done : near).add(goal.item);
        done.sort((a, b) -> Long.compare(facts.trophies.get(number(b)).earned, facts.trophies.get(number(a)).earned));
        near.sort((a, b) -> Float.compare(goal(b).progress, goal(a).progress));
        List<Apps.Item> list = unlockedFirst ? done : near;
        list.addAll(unlockedFirst ? near : done);
        return list;
    }

    /** What is on the page that is open now. */
    private List<Apps.Item> gridOf(String section) {
        List<Apps.Item> list = new ArrayList<>();
        if (page == PAGES) list.addAll(pages);
        if (page == GOALS) list.addAll(sortedGoals(true));
        if (page != LIBRARY) return list;
        for (Apps.Item app : recent) if (section.equals(TO_LIBRARY) || section.equals(KIND + kind(app))) list.add(app);
        return list;
    }

    private int kind(Apps.Item app) {
        for (Apps.Column column : columns) if (column.items.contains(app)) return column.kind;
        return Apps.APPS;
    }

    private static int number(Apps.Item goal) {
        return Integer.parseInt(goal.id.substring(ACHIEVEMENTS.length() - 1));
    }

    private Goal goal(Apps.Item item) {
        return goals.get(number(item));
    }

    // ---- Places on the screen ----

    private static float rowLeft(int i) {
        return i == 0 ? LEFT : LEFT + FIRST + GAP + (i - 1) * (WIDE + GAP);
    }

    private static float rowWide(int i) {
        return i == 0 ? FIRST : WIDE;
    }

    private static float left(int line, int i) {
        return line == ROW ? rowLeft(i) : LEFT + i * CARD_STEP;
    }

    private static float wide(int line, int i) {
        return line == ROW ? rowWide(i) : CARD_WIDE;
    }

    /** Where something is in the row of apps, on the cards or in the grid. Always the same box, so it has to be read at once. */
    private RectF where(int line, int i) {
        if (line == GRID) {
            int across = across();
            float step = across == 1 ? 0 : (width() - 2 * 58 - WIDE) / (across - 1), x = 58 + i % across * step, y = GRID_Y + i / across * GRID_STEP - gridScroll;
            at.set(x, y, x + WIDE, y + HIGH);
        } else {
            // The chosen one is in the middle, but there is never anything empty at the ends
            int last = lines.get(line).size() - 1, whole = (int) placePosition[line], next = Math.min(last, whole + 1);
            float middle = mix(left(line, whole) + wide(line, whole) / 2, left(line, next) + wide(line, next) / 2, placePosition[line] - whole);
            float aside = Math.max(0, Math.min(middle - width() / 2, left(line, last) + wide(line, last) + LEFT - width()));
            float x = left(line, i) - aside;
            if (line == ROW && options.carried != 0) {
                // The app that is moved glides, and the one that it changed places with goes to the other side
                int other = place[ROW] - (options.carried < 0 ? -1 : 1);
                float step = other < 0 || other > last ? 0 : Math.abs(rowLeft(place[ROW]) - rowLeft(other));
                if (i == place[ROW]) x -= options.carried * step;
                else if (i == other) x += options.carried * step;
            }
            at.set(x, line == ROW ? ROW_Y : CARD_Y, x + wide(line, i), line == ROW ? ROW_Y + HIGH : CARD_Y + CARD_ALL);
        }
        if (isChosen(line, i)) {
            float more = (line == ROW && i == 0 || line == CARDS ? 0.015f : 0.0535f) * fresh;
            at.inset(-at.width() * more, -at.height() * more);
        }
        return at;
    }

    private int across() {
        return Math.max(1, (int) ((width() - 2 * 58 + GRID_GAP) / (WIDE + GRID_GAP)));
    }

    private boolean isChosen(int line, int i) {
        return line == this.line && i == place[line];
    }

    // ---- Remote control ----

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        int here = place[line];
        switch (line) {
            case MENU:
                if (x > 0) choose(from, place[from]);
                else choose(MENU, here + y);
                break;
            case ROW:
                if (y < 0 || x < 0 && here == 0) openMenu();
                else choose(line + y, y == 0 ? here + x : place[line + y]);
                break;
            case TABS:
            case SECTIONS:
                if (y != 0) {
                    if (y < 0 && line == SECTIONS) openMenu();
                    else choose(line + y, place[line + y]);
                } else if (x < 0 && here == 0) {
                    openMenu();
                } else if (here + x < lines.get(line).size()) {
                    choose(line, here + x);
                    int below = line + 1;
                    lines.set(below, line == TABS ? cardsOf(chosen().id) : gridOf(chosen().id));
                    placePosition[below] = place[below] = 0;
                    gridScroll = 0;
                }
                break;
            case CARDS:
                if (y < 0) choose(TABS, place[TABS]);
                else if (x < 0 && here == 0) openMenu();
                else if (y == 0) choose(CARDS, here + x);
                break;
            default:
                int across = page == LIBRARY ? across() : 1, to = here + x + y * across, last = lines.get(GRID).size() - 1;
                if (x < 0 && here % across == 0) openMenu();
                else if (y < 0 && to < 0 && page == LIBRARY) choose(SECTIONS, place[SECTIONS]);
                else if (y < 0 && to < 0) openMenu();
                else if (x > 0 && here % across == across - 1) return;
                // The last row can be shorter than the others
                else if (to <= last || y > 0 && here / across < last / across) choose(GRID, Math.min(to, last));
        }
    }

    private void choose(int newLine, int newPlace) {
        if (lines.get(newLine).isEmpty()) return;
        newPlace = Math.max(0, Math.min(lines.get(newLine).size() - 1, newPlace));
        if (newLine == line && newPlace == place[line]) return;
        line = newLine;
        place[line] = newPlace;
        fresh = 0;
        changed();
    }

    private void openMenu() {
        from = line;
        choose(MENU, find(lines.get(MENU), page == HOME ? TO_HOME : page == LIBRARY ? TO_LIBRARY : page == GOALS ? ACHIEVEMENTS : TO_SETTINGS));
        placePosition[MENU] = place[MENU];
    }

    private void openPage(int newPage, String stayOn) {
        if (newPage != page) turned = 0;
        page = newPage;
        if (page == HOME) {
            choose(ROW, place[ROW]);
            return;
        }
        List<Apps.Item> list = gridOf(lines.get(SECTIONS).get(place[SECTIONS]).id);
        lines.set(GRID, list);
        placePosition[GRID] = place[GRID] = find(list, stayOn);
        gridScroll = gridGoal();
        if (list.isEmpty()) choose(page == LIBRARY ? SECTIONS : MENU, 0);
        else choose(GRID, place[GRID]);
    }

    @Override
    String lineName() {
        switch (line) {
            case ROW: return say(R.string.recent_apps);
            case CARDS: return lines.get(TABS).get(place[TABS]).name;
            case MENU: return say(R.string.menu);
            case GRID: return page == LIBRARY ? lines.get(SECTIONS).get(place[SECTIONS]).name : say(page == GOALS ? R.string.achievements : R.string.column_settings);
            default: return null;
        }
    }

    @Override
    void press() {
        if (lines.isEmpty()) return;
        String id = chosen().id;
        if (line == TABS || line == SECTIONS) go(0, 1);
        else if (!id.startsWith("own:")) launch(chosen());
        else if (id.equals(TO_HOME)) openPage(HOME, null);
        else if (id.equals(TO_LIBRARY)) openPage(LIBRARY, null);
        else if (id.equals(TO_SETTINGS)) openPage(PAGES, null);
        else if (page != GOALS || line == MENU) openPage(GOALS, id);
    }

    @Override
    boolean back() {
        if (lines.isEmpty()) return false;
        if (line == MENU && !lines.get(from).isEmpty()) choose(from, place[from]);
        else if (page != HOME) openPage(HOME, null);
        else if (line != ROW) choose(ROW, place[ROW]);
        else return false;
        return true;
    }

    @Override
    boolean canArrange() {
        return !lines.isEmpty() && (line == ROW || line == GRID) && isApp(chosen());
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
        float down = (line == MENU ? from : line) == CARDS ? SCROLL : 0, side = line == MENU ? 1 : 0, grid = gridGoal();
        scroll = Motion.approach(scroll, down, seconds);
        menu = Motion.approach(menu, side, seconds);
        gridScroll = Motion.approach(gridScroll, grid, seconds);
        fresh = Math.min(1, fresh + seconds * 7);
        turned = Math.min(1, turned + seconds * 4);
        artSeen = Math.min(1, artSeen + seconds * 3);
        // Making it takes some time, so not for every app that somebody only passes
        if (fresh == 1) showArt();
        return moving || scroll != down || menu != side || gridScroll != grid || fresh < 1 || turned < 1 || artSeen < 1;
    }

    /** The chosen one is in the middle, as far as the page goes. */
    private float gridGoal() {
        int across = page == LIBRARY ? across() : 1, rows = (lines.get(GRID).size() + across - 1) / across;
        float top = page == LIBRARY ? GRID_Y : page == GOALS ? GOAL_Y : PAGE_Y, step = page == LIBRARY ? GRID_STEP : page == GOALS ? GOAL_STEP : PAGE_STEP;
        return Math.max(0, Math.min(top + rows * step + 12 - FOOT_Y, (place[GRID] / across + 0.5f) * step - (FOOT_Y - top) / 2));
    }

    /** The picture of the chosen app comes slowly behind everything. Without an app the last one stays. */
    private void showArt() {
        Apps.Item app = line == ROW && isApp(chosen()) ? chosen() : artOf != null || recent.isEmpty() ? artOf : recent.get(0);
        if (app == artOf) return;
        artOf = app;
        artBefore = art;
        art = drawArt(app.picture.bitmap);
        artSeen = 0;
    }

    /** Small, because it is only seen soft: the colours of the app, its picture large on the right side, and dark edges. */
    private static Bitmap drawArt(Bitmap picture) {
        Bitmap bitmap = Bitmap.createBitmap(480, 150, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint faint = new Paint(Paint.FILTER_BITMAP_FLAG);
        canvas.drawColor(BASE);
        faint.setAlpha(105);
        canvas.drawBitmap(coloursOf(picture), null, new RectF(-60, -30, 540, 190), faint);
        Bitmap large = Bitmap.createBitmap(480, 150, Bitmap.Config.ARGB_8888);
        Canvas soft = new Canvas(large);
        float half = 200f * picture.getHeight() / picture.getWidth();
        soft.drawBitmap(picture, null, new RectF(110, 60 - half, 510, 60 + half), new Paint(Paint.FILTER_BITMAP_FLAG));
        cover(soft, 480, 150, new LinearGradient(110, 0, 330, 0, 0, Color.BLACK, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN);
        faint.setAlpha(62);
        canvas.drawBitmap(large, 0, 0, faint);
        cover(canvas, 480, 150, new LinearGradient(0, 80, 0, 150, BASE & 0xFFFFFF, BASE & 0xFFFFFF | 0xD0000000, Shader.TileMode.CLAMP), null);
        cover(canvas, 480, 150, new LinearGradient(0, 0, 0, 45, 0x70000000, 0, Shader.TileMode.CLAMP), null);
        return bitmap;
    }

    // ---- Drawing ----

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        // Only where it is seen: a page covers all of it, and the art of an app the upper part
        boolean covered = turned == 1 && !lines.isEmpty();
        fill(BASE);
        if (!covered || page == HOME) canvas.drawRect(0, covered && art != null && artSeen == 1 ? FLOOR_Y - scroll - 3 : 0, width, 1080, paint);
        if (lines.isEmpty()) return;
        int layer = turned < 1 ? canvas.saveLayerAlpha(0, 0, width, 1080, (int) (255 * ease(turned))) : -1;
        if (page == HOME) drawHome(canvas, width);
        else drawPage(canvas, width);
        if (layer >= 0) canvas.restoreToCount(layer);
        drawStatus(canvas, width);
        if (menu > 0) drawSide(canvas, width);
        drawFoot(canvas, width);
        if (options.seen > 0) drawSheet(canvas, width, 4, 0xFF23303C, Color.WHITE, QUIET, BLUE);
    }

    /** Capital letters with some space between them. @return how wide they are */
    private float caps(Canvas canvas, String words, float x, float y, float size, int colour, Paint.Align align) {
        text.setLetterSpacing(0.05f);
        float wide = write(canvas, words.toUpperCase(), x, y, size, heavy, colour, align);
        text.setLetterSpacing(0);
        return wide;
    }

    private float capsWide(String words, float size) {
        text.setTypeface(heavy);
        text.setTextSize(size);
        text.setLetterSpacing(0.05f);
        float wide = text.measureText(words.toUpperCase());
        text.setLetterSpacing(0);
        return wide;
    }

    private void drawArt(Canvas canvas, float width, float high) {
        fill(Color.WHITE);
        if (artBefore != null && artSeen < 1) drawInto(canvas, artBefore, 0, 0, width, high);
        fill(fade(Color.WHITE, artSeen));
        if (art != null) drawInto(canvas, art, 0, 0, width, high);
    }

    private void drawFrame(Canvas canvas, RectF box) {
        stroke(fade(FRAME, fresh), 3);
        canvas.drawRect(box.left - 2.5f, box.top - 2.5f, box.right + 2.5f, box.bottom + 2.5f, paint);
    }

    private void drawPoster(Canvas canvas, Apps.Item item, RectF box) {
        Bitmap picture = item.picture == null ? null : item.picture.bitmap;
        if (picture == null) {
            fill(PLATE);
            canvas.drawRect(box, paint);
            drawIcon(canvas, R.drawable.line_library, box.centerX(), box.centerY() - 24, 84, Color.WHITE);
            write(canvas, item.name, box.centerX(), box.centerY() + 66, 25, bold, Color.WHITE, Paint.Align.CENTER);
            return;
        }
        Poster poster = posters.get(item);
        if (poster == null) posters.put(item, poster = new Poster(picture));
        if (box.width() < box.height()) {
            if (poster.soft == null) {
                // Its logo alone, as large as the poster allows, on the colour that is around it
                float wide = box.width() * poster.zoom, high = wide * picture.getHeight() / picture.getWidth();
                float x = box.centerX() - poster.x * wide, y = box.top + 0.46f * box.height() - poster.y * high;
                canvas.save();
                canvas.clipRect(box);
                fill(poster.back);
                canvas.drawRect(box, paint);
                fill(Color.WHITE);
                drawInto(canvas, picture, x, y, x + wide, y + high);
                canvas.restore();
            } else {
                drawPicture(canvas, picture, poster.soft, box.left, box.top, box.right, box.bottom, 0.44f, 0.43f);
            }
            fill(Color.WHITE);
            drawInto(canvas, poster.shade, box.left, box.top, box.right, box.bottom);
            // A wide picture has the name on it already
            if (isBanner(picture)) return;
            text.setTypeface(bold);
            text.setTextSize(25);
            write(canvas, shorten(item.name, box.width() - 24), box.centerX(), box.bottom - 26, 25, bold, Color.WHITE, Paint.Align.CENTER);
            return;
        }
        if (!isBanner(picture)) {
            drawPicture(canvas, picture, poster.soft, box.left, box.top, box.right, box.bottom, 0.6f, 0.5f);
            return;
        }
        // A wide one is filled by the picture, a bit of it is cut off at the top and at the bottom
        float half = box.width() * picture.getHeight() / picture.getWidth() / 2;
        canvas.save();
        canvas.clipRect(box);
        fill(Color.WHITE);
        drawInto(canvas, picture, box.left, box.centerY() - half, box.right, box.centerY() + half);
        canvas.restore();
    }

    private void drawHome(Canvas canvas, float width) {
        canvas.save();
        canvas.translate(0, -scroll);
        drawArt(canvas, width, FLOOR_Y);
        fill(Color.WHITE);
        drawInto(canvas, floor, 0, FLOOR_Y, width, 1080 + SCROLL);
        write(canvas, say(R.string.recent_apps), LEFT, 108, TITLE, heavy, fade(Color.WHITE, 1 - scroll / SCROLL), Paint.Align.LEFT);

        List<Apps.Item> row = lines.get(ROW);
        for (int n = 0; n <= row.size(); n++) {
            // The chosen one is the last, because it lies over the others
            int i = n < row.size() ? n : place[ROW];
            if (n == place[ROW]) continue;
            Apps.Item item = row.get(i);
            RectF box = where(ROW, i);
            if (box.right < 0 || box.left > width) continue;
            drawPoster(canvas, item, box);
            if (isNew(item)) {
                float half = capsWide(say(R.string.new_to_library), 14) / 2 + 17;
                fill(BLUE);
                canvas.drawRect(box.centerX() - half, box.top - 3, box.centerX() + half, box.top + 32, paint);
                caps(canvas, say(R.string.new_to_library), box.centerX(), box.top + 20, 14, Color.WHITE, Paint.Align.CENTER);
            }
            if (!isChosen(ROW, i)) continue;
            drawFrame(canvas, box);
            if (options.carrying) drawArrows(canvas, box.left, box.right, box.centerY(), BLUE);
            if (!isApp(item)) continue;
            float x = box.left + 7;
            long last = facts.app(item.id).last;
            write(canvas, item.name, x, 549, 27, heavy, fade(Color.WHITE, fresh), Math.min(FIRST, width - x - 30));
            fill(fade(GREEN, fresh));
            triangle.rewind();
            triangle.moveTo(x + 2, 560);
            triangle.lineTo(x + 14, 566.5f);
            triangle.lineTo(x + 2, 573);
            triangle.close();
            canvas.drawPath(triangle, paint);
            caps(canvas, say(R.string.last_opened) + ": " + ago(last), x + 25, 573, 17, fade(QUIET, fresh), Paint.Align.LEFT);
        }

        drawTabs(canvas, TABS, TABS_Y);
        List<Apps.Item> cards = lines.get(CARDS);
        if (cards.isEmpty()) write(canvas, say(R.string.whats_new_none), width / 2, 800, 26, normal, QUIET, Paint.Align.CENTER);
        for (int i = 0; i < cards.size(); i++) {
            RectF box = where(CARDS, i);
            if (box.right > 0 && box.left < width) drawCard(canvas, i, cards.get(i), box);
        }
        canvas.restore();
    }

    private boolean isNew(Apps.Item item) {
        for (Facts.News one : facts.news) if (one.added && one.id.equals(item.id)) return true;
        return false;
    }

    /** Words side by side in the middle, the chosen one on a pill. Behind them can be a number. */
    private void drawTabs(Canvas canvas, int line, float y) {
        List<Apps.Item> tabs = lines.get(line);
        float all = 0, x = width() / 2, pillLeft = 0, pillRight = 0;
        for (Apps.Item tab : tabs) all += tabWide(tab);
        x -= all / 2;
        for (int i = 0; i < tabs.size(); i++) {
            float seen = close(i, placePosition[line]), wide = tabWide(tabs.get(i));
            pillLeft += seen * x;
            pillRight += seen * (x + wide);
            x += wide;
        }
        boolean here = line == this.line;
        fill(here ? 0xFFDDE2E6 : page == HOME ? PILL : 0xFF363B3F);
        canvas.drawRoundRect(pillLeft, y - 24, pillRight, y + 24, 24, 24, paint);
        x = width() / 2 - all / 2;
        for (int i = 0; i < tabs.size(); i++) {
            int colour = here && i == place[line] ? 0xFF1B232B : i == place[line] ? Color.WHITE : 0xFFD5D9DC;
            float end = x + 23 + caps(canvas, tabs.get(i).name, x + 23, y + 6, 17, colour, Paint.Align.LEFT);
            String count = counts.get(tabs.get(i));
            if (tabs.get(i) == card) {
                fill(BADGE);
                canvas.drawRoundRect(end + 12, y - 16, end + 58 + capsWide(count, 17), y + 16, 16, 16, paint);
                drawIcon(canvas, R.drawable.line_trophy, end + 32, y, 21, 0xFF8FD6A2);
                caps(canvas, count, end + 48, y + 6, 17, 0xFFB9E8C5, Paint.Align.LEFT);
            } else if (count != null) {
                caps(canvas, count, end + 13, y + 6, 17, QUIET, Paint.Align.LEFT);
            }
            x += tabWide(tabs.get(i));
        }
    }

    private float tabWide(Apps.Item tab) {
        Float wide = tabWides.get(tab);
        if (wide != null) return wide;
        String count = counts.get(tab);
        wide = 46 + capsWide(tab.name, 17) + (count == null ? 0 : capsWide(count, 17) + (tab == card ? 58 : 13));
        tabWides.put(tab, wide);
        return wide;
    }

    /** News, an achievement or a settings page: a picture with some words above and below it. */
    private void drawCard(Canvas canvas, int i, Apps.Item item, RectF box) {
        float size = box.width() / CARD_WIDE, middle = box.top + CARD_HIGH * size, x = box.left + 14;
        String label, small, line;
        fill(PLATE);
        canvas.drawRect(box, paint);
        at2.set(box.left, box.top, box.right, middle);
        boolean app = item.picture != null && item.about == null, cream = false;
        if (app) {
            small = newsLines.get(i);
            label = small.substring(0, Math.max(0, small.indexOf(':')));
            cream = label.equals(say(R.string.installed));
            Facts.App about = facts.app(item.id);
            line = about.version.isEmpty() ? Facts.size(about.size) : say(R.string.version) + " " + about.version;
            drawPoster(canvas, item, at2);
        } else {
            fill(Color.WHITE);
            drawInto(canvas, night, at2.left, at2.top, at2.right, at2.bottom);
            if (item.about != null && !item.id.startsWith("own:")) {
                label = say(R.string.column_settings);
                small = factOf(item);
                line = "";
                drawIcon(canvas, icons.containsKey(item.id) ? icons.get(item.id) : R.drawable.line_settings, at2.centerX(), at2.centerY(), 108, Color.WHITE);
            } else {
                Goal goal = goal(item);
                cream = goal.earned;
                label = goal.state;
                small = goal.earned ? dates.get(number(item)) : say(R.string.locked);
                line = item.about;
                drawBadge(canvas, number(item), at2.centerX(), at2.centerY(), 128 * size);
                if (!goal.earned) drawBar(canvas, box.left, middle - 6, box.right, goal.progress);
            }
        }
        caps(canvas, label, box.left, box.top - 10, 17, cream ? CREAM : UPDATE, Paint.Align.LEFT);
        write(canvas, small, x, middle + 34, 18, normal, 0xFFA3ACB3, box.width() - 28);
        write(canvas, item.name, x, middle + 72, 24, bold, Color.WHITE, box.width() - 28);
        write(canvas, line, x, middle + 104, 19, normal, 0xFFA3ACB3, box.width() - 28);
        if (isChosen(CARDS, i)) drawFrame(canvas, box);
    }

    /** The square picture of an achievement: grey while it is locked, and with golden light around the rare ones. x and y are the middle. */
    private void drawBadge(Canvas canvas, int number, float x, float y, float size) {
        boolean done = number < 0 || goals.get(number).earned, rare = done && number >= 0 && facts.trophies.get(number).grade >= Facts.GOLD;
        int colour = !done ? 0xFF6B737B : number < 0 ? BLUE : BADGES[number % BADGES.length][1];
        float half = size / 2;
        if (rare) drawLight(canvas, x, y, size * 1.7f, size * 1.7f, 0xE0F5A623);
        fill(done ? blend(Color.BLACK, colour, 0.2f) : 0xFF17191D);
        canvas.drawRect(x - half, y - half, x + half, y + half, paint);
        drawLight(canvas, x, y, size, size, fade(colour, done ? 0.55f : 0.2f));
        stroke(colour, size * 0.035f);
        half -= size * 0.05f;
        canvas.drawRect(x - half, y - half, x + half, y + half, paint);
        drawIcon(canvas, number < 0 ? R.drawable.line_trophy : BADGES[number % BADGES.length][0], x, y, size * 0.58f, done ? blend(colour, Color.WHITE, 0.72f) : colour);
    }

    private void drawBar(Canvas canvas, float left, float y, float right, float full) {
        fill(0xFF3D4450);
        canvas.drawRect(left, y, right, y + 6, paint);
        fill(BLUE);
        canvas.drawRect(left, y, mix(left, right, full), y + 6, paint);
    }

    /** The network, the battery of the remote control when it tells it, the clock and the user. */
    private void drawStatus(Canvas canvas, float width) {
        float x = width - 102;
        x -= write(canvas, clock(), x, 37, 24, bold, Color.WHITE, Paint.Align.RIGHT) + 42;
        if (facts.battery >= 0) {
            stroke(Color.WHITE, 3);
            canvas.drawRoundRect(x - 19, 18, x + 17, 38, 3, 3, paint);
            fill(Color.WHITE);
            canvas.drawRect(x + 19, 24, x + 22, 32, paint);
            fill(facts.battery < 20 ? 0xFFE05A4E : GREEN);
            canvas.drawRect(x - 15, 22, x - 15 + 28 * facts.battery / 100f, 34, paint);
            x -= 58;
        }
        drawIcon(canvas, facts.online ? facts.cable ? R.drawable.line_wired : R.drawable.line_network : R.drawable.line_offline, x, 28, 27, Color.WHITE);
        fill(0xFF2A475E);
        canvas.drawRect(width - 73, 6, width - 23, 50, paint);
        fill(facts.online ? 0xFF57CBDE : QUIET);
        canvas.drawRect(width - 28, 6, width - 23, 50, paint);
        if (!drawFace(canvas, width - 50.5f, 28, 44, false, 1)) drawIcon(canvas, R.drawable.line_user, width - 50, 29, 34, 0xFFC7D5E0);
    }

    /** The black bar at the bottom: only what the buttons do now. */
    private void drawFoot(Canvas canvas, float width) {
        fill(Color.BLACK);
        canvas.drawRect(0, FOOT_Y, width, 1080, paint);
        fill(Color.WHITE);
        canvas.drawRoundRect(44, 1036, 116, 1068, 16, 16, paint);
        stroke(Color.BLACK, 3.5f);
        canvas.drawLine(80, 1061, 80, 1044, paint);
        canvas.drawLine(80, 1044, 72.5f, 1051.5f, paint);
        canvas.drawLine(80, 1044, 87.5f, 1051.5f, paint);
        caps(canvas, say(R.string.menu), 128, 1058, 17, 0xFFC9CDD0, Paint.Align.LEFT);

        float x = width - 43;
        x -= caps(canvas, say(R.string.back), x, 1058, 17, 0xFFC9CDD0, Paint.Align.RIGHT) + 30;
        drawRoundKey(canvas, true, x);
        x -= 41;
        x -= caps(canvas, say(R.string.select), x, 1058, 17, 0xFFC9CDD0, Paint.Align.RIGHT) + 30;
        drawRoundKey(canvas, false, x);
        if (!canArrange()) return;
        x -= 41;
        x -= caps(canvas, say(R.string.options), x, 1058, 17, 0xFFC9CDD0, Paint.Align.RIGHT) + 10;
        float wide = capsWide(say(R.string.hold), 14) + 28;
        fill(Color.WHITE);
        canvas.drawRoundRect(x - wide, 1038, x, 1066, 14, 14, paint);
        caps(canvas, say(R.string.hold), x - wide / 2, 1057, 14, Color.BLACK, Paint.Align.CENTER);
    }

    private void drawRoundKey(Canvas canvas, boolean back, float x) {
        fill(Color.WHITE);
        canvas.drawCircle(x, 1052, 16.5f, paint);
        text.setTypeface(heavy);
        drawKey(canvas, back, x, 1052, back ? 17 : 16, Color.BLACK);
    }

    /** The menu that comes from the left. */
    private void drawSide(Canvas canvas, float width) {
        fill(fade(Color.BLACK, 0.6f * menu));
        canvas.drawRect(0, 0, width, FOOT_Y, paint);
        float x = -SIDE * (1 - menu);
        fill(DEEP);
        canvas.drawRect(x, 0, x + SIDE, FOOT_Y, paint);
        List<Apps.Item> side = lines.get(MENU);
        fill(CHOSEN);
        float chosen = SIDE_Y + placePosition[MENU] * SIDE_STEP;
        canvas.drawRect(x, chosen, x + SIDE, chosen + SIDE_STEP - 8, paint);
        fill(BLUE);
        canvas.drawRect(x, chosen, x + 5, chosen + SIDE_STEP - 8, paint);
        for (int i = 0; i < side.size(); i++) {
            Apps.Item item = side.get(i);
            float y = SIDE_Y + i * SIDE_STEP + 36;
            int icon = item.id.equals(TO_HOME) ? R.drawable.icon_home : item.id.equals(TO_LIBRARY) ? R.drawable.line_library
                    : item.id.equals(TO_SETTINGS) ? R.drawable.line_settings : item == card ? R.drawable.line_trophy
                    : item.about != null ? R.drawable.line_network : icons.get(Apps.STORE);
            drawIcon(canvas, icon, x + 62, y, 34, i == place[MENU] ? Color.WHITE : 0xFFB6BEC5);
            write(canvas, item == store ? say(R.string.store) : item.about != null && !item.id.startsWith("own:") ? say(R.string.column_network) : item.name, x + 108, y + 10, 28, bold, i == place[MENU] ? Color.WHITE : 0xFFB6BEC5, SIDE - 190);
            if (item == card) write(canvas, counts.get(card), x + SIDE - 34, y + 9, 24, bold, QUIET, Paint.Align.RIGHT);
        }
    }

    /** All apps, all achievements or all settings. */
    private void drawPage(Canvas canvas, float width) {
        fill(DARK);
        canvas.drawRect(0, 0, width, 1080, paint);
        List<Apps.Item> items = lines.get(GRID);
        if (page == LIBRARY && !items.isEmpty()) {
            // The colour of the chosen app shines behind it
            Poster poster = posters.get(items.get(place[GRID]));
            RectF box = where(GRID, place[GRID]);
            if (poster != null && line == GRID) drawLight(canvas, box.centerX(), box.centerY(), 1100, 900, fade(poster.colour, 0.3f * fresh));
        }
        write(canvas, say(page == LIBRARY ? R.string.library : page == GOALS ? R.string.my_achievements : R.string.column_settings), LEFT, page == LIBRARY ? 42 : page == GOALS ? 128 : 108,
                page == LIBRARY ? 26 : TITLE, page == LIBRARY ? bold : heavy, page == GOALS ? PALE : Color.WHITE, Paint.Align.LEFT);
        if (page == LIBRARY) drawTabs(canvas, SECTIONS, 126);
        if (page == GOALS) {
            int done = Facts.earned(facts.trophies).size(), all = Math.max(1, goals.size());
            write(canvas, say(R.string.unlocked_of, done, all, Math.round(100f * done / all)), width - LEFT, 116, 24, normal, PALE, Paint.Align.RIGHT);
            drawBar(canvas, width - LEFT - 430, 134, width - LEFT, done / (float) all);
        }
        if (page == LIBRARY && items.isEmpty()) write(canvas, say(R.string.library_none), width / 2, 560, 28, normal, QUIET, Paint.Align.CENTER);
        canvas.save();
        canvas.clipRect(0, page == LIBRARY ? 166 : page == GOALS ? GOAL_Y - 12 : PAGE_Y - 8, width, FOOT_Y);
        for (int n = 0; n <= items.size(); n++) {
            int i = n < items.size() ? n : place[GRID];
            if (n == place[GRID] || i >= items.size()) continue;
            Apps.Item item = items.get(i);
            if (page == GOALS) drawGoal(canvas, i, item, width);
            else if (page == PAGES) drawRow(canvas, i, item);
            if (page != LIBRARY) continue;
            RectF box = where(GRID, i);
            if (box.bottom < 100 || box.top > FOOT_Y) continue;
            drawPoster(canvas, item, box);
            if (!isChosen(GRID, i)) continue;
            drawFrame(canvas, box);
            write(canvas, item.name, box.left + 3, box.bottom + 34, 23, bold, fade(Color.WHITE, fresh), Math.min(box.width() + 40, width - box.left - 20));
        }
        canvas.restore();
        if (page == PAGES && !items.isEmpty()) drawAbout(canvas, items.get(place[GRID]), width);
    }

    /** A wide row: its picture, what had to be done, and at the right when that was, or how far it is. */
    private void drawGoal(Canvas canvas, int i, Apps.Item item, float width) {
        float y = GOAL_Y + i * GOAL_STEP - gridScroll, right = width - LEFT, x = LEFT + 160;
        if (y < GOAL_Y - 2 * GOAL_STEP || y > FOOT_Y) return;
        Goal goal = goal(item);
        at.set(LEFT, y, right, y + GOAL_HIGH);
        fill(PANEL);
        canvas.drawRect(at, paint);
        if (isChosen(GRID, i)) drawFrame(canvas, at);
        drawBadge(canvas, number(item), LEFT + 78, y + GOAL_HIGH / 2, 126);
        float down = goal.earned ? 18 : 0;
        write(canvas, item.name, x, y + 50 + down, 30, bold, goal.earned ? PALE : 0xFFB3B8BD, right - x - 480);
        write(canvas, item.about, x, y + 88 + down, 25, normal, goal.earned ? 0xFFC3C8CC : FAINT, right - x - 480);
        if (goal.earned) {
            write(canvas, dates.get(number(item)), right - 22, y + 86, 24, normal, FAINT, Paint.Align.RIGHT);
        } else {
            write(canvas, goal.state, x, y + 128, 23, normal, FAINT, right - x - 480);
            drawBar(canvas, right - 322, y + GOAL_HIGH / 2 - 3, right - 22, goal.progress);
        }
    }

    /** One settings page in the list on the left. */
    private void drawRow(Canvas canvas, int i, Apps.Item item) {
        float y = PAGE_Y + i * PAGE_STEP - gridScroll;
        if (y < PAGE_Y - 2 * PAGE_STEP || y > FOOT_Y) return;
        boolean chosen = i == place[GRID];
        if (chosen) {
            fill(line == GRID ? CHOSEN : 0x802A3946);
            canvas.drawRect(LEFT - 20, y, PAGE_WIDE, y + PAGE_STEP - 6, paint);
        }
        int colour = chosen ? Color.WHITE : 0xFFB6BEC5;
        drawIcon(canvas, icons.containsKey(item.id) ? icons.get(item.id) : R.drawable.line_settings, LEFT + 16, y + 31, 30, colour);
        write(canvas, item.name, LEFT + 54, y + 40, 26, bold, colour, PAGE_WIDE - LEFT - 80);
    }

    /** The chosen settings page on the right: its name, what it is for, and what is set now. */
    private void drawAbout(Canvas canvas, Apps.Item item, float width) {
        float x = PAGE_WIDE + 70, wide = width - x - 70;
        fill(0x60182430);
        canvas.drawRect(PAGE_WIDE + 24, PAGE_Y, width - LEFT, FOOT_Y - 24, paint);
        fill(Color.WHITE);
        drawInto(canvas, night, x, PAGE_Y + 46, x + 150, PAGE_Y + 196);
        drawIcon(canvas, icons.containsKey(item.id) ? icons.get(item.id) : R.drawable.line_settings, x + 75, PAGE_Y + 121, 84, Color.WHITE);
        write(canvas, item.name, x, PAGE_Y + 268, 44, heavy, Color.WHITE, wide);
        if (told != item) {
            text.setTypeface(normal);
            text.setTextSize(28);
            told = item;
            toldLines = wrap(item.about, wide, 3);
        }
        float y = PAGE_Y + 318;
        for (String words : toldLines) {
            write(canvas, words, x, y, 28, normal, 0xFFB6BEC5, Paint.Align.LEFT);
            y += 38;
        }
        String fact = factOf(item);
        if (!fact.equals(item.about)) write(canvas, fact, x, y + 22, 28, bold, UPDATE, wide);
    }

    /** A dark plate that comes up at the lower right. */
    @Override
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        boolean goal = note.icon == R.drawable.line_trophy;
        int number = -1;
        for (int i = 0; i < goals.size() && goal; i++) if (goals.get(i).item.name.equals(note.line)) number = i;
        float left = width - 560, top = mix(1080, FOOT_Y - 146, seen);
        fill(0xF5171D25);
        canvas.drawRect(left, top, left + 530, top + 126, paint);
        fill(BLUE);
        canvas.drawRect(left, top, left + 530, top + 3, paint);
        if (goal) drawBadge(canvas, number, left + 66, top + 65, 92);
        else drawIcon(canvas, note.icon, left + 66, top + 65, 60, PALE);
        write(canvas, goal ? say(R.string.achievement_unlocked) : note.title, left + 130, top + 56, 27, bold, Color.WHITE, 380);
        write(canvas, note.line, left + 130, top + 93, 24, normal, FAINT, 380);
    }

    // ---- Coming and going ----

    @Override
    float startTime() {
        return 0.8f;
    }

    /** A blue light goes out while the menu comes. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        fill(fade(DEEP, ease(left * 1.6f)));
        canvas.drawRect(0, 0, width, 1080, paint);
        float size = 500 + 900 * (1 - left);
        drawLight(canvas, width / 2, 540, size, size, fade(BLUE, 0.5f * ease(Math.min(1, 6 * (1 - left))) * ease(left * 1.4f)));
    }

    @Override
    void drawGone(Canvas canvas, float width, float gone) {
        drawLaunch(canvas, width, gone);
    }
}
