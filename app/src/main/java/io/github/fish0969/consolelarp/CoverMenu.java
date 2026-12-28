package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** A row of small apps at the top, and behind everything a big soft picture in the colours of the chosen app. */
final class CoverMenu extends Menu {

    // Looks: change these freely
    private static final int DARK_TILE = 0xDC13131B, GREY = 0xFF909096, BUTTON_TEXT = 0xFF17171C;
    private static final int USER_TOP = 0xFF7FA6E8, USER_BOTTOM = 0xFF2B4A9C, ONLINE = 0xFF19D3A2;
    private static final float WORD_X = 93, WORD_Y = 76, WORD_SIZE = 37, WORD_GAP = 82;
    private static final float TILE_X = 171, TILE_Y = 126, TILE_SIZE = 168;
    private static final float SMALL_X = 357, SMALL_SIZE = 105, SMALL_GAP = 114;
    private static final float NAME_Y = 274, NAME_SIZE = 34;
    private static final float TOP_Y = 64, TOP_GAP = 103, TOP_ICON = 35, USER_SIZE = 21;
    // The big name in the middle of the left side, with its kind and the button under it
    private static final float BIG_X = 172, BIG_Y = 640, BIG_SIZE = 92, LEAST_BIG_SIZE = 62;
    private static final float CARD_WIDE = 440, CARD_BOTTOM = 652, KIND_Y = 703, START_Y = 751, START_HIGH = 72;
    private static final float ICON_Y = 1011, ICON_GAP = 112, ICON_SIZE = 41, CHOSEN_ICON = 53;
    /** The colour when an app has none, because it is black and white. */
    private static final int PLAIN = 0xFF2450C8;
    /** The sheets of light in the background: how steep (down, sideways), how bent, where, and how bright. */
    private static final float[][] SHEETS = {
            {1.3f, 0.8f, 0.45f, 0.2f, 0.5f}, {1.9f, 0.5f, 0.57f, 1.7f, 0.42f}, {2.7f, 1.4f, 0.69f, 3.1f, 0.3f}
    };
    /** How big the soft picture is. It is stretched over the screen. */
    private static final int ART_WIDE = 480, ART_HIGH = 270;

    /** The lines. The words above the row are no line: they only say which of the two rows is seen. */
    private static final int TOP = 0, GAMES = 1, MEDIA = 2, BOTTOM = 3;
    /** The buttons that are at the top right, from left to right. The user is the first in the list. */
    private static final int[] TOP_BUTTONS = {1, 11, 0};

    private final Map<String, Integer> icons = new HashMap<>();
    private final Map<Apps.Item, Bitmap> tiles = new HashMap<>();
    private final Typeface light, bold;
    private final String[] words;
    private final String start;

    /** The row that is seen, and whether its word is chosen and not a tile. */
    private int page = MEDIA;
    private boolean word;
    // These follow softly: which row is seen, and how much the words, a line or the row are chosen
    private float pageSeen = MEDIA, wordChosen, topChosen, rowChosen, bottomChosen;

    /** The app that the background and the big name belong to. */
    private Apps.Item shown;
    private String shownName = "", shownKind = "";
    private float shownSize;
    /** Its picture when it is a wide one, else null: then the name is written there. */
    private Bitmap card;
    private List<Apps.Column> columns;
    private Bitmap art = Bitmap.createBitmap(ART_WIDE, ART_HIGH, Bitmap.Config.ARGB_8888);
    private Bitmap artBefore = Bitmap.createBitmap(ART_WIDE, ART_HIGH, Bitmap.Config.ARGB_8888);
    /** How far the new background and the big name have come, from 0 to 1. */
    private float artSeen = 1, bigSeen;
    private final int[] pixels = new int[ART_WIDE * ART_HIGH];
    private final float[] pattern = drawPattern();

    private final Bitmap frame = drawFrame(true), frameLight = drawFrame(false), glow = drawGlow(), shade = drawShade();

    CoverMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        light = Typeface.createFromAsset(context.getAssets(), "selawik-light.ttf");
        bold = Typeface.createFromAsset(context.getAssets(), "selawik-semibold.ttf");
        words = new String[]{context.getString(R.string.column_games), context.getString(R.string.media)};
        start = context.getString(R.string.start);
        // Full shapes at the bottom, but the ones at the top right are easier to know as thin ones
        Map<String, Integer> pages = loadPageIcons();
        pages.put(Settings.ACTION_BLUETOOTH_SETTINGS, R.drawable.icon_games);
        loadIcon(R.drawable.icon_games);
        for (int button : TOP_BUTTONS) {
            pages.put((String) TileMenu.BUTTONS[button][0], (Integer) TileMenu.BUTTONS[button][1]);
            loadIcon((int) TileMenu.BUTTONS[button][1]);
        }
        for (Object[] button : TileMenu.BUTTONS) icons.put((String) button[0], pages.get((String) button[0]));
        makeArt(null);
    }

    // ---- What is where ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        this.columns = columns;
        // Videos first, because this is a TV
        List<Apps.Column> order = new ArrayList<>(columns);
        order.sort(Comparator.comparing(column -> column.kind != Apps.VIDEO));
        Map<String, Apps.Item> pages = new LinkedHashMap<>();
        List<Apps.Item> top = new ArrayList<>(), games = new ArrayList<>(), media = new ArrayList<>(), bottom = new ArrayList<>();
        tiles.clear();
        for (Apps.Column column : order) {
            for (Apps.Item item : column.items) {
                if (icons.containsKey(item.id)) pages.put(item.id, item);
                // The other settings pages are all behind the button of the TV settings
                if (icons.containsKey(item.id) || item.about != null) continue;
                (column.kind == Apps.GAMES ? games : media).add(item);
                tiles.put(item, drawTile(item));
            }
        }
        for (int button : TOP_BUTTONS) {
            Apps.Item item = pages.remove((String) TileMenu.BUTTONS[button][0]);
            if (item != null) top.add(item);
        }
        for (Object[] button : TileMenu.BUTTONS) {
            if (pages.containsKey((String) button[0])) bottom.add(pages.get((String) button[0]));
        }

        List<List<Apps.Item>> before = lines;
        int[] placeBefore = place;
        if (stayOn == null) page = MEDIA;
        lines = Arrays.asList(top, games, media, bottom);
        if (!has(page)) page = has(MEDIA) || !has(GAMES) ? MEDIA : GAMES;
        setLines(lines, page, stayOn);
        if (isRow()) page = line;
        else word = false;
        // The lines that are not chosen also stay where they were
        for (int row = 0; row < before.size(); row++) {
            if (row == line || before.get(row).isEmpty()) continue;
            String id = before.get(row).get(placeBefore[row]).id;
            for (int i = 0; i < lines.get(row).size(); i++) {
                if (lines.get(row).get(i).id.equals(id)) placePosition[row] = place[row] = i;
            }
        }
        pageSeen = page;
        // Nothing blinks when the same app is still chosen after coming back
        Apps.Item app = app();
        shown = shown != null && app != null && app.id.equals(shown.id) ? app : null;
    }

    private boolean has(int index) {
        return !lines.get(index).isEmpty();
    }

    private boolean isRow() {
        return line == GAMES || line == MEDIA;
    }

    /** The app that the background belongs to, also while a button is chosen. Null when there are no apps. */
    private Apps.Item app() {
        return has(page) ? lines.get(page).get(place[page]) : null;
    }

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        if (word) {
            int other = line + x;
            if (y > 0) choose(line, false);
            else if (x != 0 && (other == GAMES || other == MEDIA) && has(other)) choose(other, true);
            else if (x > 0) choose(TOP, false);
        } else if (line == TOP && x < 0 && place[TOP] == 0 && has(page)) {
            choose(has(MEDIA) ? MEDIA : GAMES, true);
        } else if (x != 0) {
            move(0, x);
        } else if (isRow()) {
            choose(y < 0 ? line : BOTTOM, y < 0);
        } else if (y > 0 == (line == TOP)) {
            choose(has(page) ? page : TOP + BOTTOM - line, false);
        }
    }

    private void choose(int newLine, boolean newWord) {
        if (!has(newLine)) return;
        boolean same = newLine == line;
        if (same && newWord == word) return;
        word = newWord;
        if (newLine != line && newLine == TOP) place[TOP] = 0;
        // move does nothing when only the word is chosen or left
        if (same) changed();
        else move(newLine - line, 0);
        if (isRow()) page = line;
    }

    @Override
    String spoken() {
        return word ? words[line - GAMES] : super.spoken();
    }

    /** A word has nothing to open: its row is already there. */
    @Override
    void press() {
        if (!word) super.press();
    }

    // ---- Movement ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        if (lines.isEmpty()) return moving;
        pageSeen = Motion.approach(pageSeen, page, seconds);
        wordChosen = Motion.approach(wordChosen, word ? 1 : 0, seconds);
        topChosen = Motion.approach(topChosen, line == TOP ? 1 : 0, seconds);
        rowChosen = Motion.approach(rowChosen, isRow() && !word ? 1 : 0, seconds);
        bottomChosen = Motion.approach(bottomChosen, line == BOTTOM ? 1 : 0, seconds);

        Apps.Item app = app();
        // The background waits until the row stands nearly still, so that making it is never seen in the movement
        boolean still = Math.abs(placePosition[page] - place[page]) < 0.03f && Math.abs(pageSeen - page) < 0.03f;
        if (app != shown && still && artSeen == 1) {
            boolean first = shown == null && bigSeen == 0;
            Bitmap old = artBefore;
            artBefore = art;
            art = old;
            makeArt(app);
            shown = app;
            artSeen = first ? 1 : 0;
            bigSeen = 0;
        }
        artSeen = Math.min(1, artSeen + seconds * 2);
        bigSeen = app == shown ? Math.min(1, bigSeen + seconds * 2.5f) : Math.max(0, bigSeen - seconds * 6);
        return moving || app != shown || artSeen < 1 || bigSeen < 1 || pageSeen != page
                || wordChosen != (word ? 1 : 0) || rowChosen != (isRow() && !word ? 1 : 0);
    }

    // ---- Drawing ----

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        fill(Color.WHITE);
        drawInto(canvas, artSeen < 1 ? artBefore : art, 0, 0, width, 1080);
        if (artSeen < 1) {
            fill(fade(Color.WHITE, artSeen * artSeen * (3 - 2 * artSeen)));
            drawInto(canvas, art, 0, 0, width, 1080);
        }
        drawStatus(canvas, width);
        if (lines.isEmpty()) return;

        float shine = 0.5f + 0.5f * (float) Math.sin(now / 900.0);
        drawWords(canvas);
        drawTop(canvas, width);
        for (int row = GAMES; row <= MEDIA; row++) {
            float seen = 2 * close(row, pageSeen) - 1;
            if (seen > 0 && has(row)) drawRow(canvas, row, width, seen, shine);
        }
        if (shown != null) drawBig(canvas, width);
        drawBottom(canvas, width);
    }

    private void drawWords(Canvas canvas) {
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(WORD_SIZE);
        float x = WORD_X;
        for (int row = GAMES; row <= MEDIA; row++) {
            if (!has(row)) continue;
            String name = words[row - GAMES];
            float seen = close(row, pageSeen);
            boolean chosen = row == page;
            text.setTypeface(bold);
            float wide = text.measureText(name);
            float here = wordChosen * seen;
            if (here > 0) {
                fill(fade(Color.WHITE, 0.16f * here));
                canvas.drawRoundRect(x - 26, 34, x + wide + 26, 94, 18, 18, paint);
                stroke(fade(Color.WHITE, 0.75f * here), 3);
                canvas.drawRoundRect(x - 26, 34, x + wide + 26, 94, 18, 18, paint);
            }
            if (!chosen) text.setTypeface(light);
            text.setColor(fade(Color.WHITE, chosen ? 1 : 0.72f));
            canvas.drawText(name, x, WORD_Y, text);
            x += wide + WORD_GAP;
        }
    }

    /** The settings, the user and the time at the top right. */
    private void drawTop(Canvas canvas, float width) {
        List<Apps.Item> top = lines.get(TOP);
        float left = width - 340 - (top.size() - 1) * TOP_GAP;
        for (int i = 0; i < top.size(); i++) {
            Apps.Item item = top.get(i);
            float x = left + i * TOP_GAP, chosen = topChosen * close(i, placePosition[TOP]);
            if (chosen > 0) {
                fill(fade(Color.WHITE, 0.2f * chosen));
                canvas.drawCircle(x, TOP_Y, 38, paint);
                stroke(fade(Color.WHITE, 0.8f * chosen), 3);
                canvas.drawCircle(x, TOP_Y, 38, paint);
            }
            if (item.id.equals(TileMenu.BUTTONS[0][0])) drawUser(canvas, x);
            else drawIcon(canvas, icons.get(item.id), x, TOP_Y, TOP_ICON, Color.WHITE);
            // Left of the icons, because the row is right below them
            drawName(canvas, item.name, left - 62, WORD_Y, 2 * chosen - 1, Paint.Align.RIGHT);
        }
    }

    private void drawUser(Canvas canvas, float x) {
        fill(USER_BOTTOM);
        canvas.drawCircle(x, TOP_Y, USER_SIZE, paint);
        drawIcon(canvas, R.drawable.line_user, x, TOP_Y, 34, USER_TOP);
        fill(0xFF101020);
        canvas.drawCircle(x + 17, TOP_Y + 17, 9, paint);
        fill(ONLINE);
        canvas.drawCircle(x + 17, TOP_Y + 17, 6.5f, paint);
    }

    private void drawStatus(Canvas canvas, float width) {
        text.setTypeface(light);
        text.setTextSize(38);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setColor(Color.WHITE);
        canvas.drawText(clock(), width - 85, WORD_Y, text);
    }

    /** @param seen less than 1 while the other row comes or goes */
    private void drawRow(Canvas canvas, int row, float width, float seen, float shine) {
        List<Apps.Item> items = lines.get(row);
        float position = placePosition[row], aside = (row - pageSeen) * 200;
        for (int i = Math.max(0, (int) position - 3); i < items.size(); i++) {
            float away = i - position, chosen = close(i, position);
            float x = away <= 0 ? TILE_X + away * SMALL_GAP
                    : away < 1 ? mix(TILE_X, SMALL_X, away) : SMALL_X + (away - 1) * SMALL_GAP;
            if (x + aside > width) break;
            float size = mix(SMALL_SIZE, TILE_SIZE, chosen), y = TILE_Y;
            fill(fade(Color.WHITE, seen));
            drawInto(canvas, tiles.get(items.get(i)), x + aside, y, x + aside + size, y + size);
            if (chosen > 0.5f) {
                // Only the bigger one of two neighbours has it while they change
                float edge = size * 0.06f, framed = seen * Math.max(0, 2 * chosen - 1) * rowChosen;
                fill(fade(Color.WHITE, framed));
                drawInto(canvas, frame, x + aside - edge, y - edge, x + aside + size + edge, y + size + edge);
                fill(fade(Color.WHITE, framed * shine));
                drawInto(canvas, frameLight, x + aside - edge, y - edge, x + aside + size + edge, y + size + edge);
            }
            // Only when it has nearly arrived, so that no name is ever under the next tile
            if (chosen > 0.8f) {
                text.setTypeface(light);
                text.setTextSize(NAME_SIZE);
                drawName(canvas, shorten(items.get(i).name, width - SMALL_X - 90), x + aside + size + SMALL_X - TILE_X - TILE_SIZE,
                        NAME_Y, (chosen - 0.8f) / 0.2f * seen, Paint.Align.LEFT);
            }
        }
    }

    private void drawName(Canvas canvas, String name, float x, float y, float seen, Paint.Align align) {
        if (seen <= 0) return;
        text.setTypeface(light);
        text.setTextSize(NAME_SIZE);
        text.setTextAlign(align);
        text.setColor(fade(Color.WHITE, seen));
        canvas.drawText(name, x, y, text);
    }

    /** The name of the app like the title of a film, what kind of app it is, and what OK does. */
    private void drawBig(Canvas canvas, float width) {
        float seen = bigSeen * bigSeen * (3 - 2 * bigSeen);
        if (seen == 0) return;
        float x = BIG_X - 40 * (1 - seen);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTypeface(bold);
        text.setTextSize(shownSize);
        text.setColor(fade(Color.WHITE, seen));
        if (card == null) {
            canvas.drawText(shownName, x, BIG_Y, text);
        } else {
            fill(fade(Color.WHITE, seen));
            drawInto(canvas, card, x, CARD_BOTTOM - card.getHeight(), x + card.getWidth(), CARD_BOTTOM);
        }
        text.setTypeface(light);
        text.setTextSize(36);
        text.setColor(fade(Color.WHITE, 0.85f * seen));
        canvas.drawText(shownKind, x + 4, KIND_Y, text);

        float here = seen * rowChosen;
        if (here == 0) return;
        text.setTypeface(bold);
        text.setTextSize(34);
        float wide = text.measureText(start) + 120;
        fill(fade(Color.WHITE, 0.96f * here));
        canvas.drawRoundRect(x, START_Y, x + wide, START_Y + START_HIGH, START_HIGH / 2, START_HIGH / 2, paint);
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(fade(BUTTON_TEXT, here));
        canvas.drawText(start, x + wide / 2, START_Y + START_HIGH / 2 + 12, text);
    }

    /** The other settings pages. They are dim until somebody goes there. */
    private void drawBottom(Canvas canvas, float width) {
        fill(fade(Color.BLACK, bottomChosen));
        if (bottomChosen > 0) drawInto(canvas, shade, 0, 780, width, 1080);
        List<Apps.Item> bottom = lines.get(BOTTOM);
        float left = width / 2 - (bottom.size() - 1) * ICON_GAP / 2;
        for (int i = 0; i < bottom.size(); i++) {
            float x = left + i * ICON_GAP, chosen = bottomChosen * close(i, placePosition[BOTTOM]);
            if (chosen > 0) {
                fill(fade(Color.WHITE, 0.4f * chosen));
                drawInto(canvas, glow, x - 80, ICON_Y - 80, x + 80, ICON_Y + 80);
            }
            float size = mix(ICON_SIZE, CHOSEN_ICON, chosen);
            drawIcon(canvas, icons.get(bottom.get(i).id), x, ICON_Y, size, fade(GREY, mix(0.55f, 1, bottomChosen)));
            if (chosen > 0) drawIcon(canvas, icons.get(bottom.get(i).id), x, ICON_Y, size, fade(Color.WHITE, chosen));
            drawName(canvas, bottom.get(i).name, x, ICON_Y - 64, 2 * chosen - 1, Paint.Align.CENTER);
        }
    }

    // ---- The big soft picture ----

    /** Makes the background and the big name. It takes a moment, so it only runs when the row stands still. */
    private void makeArt(Apps.Item item) {
        Bitmap small = Bitmap.createBitmap(16, 9, Bitmap.Config.ARGB_8888);
        if (item != null) {
            Bitmap picture = item.picture.bitmap;
            // The corners of icons are often empty, so look further inside
            int cut = isBanner(picture) ? 0 : picture.getHeight() / 5;
            Bitmap part = Bitmap.createBitmap(picture, cut, cut, picture.getWidth() - 2 * cut, picture.getHeight() - 2 * cut);
            part = Bitmap.createScaledBitmap(part, 128, 72, true);
            part = Bitmap.createScaledBitmap(part, 48, 27, true);
            small = Bitmap.createScaledBitmap(part, 16, 9, true);
            shownKind = kindOf(columns, item);
            text.setTypeface(bold);
            text.setTextSize(BIG_SIZE);
            float wide = width() * 0.6f;
            shownSize = Math.max(LEAST_BIG_SIZE, Math.min(1, wide / text.measureText(item.name)) * BIG_SIZE);
            text.setTextSize(shownSize);
            shownName = shorten(item.name, wide);
            card = isBanner(picture) ? drawCard(picture) : null;
        }
        small = colour(small);
        // Step by step, that is softer than all at once
        for (int size = 32; size <= 256; size *= 2) small = Bitmap.createScaledBitmap(small, size, size * 9 / 16, true);
        Bitmap.createScaledBitmap(small, ART_WIDE, ART_HIGH, true).getPixels(pixels, 0, ART_WIDE, 0, 0, ART_WIDE, ART_HIGH);
        int random = 1;
        for (int i = 0; i < pixels.length; i++) {
            float strong = pattern[i], white = Math.max(0, strong - 1) * 0.45f, shaded = Math.min(1, strong);
            // A bit of chance before rounding, so that dark parts never show steps
            random = random * 1664525 + 1013904223;
            float chance = (random >>> 16) / 65536f;
            int colour = pixels[i], out = 0xFF000000;
            for (int shift = 0; shift < 24; shift += 8) {
                float value = colour >> shift & 255;
                out |= Math.min(255, (int) ((value + (255 - value) * white) * shaded + chance)) << shift;
            }
            pixels[i] = out;
        }
        art.setPixels(pixels, 0, ART_WIDE, 0, 0, ART_WIDE, ART_HIGH);
    }

    /** Makes the few pixels of an app rich: everything grey or white gets the main colour, in two shades. */
    private static Bitmap colour(Bitmap small) {
        int[] all = new int[16 * 9];
        small.getPixels(all, 0, 16, 0, 0, 16, 9);
        float[] main = new float[3], hsv = new float[3];
        float sum = 4;
        for (int shift = 0; shift < 3; shift++) main[shift] = sum * (PLAIN >> shift * 8 & 255);
        for (int c : all) {
            Color.colorToHSV(c, hsv);
            float strong = hsv[1] * hsv[1] * hsv[2];
            sum += strong;
            for (int i = 0; i < 3; i++) main[i] += strong * (c >> i * 8 & 255);
        }
        Color.colorToHSV(Color.rgb((int) (main[2] / sum), (int) (main[1] / sum), (int) (main[0] / sum)), hsv);
        float hue = hsv[0];
        hsv[1] = Math.max(0.72f, Math.min(1, hsv[1] * 1.15f));
        hsv[2] = 0.85f;
        hsv[0] = (hue + 332) % 360;
        int cold = Color.HSVToColor(hsv);
        hsv[0] = (hue + 22) % 360;
        int warm = Color.HSVToColor(hsv);
        for (int i = 0; i < all.length; i++) {
            Color.colorToHSV(all[i], hsv);
            float own = 0.5f * Math.min(1, hsv[1] * 1.4f), side = 0.5f + 0.5f * (float) Math.sin(i % 16 * 0.42 + i / 16 * 0.28 - 1.2);
            int out = 0xFF000000;
            for (int shift = 0; shift < 24; shift += 8) {
                float two = mix(cold >> shift & 255, warm >> shift & 255, side);
                out |= (int) mix(two, all[i] >> shift & 255, own) << shift;
            }
            all[i] = out;
        }
        Bitmap rich = Bitmap.createBitmap(16, 9, Bitmap.Config.ARGB_8888);
        rich.setPixels(all, 0, 16, 0, 0, 16, 9);
        return rich;
    }

    /** How bright every pixel of the background is: sheets of silk with a big light, and dark edges. Above 1 it gets white. */
    private static float[] drawPattern() {
        float[] pattern = new float[ART_WIDE * ART_HIGH];
        for (int i = 0; i < pattern.length; i++) {
            float x = (i % ART_WIDE + 0.5f) / ART_HIGH, y = (i / ART_WIDE + 0.5f) / ART_HIGH;
            double bend = 0.8 * Math.sin(x * 1.7 + y * 1.1) + 0.35 * Math.sin(x * 4.1 - y * 3.1 + 1);
            double bright = 0.32 + 0.95 * Math.exp(-(x - 1.2) * (x - 1.2) / 0.3 - (y - 0.45) * (y - 0.45) / 0.14);
            for (float[] sheet : SHEETS) {
                double away = sheet[0] * y - sheet[1] * x + bend * sheet[2] + sheet[3];
                float inside = (float) (away - Math.floor(away));
                bright += sheet[4] * Math.exp(-3.2 * inside) * soft(inside / 0.08f);
            }
            bright *= mix(0.1f, 1, soft(x / 0.95f));
            bright *= mix(0.3f, 1, soft(y / 0.4f)) * mix(0.16f, 1, soft((1 - y) / 0.36f));
            pattern[i] = (float) bright;
        }
        return pattern;
    }

    private static float soft(float amount) {
        float a = Math.max(0, Math.min(1, amount));
        return a * a * (3 - 2 * a);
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
            canvas.drawColor(DARK_TILE);
            fill(Color.WHITE);
            float edge = size * 0.21f;
            drawInto(canvas, picture, edge, edge, size - edge, size - edge);
        }
        return round(square, size, size, size * 0.15f);
    }

    /** The wide picture of an app with a thin light edge. */
    private Bitmap drawCard(Bitmap picture) {
        Bitmap card = round(picture, CARD_WIDE, CARD_WIDE * picture.getHeight() / picture.getWidth(), 24);
        stroke(0x4DFFFFFF, 2);
        new Canvas(card).drawRoundRect(1.5f, 1.5f, card.getWidth() - 1.5f, card.getHeight() - 1.5f, 23, 23, paint);
        return card;
    }

    /** The same picture in another size and with round corners. */
    private static Bitmap round(Bitmap picture, float wide, float high, float corner) {
        Bitmap round = Bitmap.createBitmap((int) wide, (int) high, Bitmap.Config.ARGB_8888);
        Bitmap right = Bitmap.createScaledBitmap(picture, (int) wide, (int) high, true);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);
        cut.setShader(new BitmapShader(right, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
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
                new int[]{0xA6FFFFFF, 0x4DFFFFFF, 0x26FFFFFF}, null, Shader.TileMode.CLAMP));
        new Canvas(bitmap).drawRoundRect(edge, edge, size - edge, size - edge, TILE_SIZE * 0.17f, TILE_SIZE * 0.17f, line);
        return bitmap;
    }

    private static Bitmap drawGlow() {
        Bitmap bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 64, 64, new RadialGradient(32, 32, 32, new int[]{0xFFFFFFFF, 0x80FFFFFF, 0x26FFFFFF, 0x00FFFFFF},
                new float[]{0, 0.35f, 0.7f, 1}, Shader.TileMode.CLAMP), null);
        return bitmap;
    }

    /** Makes the bottom darker while its icons are used. */
    private static Bitmap drawShade() {
        Bitmap bitmap = Bitmap.createBitmap(8, 64, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 8, 64, new LinearGradient(0, 0, 0, 64, new int[]{0, 0x99000000, 0xEB000000, 0xFF000000},
                new float[]{0, 0.35f, 0.65f, 1}, Shader.TileMode.CLAMP), null);
        return bitmap;
    }
}
