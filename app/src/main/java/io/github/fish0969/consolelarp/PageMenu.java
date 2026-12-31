package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The third style: a dark room with pages of tiles, and the names of the pages above them. The tiles change by themselves:
 * after the picture comes a side with words. The big one on the first page shows the news.
 */
final class PageMenu extends ScoreMenu {

    // Looks: change these freely
    private static final int GREEN = 0xFF62B81F, BUTTON = 0xFF6DB33F, BACK_BUTTON = 0xFFC8413A, STATUS = 0xFFB4B6B8, USER = 0xFF404347;
    private static final float TAB_X = 281, TAB_Y = 248, TAB_SIZE = 49, TAB_GAP = 53, CHOSEN_TAB = 0.75f, OTHER_TAB = 0.36f;
    // Tiles: small and square, wide, and the big one
    private static final float HIGH = 222, SQUARE = 222, WIDE = 296, BIG = 600, BIG_HIGH = 450, GAP = 6;
    private static final float PAGE_Y = 559, FULL_PAGE = 1214;
    // The pages before and after are smaller, darker, and only a bit of them is seen
    private static final float SIDE_SIZE = 0.784f, SIDE_SEEN = 111;
    private static final int SIDE_DARK = 0x992D2E31;
    private static final float NAME_SIZE = 33, BIG_NAME_SIZE = 36, NAME_X = 12, NAME_Y = 14, LINE = 38, ABOUT_LINE = 47;
    private static final int NAME = 0xFFE8EAE8, ABOUT = 0xFFA0A2A2, FRAME = 0xE0F0F2F0;
    // The sides of a tile, in seconds: how long all takes, when the words come, when they go, how long it moves, and how much later the next one is
    private static final float TURN = 11, WORDS_COME = 6, WORDS_GO = 10, TURN_MOVE = 0.5f, TURN_LATER = 1.7f;
    // The list of the achievements: two stacks of rows, and beside them more about the chosen one
    private static final int GOAL_ROWS = 6, GOAL = 0xFF34383B, GOAL_LEFT = 0xFF26292B, GOAL_WORDS = 0xFFB9BDBB;
    private static final float GOAL_WIDE = 400, GOAL_HIGH = 70, GOAL_NAME = 30;

    /** What is on the page of the user beside the big card, by the ids from Apps. */
    private static final String[] PROFILE = {Settings.ACTION_SYNC_SETTINGS, Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
            Settings.ACTION_BLUETOOTH_SETTINGS, Settings.ACTION_WIFI_SETTINGS};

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
        /** What the other side says, or null when it has none, and its colour, which is from the picture. */
        final String[] words;
        final int colour;

        Tile(Apps.Item item, String[] name, String about, Bitmap back, String[] words) {
            this.item = item;
            this.name = name;
            this.about = about;
            this.back = back;
            this.words = words;
            colour = back == null ? GREEN : back.getPixel(back.getWidth() / 2, 1);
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

    /** The pages of the menu, the one with the achievements, and which of both is on the screen. */
    private final List<Page> menuPages = new ArrayList<>();
    private Page goalPage;
    private List<Page> pages = menuPages;
    /** The big tile on the first page, once for every news. */
    private final List<Tile> newsTiles = new ArrayList<>();
    private float[] newsBox;
    /** How to get the chosen achievement. */
    private String[] goalWords;
    private Apps.Item goalShown;
    /** What is a green tile, and the icon on it. Everything else shows its own picture. */
    private final Map<String, Integer> green;

    private final Typeface thin;
    private final Bitmap room = drawRoom(), shade = drawShade(), shadow = drawShadow(), cardBack = drawCard();
    /** Whether a tile is just changing its side. */
    private boolean turning;

    /** How far the chosen tile has grown, from 0 to 1. */
    private float grown;
    private float[] grownBox;

    PageMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        thin = Typeface.createFromAsset(context.getAssets(), "selawik-light.ttf");
        green = loadPageIcons();
    }

    // ---- What is on which page ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        List<List<Apps.Item>> kinds = Apps.byKind(columns);
        List<Apps.Item> settings = kinds.get(Apps.SETTINGS), apps = kinds.get(Apps.APPS), recent = recent(columns, facts);
        prepare(recent);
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

        // The first page has the news, and the apps that were used last
        List<Apps.Item> first = kinds.get(Apps.HOME);
        first.removeIf(item -> item.about == null);
        if (!news.isEmpty()) first.add(news.get(spot));
        for (int i = 0; i < Math.min(news.isEmpty() ? 3 : 2, recent.size()); i++) first.add(recent.get(i));

        menuPages.clear();
        for (int kind : ORDER) {
            addTab(getContext().getString(Apps.NAMES[kind]).toLowerCase(Locale.ENGLISH), kinds.get(kind));
            if (kind == Apps.HOME) addProfile(columns);
        }
        addGoals();

        // The news are the last tile, so that an app which is also beside them is chosen there
        Page home = menuPages.get(0);
        int spotPlace = news.isEmpty() ? -1 : home.tiles.size() - 1;
        for (int i = 0; i < spotPlace; i++) {
            if (home.boxes.get(i)[3] - home.boxes.get(i)[1] != BIG_HIGH) continue;
            home.boxes.add(home.boxes.remove(i));
            home.tiles.add(home.tiles.remove(i));
            break;
        }

        List<List<Apps.Item>> lines = new ArrayList<>();
        for (Page page : menuPages) {
            List<Apps.Item> items = new ArrayList<>();
            for (Tile tile : page.tiles) items.add(tile.item);
            lines.add(items);
        }
        newsTiles.clear();
        if (!news.isEmpty()) {
            newsBox = home.boxes.get(spotPlace);
            float wide = newsBox[2] - newsBox[0];
            text.setTypeface(normal);
            text.setTextSize(BIG_NAME_SIZE);
            for (int i = 0; i < news.size(); i++) {
                Apps.Item item = news.get(i);
                newsTiles.add(new Tile(item, wrap(item.name, wide - 2 * NAME_X, 2), newsLines.get(i),
                        softColours(item.picture.bitmap, wide / BIG_HIGH), null));
            }
        }
        // It starts on the big tile in the middle: the news, or without any the last app
        setMenu(lines, 0, spotPlace, stayOn == null && spotPlace < 0 && !recent.isEmpty() ? recent.get(0).id : stayOn);
        if (stayOn == null && spotPlace >= 0 && !inside) {
            place[0] = spotPlace;
            placePosition[0] = spotPlace;
        }
    }

    @Override
    void show(String stayOn) {
        pages = inside ? Collections.singletonList(goalPage) : menuPages;
        super.show(stayOn);
    }

    /** The second page is about the user: the big card, and the settings pages that can tell something. */
    private void addProfile(List<Apps.Column> columns) {
        String tab = getContext().getString(R.string.profile).toLowerCase(Locale.ENGLISH);
        addTiles(tab, Collections.singletonList(card), BIG_HIGH, BIG_HIGH);
        List<Apps.Item> items = new ArrayList<>();
        for (String id : PROFILE) {
            for (Apps.Column column : columns) {
                for (Apps.Item item : column.items) if (item.id.equals(id)) items.add(item);
            }
        }
        for (int i = 0; i < items.size(); i += 2) addTiles(tab, items.subList(i, Math.min(i + 2, items.size())), WIDE, HIGH);
    }

    private void addGoals() {
        goalPage = new Page(getContext().getString(R.string.achievements).toLowerCase(Locale.ENGLISH));
        text.setTypeface(normal);
        text.setTextSize(GOAL_NAME);
        for (int i = 0; i < goals.size(); i++) {
            Goal goal = goals.get(i);
            float left = i / GOAL_ROWS * (GOAL_WIDE + GAP), top = -BIG_HIGH / 2 + i % GOAL_ROWS * (GOAL_HIGH + GAP);
            goalPage.tiles.add(new Tile(goal.item, new String[]{shorten(goal.item.name, GOAL_WIDE - GOAL_HIGH - 90)}, null, null, null));
            goalPage.boxes.add(new float[]{left, top, left + GOAL_WIDE, top + GOAL_HIGH});
        }
        goalPage.width = 3 * GOAL_WIDE + 2 * GAP;
    }

    /** Green tiles are on the left, then up to five apps. The other pages have three to five apps. */
    private void addTab(String tab, List<Apps.Item> items) {
        List<Apps.Item> squares = new ArrayList<>(items), apps = new ArrayList<>(items);
        squares.removeIf(item -> !green.containsKey(item.id));
        apps.removeAll(squares);
        float greenWide = menuPages.isEmpty() ? WIDE : SQUARE; // wide only on the first page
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
        Page page = menuPages.isEmpty() ? null : menuPages.get(menuPages.size() - 1);
        if (page == null || !page.tab.equals(tab) || page.width + GAP + wide > FULL_PAGE) {
            page = new Page(tab);
            menuPages.add(page);
        }
        float left = page.width + GAP, top = -BIG_HIGH / 2;
        if (high == BIG_HIGH && page.dots < 0) page.dots = left;
        boolean big = high == BIG_HIGH;
        for (Apps.Item item : items) {
            boolean app = item.about == null && !green.containsKey(item.id);
            text.setTypeface(normal);
            text.setTextSize(big ? BIG_NAME_SIZE : NAME_SIZE);
            page.tiles.add(new Tile(item, wrap(item.name, wide - 2 * NAME_X, 2),
                    item == card ? earned : null, app ? softColours(item.picture.bitmap, wide / high) : null, wordsOf(item, wide)));
            page.boxes.add(new float[]{left, top, left + wide, top + high});
            top += high + GAP;
        }
        page.width = left + wide;
    }

    /** The words on the other side of a tile. Only pages that know something new have one. */
    private String[] wordsOf(Apps.Item item, float wide) {
        if (item.about == null && !green.containsKey(item.id)) {
            Facts.App app = facts.app(item.id);
            boolean never = app.last == 0;
            if (wide >= BIG_HIGH) {
                return new String[]{factOf(item), say(R.string.times_opened, String.valueOf(app.opened)),
                        say(app.installed == app.updated ? R.string.installed : R.string.updated, ago(app.updated)),
                        say(R.string.size, Facts.size(app.size)), say(R.string.version, shorten(app.version, wide / 2))};
            }
            return new String[]{getContext().getString(never ? R.string.installed : R.string.last_opened), ago(never ? app.installed : app.last)};
        }
        String fact = factOf(item);
        text.setTextSize(NAME_SIZE);
        return fact.equals(item.about) || item == card ? null : wrap(fact, wide - 2 * NAME_X, 3);
    }

    @Override
    String lineName() {
        return pages.get(line).tab;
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
        boolean moving = super.animate(seconds) || turning;
        turning = false; // the drawing says it again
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
            if (i != line && Math.abs(i - linePosition) < 2) drawPage(canvas, i, width, now);
        }
        drawPage(canvas, line, width, now);
        if (!inside && newsTiles.size() > 1) drawDots(canvas, width);
    }

    /** One for every news, under the big tile. */
    private void drawDots(Canvas canvas, float width) {
        float seen = close(0, linePosition), left = (width - pages.get(0).width) / 2 + newsBox[0] + 6;
        for (int i = 0; seen > 0 && i < newsTiles.size(); i++) {
            float here = i == spot ? spotTurn : i == spotBefore ? 1 - spotTurn : 0;
            drawDot(canvas, left + i * 18, here, seen);
        }
    }

    private void drawDot(Canvas canvas, float x, float here, float seen) {
        fill(fade(Color.WHITE, 0.25f * here * seen));
        canvas.drawCircle(x, 805, 11, paint);
        fill(fade(Color.WHITE, seen * mix(0.65f, 1, here)));
        canvas.drawCircle(x, 805, mix(3.5f, 6.5f, here), paint);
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
                drawDot(canvas, left / chosen + 6 + (dot - start) * 18, close(dot, linePosition), chosen);
            }
        }
    }

    private void drawPage(Canvas canvas, int index, float width, long now) {
        Page page = pages.get(index);
        // The achievements come from the right, and going back the menu comes from the left
        float away = index - linePosition + (inside ? (1 - opened) * (1 - opened) : -opened * opened), side = Math.min(1, Math.abs(away));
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
            if (index != line || i != place[line]) drawTile(canvas, page, i, 0, side, now);
        }
        if (index == line) drawTile(canvas, page, place[line], grown, side, now);
        if (inside) drawGoal(canvas, side);
        canvas.restore();
    }

    /** At the start the tiles fly in from the right, one after the other. */
    private void drawTile(Canvas canvas, Page page, int index, float chosen, float side, long now) {
        Tile tile = page.tiles.get(index);
        float[] at = page.boxes.get(index);
        if (started == 1) {
            drawTile(canvas, tile, index, at, chosen, side, now);
            return;
        }
        float there = ease((started - 0.35f - at[0] / 5000 - (at[1] > -BIG_HIGH / 2 ? 0.05f : 0)) / 0.4f);
        if (there == 0) return;
        canvas.save();
        canvas.translate((1 - there) * 700, 0);
        drawTile(canvas, tile, index, at, chosen, 1 - there, now);
        canvas.restore();
    }

    /**
     * @param chosen 1 when it is the chosen one, which is a bit bigger and has a frame
     * @param side   1 when its page is at the side, where it is dark
     */
    private void drawTile(Canvas canvas, Tile tile, int index, float[] at, float chosen, float side, long now) {
        float left = at[0] - 2 * chosen, top = at[1] - 2 * chosen, right = at[2] + 2 * chosen, bottom = at[3] + 2 * chosen;
        if (inside) {
            drawRow(canvas, tile, goals.get(index), left, top, right, bottom);
        } else if (at == newsBox && spotTurn < 1) {
            float there = (right - left) * (1 - ease(spotTurn));
            canvas.save();
            canvas.clipRect(left, top, right, bottom);
            drawFront(canvas, newsTiles.get(spotBefore), left - (right - left) + there, top, left + there, bottom);
            drawFront(canvas, newsTiles.get(spot), left + there, top, right + there, bottom);
            canvas.restore();
        } else {
            if (at == newsBox) tile = newsTiles.get(spot);
            float words = tile.words == null || side > 0 ? 0 : turned(now, index);
            if (words > 0 && words < 1) {
                // The words push the picture up, and it comes back from there
                turning = true;
                float up = (bottom - top) * words;
                canvas.save();
                canvas.clipRect(left, top, right, bottom);
                drawFront(canvas, tile, left, top - up, right, bottom - up);
                drawWords(canvas, tile, left, bottom - up, right, 2 * bottom - top - up);
                canvas.restore();
            } else if (words == 1) {
                drawWords(canvas, tile, left, top, right, bottom);
            } else {
                drawFront(canvas, tile, left, top, right, bottom);
            }
        }

        fill(fade(SIDE_DARK, side * (SIDE_DARK >>> 24) / 255));
        canvas.drawRect(left, top, right, bottom, paint);
        if (chosen == 0) return;
        stroke(fade(FRAME, chosen * (1 - side) * (FRAME >>> 24) / 255), 4);
        canvas.drawRect(left - 2, top - 2, right + 2, bottom + 2, paint);
    }

    /** How much of a tile is covered by its words, from 0 to 1. */
    private static float turned(long now, int index) {
        float time = turnTime(now, index);
        return ease((time - WORDS_COME) / TURN_MOVE) - ease((time - WORDS_GO) / TURN_MOVE);
    }

    /** From 0 to TURN, and then from the beginning again. The time since the TV was started is too long for a float. */
    private static float turnTime(long now, int index) {
        return (now % (long) (1000 * TURN) / 1000f + TURN - index * TURN_LATER % TURN) % TURN;
    }

    /** Until the next tile turns. */
    @Override
    long rest(long now) {
        if (turning) return GLOW;
        // A bit later, when a turn has surely begun
        float rest = super.rest(now) / 1000f, come = WORDS_COME + 0.01f, go = WORDS_GO + 0.01f;
        for (int i = 0; !pages.isEmpty() && i < pages.get(line).tiles.size(); i++) {
            float time = turnTime(now, i);
            rest = Math.min(rest, (time < come ? come : time < go ? go : TURN) - time);
        }
        return Math.max(GLOW, (long) (1000 * rest) + 1);
    }

    private void drawFront(Canvas canvas, Tile tile, float left, float top, float right, float bottom) {
        float high = bottom - top;
        boolean big = high >= BIG_HIGH;
        Integer icon = green.get(tile.item.id);
        if (tile.item == card) {
            drawCard(canvas, left, top, right, bottom);
        } else if (icon != null) {
            fill(GREEN);
            canvas.drawRect(left, top, right, bottom, paint);
            drawIcon(canvas, icon, (left + right) / 2, top + high * 0.42f, 86, Color.WHITE);
        } else {
            // Icons are a bit higher because of the name
            drawPicture(canvas, tile.item.picture.bitmap, tile.back, left, top, right, bottom, 0.56f, 0.42f);
            fill(fade(Color.BLACK, big ? 1 : 0.8f));
            drawInto(canvas, shade, left, top + high * (big ? 0.55f : 0.45f), right, bottom);
        }
        drawName(canvas, tile, left, bottom, big);
    }

    /** The name, and the line about it, at the bottom of a tile. */
    private void drawName(Canvas canvas, Tile tile, float left, float bottom, boolean big) {
        text.setTypeface(normal);
        text.setTextSize(big ? BIG_NAME_SIZE : NAME_SIZE);
        text.setTextAlign(Paint.Align.LEFT);
        float bottomLine = bottom - NAME_Y;
        if (tile.about != null) {
            text.setColor(ABOUT);
            canvas.drawText(tile.about, left + NAME_X, bottomLine, text);
            bottomLine -= ABOUT_LINE;
        }
        text.setColor(NAME);
        for (int i = 0; i < tile.name.length; i++) {
            canvas.drawText(tile.name[i], left + NAME_X, bottomLine - (tile.name.length - 1 - i) * LINE, text);
        }
    }

    /** The other side of a tile. A dark veil, or else white letters could not be read on every colour. */
    private void drawWords(Canvas canvas, Tile tile, float left, float top, float right, float bottom) {
        fill(tile.colour);
        canvas.drawRect(left, top, right, bottom, paint);
        if (tile.back != null) {
            fill(0x66000000);
            canvas.drawRect(left, top, right, bottom, paint);
        }
        text.setTypeface(normal);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(NAME_SIZE);
        text.setColor(Color.WHITE);
        for (int i = 0; i < tile.words.length; i++) canvas.drawText(tile.words[i], left + NAME_X, top + 44 + i * LINE, text);
        drawName(canvas, tile, left, bottom, bottom - top >= BIG_HIGH);
    }

    /** Nobody in particular, with the points and the level. */
    private void drawCard(Canvas canvas, float left, float top, float right, float bottom) {
        fill(Color.WHITE);
        drawInto(canvas, cardBack, left, top, right, bottom);
        if (!drawFace(canvas, left + 125, top + 132, 194, false, 1)) drawIcon(canvas, R.drawable.line_user, left + 135, top + 152, 250, 0xFFD8DBDC);
        text.setTypeface(thin);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(88);
        text.setColor(Color.WHITE);
        canvas.drawText(score, right - 28, top + 112, text);
        drawIcon(canvas, R.drawable.line_trophy, right - 50, top + 152, 44, GREEN);
        text.setTypeface(normal);
        text.setTextSize(NAME_SIZE);
        canvas.drawText(level, right - 84, top + 164, text);
        fill(0x50FFFFFF);
        canvas.drawRect(left + NAME_X, top + 302, right - NAME_X, top + 310, paint);
        fill(GREEN);
        canvas.drawRect(left + NAME_X, top + 302, mix(left + NAME_X, right - NAME_X, toNextLevel), top + 310, paint);
    }

    /** One achievement in the list. */
    private void drawRow(Canvas canvas, Tile tile, Goal goal, float left, float top, float right, float bottom) {
        fill(goal.earned ? GOAL : GOAL_LEFT);
        canvas.drawRect(left, top, right, bottom, paint);
        fill(goal.earned ? GREEN : GOAL);
        canvas.drawRect(left, top, left + bottom - top, bottom, paint);
        float middle = (top + bottom) / 2;
        drawIcon(canvas, R.drawable.line_trophy, left + (bottom - top) / 2, middle, 44, goal.earned ? Color.WHITE : 0xFF7B8082);
        text.setTypeface(normal);
        text.setTextSize(GOAL_NAME);
        text.setTextAlign(Paint.Align.LEFT);
        text.setColor(goal.earned ? NAME : ABOUT);
        canvas.drawText(tile.name[0], left + GOAL_HIGH + 16, middle + 11, text);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(goal.points, right - 14, middle + 11, text);
    }

    /** More about the chosen achievement, at the right of the list. */
    private void drawGoal(Canvas canvas, float side) {
        Goal goal = goals.get(place[0]);
        if (goalShown != goal.item) {
            goalShown = goal.item;
            text.setTypeface(normal);
            text.setTextSize(NAME_SIZE);
            goalWords = wrap(goal.item.about, GOAL_WIDE - 48, 3);
        }
        float left = 2 * (GOAL_WIDE + GAP), top = -BIG_HIGH / 2;
        fill(goal.earned ? GREEN : GOAL);
        canvas.drawRect(left, top, left + GOAL_WIDE, top + BIG_HIGH, paint);
        drawLight(canvas, left + GOAL_WIDE / 2, top + 104, 330, 200, 0x38FFFFFF);
        drawIcon(canvas, R.drawable.line_trophy, left + GOAL_WIDE / 2, top + 104, 130, goal.earned ? Color.WHITE : 0xFF8C9294);
        text.setTypeface(normal);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(BIG_NAME_SIZE);
        text.setColor(Color.WHITE);
        canvas.drawText(goal.item.name, left + 24, top + 236, text);
        text.setTextSize(NAME_SIZE);
        text.setColor(goal.earned ? Color.WHITE : GOAL_WORDS);
        for (int i = 0; i < goalWords.length; i++) canvas.drawText(goalWords[i], left + 24, top + 284 + i * LINE, text);
        canvas.drawText(goal.state, left + 24, top + BIG_HIGH - 48, text);
        fill(0x40000000);
        canvas.drawRect(left + 24, top + BIG_HIGH - 30, left + GOAL_WIDE - 24, top + BIG_HIGH - 20, paint);
        fill(goal.earned ? Color.WHITE : GREEN);
        canvas.drawRect(left + 24, top + BIG_HIGH - 30, mix(left + 24, left + GOAL_WIDE - 24, goal.progress), top + BIG_HIGH - 20, paint);
        fill(fade(SIDE_DARK, side * (SIDE_DARK >>> 24) / 255));
        canvas.drawRect(left, top, left + GOAL_WIDE, top + BIG_HIGH, paint);
    }

    /** The time, the points and a blank user at the top right, and what the buttons do at the bottom left. */
    private void drawStatus(Canvas canvas, float width) {
        text.setTypeface(normal);
        text.setTextSize(30);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setColor(STATUS);
        canvas.drawText(clock(), width - 194, 87, text);
        canvas.drawText(score, width - 230, 123, text);
        drawIcon(canvas, R.drawable.line_trophy, width - 208, 113, 32, STATUS);
        fill(USER);
        canvas.drawRect(width - 179, 60, width - 115, 124, paint);
        if (!drawFace(canvas, width - 147, 92, 64, false, 1)) drawIcon(canvas, R.drawable.line_user, width - 147, 94, 53, STATUS);

        fill(inside ? BACK_BUTTON : BUTTON);
        canvas.drawCircle(224, 980, 23, paint);
        drawKey(canvas, inside, 224, 980, 23, Color.WHITE);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(29);
        text.setColor(0xFFE2E2E3);
        canvas.drawText(getContext().getString(inside ? R.string.back : R.string.select), 258, 990, text);
    }

    // ---- Coming and going ----

    @Override
    float startTime() {
        return 1.4f;
    }

    /** A soft green light opens in the dark, then the room gets bright behind the tiles that fly in. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        float light = ease(started / 0.35f) * ease(left / 0.55f);
        fill(fade(Color.BLACK, ease((left - 0.3f) / 0.45f)));
        canvas.drawRect(0, 0, width, 1080, paint);
        drawLight(canvas, width / 2, PAGE_Y, width * mix(0.1f, 1.5f, ease(started * 1.3f)), 1000 * light, fade(GREEN, 0.75f * light));
        drawLight(canvas, width / 2, PAGE_Y, width * mix(0.1f, 1.1f, ease(started * 1.5f)), 260 * light, fade(0xFFE4FFC0, light));
    }

    /** The room gets dark, and the tile comes to the front until it fades too. */
    @Override
    void drawGone(Canvas canvas, float width, float gone) {
        fill(fade(Color.BLACK, ease(gone * 1.6f)));
        canvas.drawRect(0, 0, width, 1080, paint);
        if (gone == 1 || pages.isEmpty() || inside) return;
        Page page = pages.get(line);
        float[] at = page.boxes.get(place[line]);
        Tile tile = at == newsBox ? newsTiles.get(spot) : page.tiles.get(place[line]);
        float there = ease(gone), size = mix(1, 1.7f * BIG_HIGH / (at[3] - at[1]), there);
        canvas.save();
        canvas.translate(mix((width - page.width + at[0] + at[2]) / 2, width / 2, there), mix(PAGE_Y + (at[1] + at[3]) / 2, 540, there));
        canvas.scale(size, size);
        float wide = (at[2] - at[0]) / 2, high = (at[3] - at[1]) / 2;
        drawFront(canvas, tile, -wide, -high, wide, high);
        fill(fade(Color.BLACK, ease(gone * 2 - 1)));
        canvas.drawRect(-wide - 1, -high - 1, wide + 1, high + 1, paint);
        canvas.restore();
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

    /** Behind the blank user: grey with a green light from below. */
    private static Bitmap drawCard() {
        Bitmap bitmap = Bitmap.createBitmap(150, 150, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        cover(canvas, 150, 150, new LinearGradient(0, 0, 0, 150, new int[]{0xFF6D7274, 0xFF4A4E50, 0xFF17191A}, new float[]{0, 0.6f, 1},
                Shader.TileMode.CLAMP), null);
        cover(canvas, 150, 150, new RadialGradient(45, 100, 95, 0xA062B81F, 0x0062B81F, Shader.TileMode.CLAMP), null);
        cover(canvas, 150, 150, new LinearGradient(0, 92, 0, 130, 0, 0xF0101112, Shader.TileMode.CLAMP), null);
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
