package io.github.fish0969.consolelarp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.os.Build;
import android.text.format.DateFormat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A white screen with pages of small televisions, three rows on each, one for every app. The chosen one grows until it
 * fills the screen, and there it can be started. Below them are the clock and two round buttons: one for the settings,
 * one for the letters about new apps.
 */
final class GridMenu extends Menu {

    // Looks: change these freely
    private static final int WHITE = 0xFFF1F3F2, STRIPE = 0xFFEBEDEC, BLUE = 0xFF34BEED, SOFT_BLUE = 0xFF8FDDF8;
    private static final int[] BAND = {0xFFC3C8CD, 0xFFD5D9DD, 0xFFCDD1D6}, ROUND = {0xFFFAFAFA, 0xFFCFD3D6};
    private static final int EDGE = 0xFFB0B5B8, EMPTY = 0xFFE2E5E6, DIGITS = 0xFFA0A3A5, LETTERS = 0xFF6E7274, DARK_LETTERS = 0xFF4C5052;
    // The televisions: how big, from one to the next, and where the first row is
    private static final float WIDE = 409, HIGH = 218, STEP_X = 429, STEP_Y = 239, TOP = 69, CORNER = 30;
    private static final int ROWS = 3;
    /** The lower part: how high it begins at the sides and in the middle, and where the clock and the date are. */
    private static final float SIDE_Y = 793, MIDDLE_Y = 916, CLOCK_Y = 838, CLOCK_HIGH = 80, DATE_Y = 994, DATE_SIZE = 60;
    private static final float BUTTON_X = 152, BUTTON_Y = 926, BUTTON = 90;
    /** The page of one app: the light board at the bottom and its two buttons, as parts of the width. */
    private static final float BOARD_Y = 800, BOARD_X = 0.055f, PILL_Y = 838, PILL_HIGH = 144, PILL_WIDE = 0.36f;
    private static final float[] PILL_X = {0.12f, 0.52f};
    // The lists behind the round buttons
    private static final int SETTINGS_SEEN = 5, LETTERS_ACROSS = 4, MOST_LETTERS = 8;
    private static final float ROW_Y = 196, ROW_STEP = 140, ROW_HIGH = 118, LETTER_Y = 214, LETTER_STEP = 356, LETTER_HIGH = 322;

    /** The first letters belong to the televisions: which of the seven lines of a digit are on. Top, upper left, upper right, middle... */
    private static final int[] SEGMENTS = {0b1110111, 0b0010010, 0b1011101, 0b1011011, 0b0111010, 0b1101011, 0b1101111, 0b1010010, 0b1111111, 0b1111011};

    /** The pages. */
    private static final int HOME = 0, CHANNEL = 1, SETTINGS = 2, NEWS = 3;
    /** The rows of the first page. */
    private static final int CHANNELS = 0, BUTTONS = 1;

    private int page = HOME;
    /** How far the page has come, from 0 to 1, and which one was there before. */
    private float seen = 1;
    private int before = HOME;
    /** On the page of an app: whether Start is chosen, or the way back. */
    private boolean start;
    private float startPosition = 1;

    private final List<List<Apps.Item>> home = new ArrayList<>();
    private final List<Apps.Item> settings = new ArrayList<>(), news = new ArrayList<>();
    private final List<String> newsLines = new ArrayList<>(), newsTimes = new ArrayList<>();
    /** How the televisions look, made when they are seen for the first time. */
    private final Map<Apps.Item, Bitmap> pictures = new HashMap<>(), backs = new HashMap<>(), faded = new HashMap<>();
    private final Map<String, Integer> icons = loadPageIcons();

    /** The page of televisions and the page of settings that are on the screen, in between while moving. */
    private float scroll, settingsScroll;
    private Apps.Item written;
    private String told = "";
    /** The date, and the time when it was written. */
    private String date = "", dateTime = "";
    /** The television that was chosen before the buttons were pressed. */
    private String lastChannel;

    private final Path screen = screen(WIDE, HIGH), band = new Path(), bandEdge = new Path();
    private float bandWidth;
    private final Bitmap mask = drawMask(), paper = drawPaper();
    private final Shader bandColours = down(SIDE_Y, 1080, BAND), roundColours = down(-BUTTON, BUTTON, ROUND);
    private final Shader pillColours = down(0, PILL_HIGH, new int[]{Color.WHITE, 0xFFE4EAEE, 0xFFF6F8F9});
    private final Shader rowColours = down(0, ROW_HIGH, new int[]{Color.WHITE, 0xFFECEFF1});

    GridMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        loadIcon(R.drawable.line_settings);
        loadIcon(R.drawable.line_news);
    }

    // ---- What is where ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        home.clear();
        settings.clear();
        news.clear();
        newsLines.clear();
        newsTimes.clear();
        written = null; // the facts can be new
        List<Apps.Item> apps = new ArrayList<>();
        Apps.Item store = null;
        for (int kind : new int[]{Apps.VIDEO, Apps.GAMES, Apps.MUSIC, Apps.PHOTOS, Apps.NETWORK, Apps.APPS, Apps.SETTINGS, Apps.HOME}) {
            for (Apps.Column column : columns) {
                if (column.kind != kind) continue;
                for (Apps.Item item : column.items) {
                    if (item.about != null) settings.add(item);
                    else if (item.id.equals(Apps.STORE)) store = item;
                    else apps.add(item);
                }
            }
        }
        if (store != null) apps.add(Math.min(3, apps.size()), store);
        for (Map<Apps.Item, Bitmap> made : Arrays.asList(pictures, backs, faded)) made.keySet().retainAll(apps);
        if (apps.isEmpty() && settings.isEmpty()) {
            page = HOME;
            lines = Collections.emptyList();
            return;
        }
        for (Facts.News one : facts.news) {
            for (Apps.Item item : apps) {
                if (!item.id.equals(one.id) || news.size() == MOST_LETTERS) continue;
                news.add(item);
                newsLines.add(getContext().getString(one.added ? R.string.installed : R.string.updated));
                newsTimes.add(ago(one.when));
            }
        }
        home.add(apps);
        home.add(Arrays.asList(own("own:settings", R.string.column_settings), own("own:news", R.string.news)));
        // After an app its television is small again
        show(page == CHANNEL ? HOME : page, stayOn);
    }

    private Apps.Item own(String id, int name) {
        return new Apps.Item(id, getContext().getString(name), "", new Intent(), null);
    }

    private void show(int next, String stayOn) {
        if (next != page) {
            before = page;
            page = next;
            seen = 0;
        }
        if (page == SETTINGS) {
            setLines(Collections.singletonList(settings), 0, stayOn);
            settingsScroll = place[0] / SETTINGS_SEEN;
        } else if (page == NEWS && !news.isEmpty()) {
            setLines(Collections.singletonList(news), 0, stayOn);
        } else {
            setLines(home, CHANNELS, stayOn);
            for (int i = 0; line == BUTTONS && i < home.get(CHANNELS).size(); i++) {
                if (home.get(CHANNELS).get(i).id.equals(lastChannel)) place[CHANNELS] = i;
            }
            if (before != CHANNEL) scroll = place[CHANNELS] / inPage();
        }
    }

    /** How many televisions are beside each other, and on one page. */
    private int across() {
        return Math.max(2, (int) ((width() - 100) / STEP_X));
    }

    private int inPage() {
        return across() * ROWS;
    }

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        if (page == CHANNEL) {
            if (x == 0 || start == x > 0) return;
            start = x > 0;
            changed();
        } else if (page == SETTINGS) {
            int to = place[0] + y + x * SETTINGS_SEEN, last = settings.size() - 1;
            // To the right there can be a shorter page
            if (to > last && last / SETTINGS_SEEN > place[0] / SETTINGS_SEEN) to = last;
            if (to >= 0 && to <= last) move(0, to - place[0]);
        } else if (page == NEWS) {
            if (!news.isEmpty()) moveLetters(x, y);
        } else if (line == BUTTONS) {
            move(Math.min(0, y), x);
        } else {
            moveChannels(x, y);
        }
    }

    private void moveLetters(int x, int y) {
        int from = place[0], to = from + x + y * LETTERS_ACROSS;
        if (x != 0 && (to < 0 || to / LETTERS_ACROSS != from / LETTERS_ACROSS)) return;
        if (to >= 0 && to < news.size()) move(0, to - from);
    }

    private void moveChannels(int x, int y) {
        int across = across(), inPage = inPage(), from = place[CHANNELS], last = lines.get(CHANNELS).size() - 1;
        int row = from % inPage / across, column = from % inPage % across, to = from + x + y * across;
        if (x != 0 && (column + x < 0 || column + x >= across)) {
            // The same row on the next page, or on the one before
            to = (from / inPage + x) * inPage + row * across + (x > 0 ? 0 : across - 1);
            if (to > last && last / inPage > from / inPage) to = last;
        } else if (y > 0 && (row == ROWS - 1 || to > last)) {
            if (row < ROWS - 1 && last % inPage / across > row && last / inPage == from / inPage) {
                to = last;
            } else {
                place[BUTTONS] = column * 2 < across ? 0 : 1;
                placePosition[BUTTONS] = place[BUTTONS];
                move(1, 0);
                return;
            }
        } else if (y < 0 && row == 0) {
            return;
        }
        if (to >= 0 && to <= last) move(0, to - from);
    }

    @Override
    void press() {
        if (lines.isEmpty()) return;
        if (page == CHANNEL) {
            if (start) super.press();
            else if (back()) changed();
        } else if (page == SETTINGS || page == NEWS && !news.isEmpty()) {
            super.press();
        } else if (page == HOME) {
            boolean channel = line == CHANNELS;
            if (!home.get(CHANNELS).isEmpty()) lastChannel = home.get(CHANNELS).get(place[CHANNELS]).id;
            start = true;
            startPosition = 1;
            show(channel ? CHANNEL : place[BUTTONS] == 0 ? SETTINGS : NEWS, channel ? chosenId() : null);
            changed();
        }
    }

    @Override
    boolean back() {
        if (page == HOME) return false;
        show(HOME, page == CHANNEL ? chosenId() : page == SETTINGS ? "own:settings" : "own:news");
        return true;
    }

    @Override
    String spoken() {
        return page == CHANNEL ? chosen().name + ", " + getContext().getString(start ? R.string.start : R.string.menu) : super.spoken();
    }

    // ---- Drawing ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds) || seen < 1;
        seen = Math.min(1, seen + seconds / 0.3f);
        startPosition = Motion.approach(startPosition, start ? 1 : 0, seconds);
        if (lines.isEmpty()) return moving;
        int goal = page == HOME && line == CHANNELS ? place[CHANNELS] / inPage() : Math.round(scroll);
        scroll = Motion.approach(scroll, goal, seconds * 0.7f);
        int rows = page == SETTINGS ? place[0] / SETTINGS_SEEN : Math.round(settingsScroll);
        settingsScroll = Motion.approach(settingsScroll, rows, seconds * 0.8f);
        return moving || scroll != goal || settingsScroll != rows || startPosition != (start ? 1 : 0);
    }

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        float soft = ScoreMenu.ease(seen);
        boolean list = page == SETTINGS || page == NEWS, wasList = before == SETTINGS || before == NEWS;
        // A list comes from below, over the televisions. When a page is there it covers all of them
        if (page == HOME || seen < 1 || lines.isEmpty()) {
            fill(Color.WHITE);
            drawInto(canvas, paper, 0, 0, width, 1080);
            drawHome(canvas, width, now);
        }
        if (lines.isEmpty()) return;
        if (list) drawList(canvas, width, now, page, soft);
        else if (page == HOME && wasList && seen < 1) drawList(canvas, width, now, before, 1 - soft);
        if (page == CHANNEL) drawChannel(canvas, width, now, soft);
        else if (page == HOME && before == CHANNEL && seen < 1 && line == CHANNELS) drawChannel(canvas, width, now, 1 - soft);
    }

    private void drawHome(Canvas canvas, float width, long now) {
        int across = across(), inPage = inPage();
        float side = (width - across * STEP_X + STEP_X - WIDE) / 2, page = across * STEP_X;
        List<Apps.Item> apps = home.isEmpty() ? Collections.emptyList() : home.get(CHANNELS);
        int pages = Math.max(1, (apps.size() + inPage - 1) / inPage);
        for (int i = (int) scroll * inPage; i < pages * inPage; i++) {
            float left = side + (i / inPage * across + i % inPage % across) * STEP_X - scroll * page;
            // The next page looks in at the side
            if (left > width || left + WIDE < 0) continue;
            drawTelevision(canvas, i < apps.size() ? apps.get(i) : null, left, TOP + i % inPage / across * STEP_Y);
        }
        for (int way = -1; way <= 1; way += 2) {
            if (way < 0 ? scroll < 0.5f : scroll > pages - 1.5f) continue;
            drawArrow(canvas, way < 0 ? 44 : width - 44, TOP + STEP_Y + HIGH / 2, way, now);
        }
        drawBand(canvas, width);
        if (lines.isEmpty() || this.page == SETTINGS || this.page == NEWS || line != CHANNELS || lines != home) return;

        int i = place[CHANNELS];
        float left = side + (i / inPage * across + i % inPage % across) * STEP_X - scroll * page, top = TOP + i % inPage / across * STEP_Y;
        canvas.save();
        canvas.translate(left, top);
        float beat = 0.75f + 0.25f * (float) Math.sin(now / 260.0);
        stroke(fade(BLUE, 0.3f * beat), 22);
        canvas.drawPath(screen, paint);
        stroke(BLUE, 9);
        canvas.drawPath(screen, paint);
        stroke(fade(Color.WHITE, 0.55f * beat), 3);
        canvas.drawPath(screen, paint);
        canvas.restore();
        drawName(canvas, width, chosen().name, left + WIDE / 2, top + HIGH - 8);
    }

    private void drawTelevision(Canvas canvas, Apps.Item item, float left, float top) {
        canvas.save();
        canvas.translate(left, top);
        // A soft shadow under it
        stroke(0x12000000, 16);
        canvas.drawPath(screen, paint);
        if (item == null) {
            fill(EMPTY);
            canvas.drawPath(screen, paint);
            stroke(0x14000000, 3);
            for (int i = 1; i < 6; i++) canvas.drawLine(14, i * HIGH / 6, WIDE - 14, i * HIGH / 6, paint);
        } else {
            fill(Color.WHITE);
            drawInto(canvas, pictures.computeIfAbsent(item, this::drawPicture), 0, 0, WIDE, HIGH);
        }
        stroke(item == null ? 0xFFCDD1D3 : EDGE, 5);
        canvas.drawPath(screen, paint);
        canvas.restore();
    }

    private void drawArrow(Canvas canvas, float x, float y, int way, long now) {
        x += way * 7 * (float) Math.sin(now / 300.0);
        Path arrow = new Path();
        arrow.moveTo(x + 22 * way, y);
        arrow.lineTo(x - 20 * way, y - 44);
        arrow.lineTo(x - 20 * way, y + 44);
        arrow.close();
        stroke(BLUE, 9);
        canvas.drawPath(arrow, paint);
        fill(0xFFD6F4FF);
        canvas.drawPath(arrow, paint);
    }

    /** The name of the chosen one on a small light plate under it. */
    private void drawName(Canvas canvas, float width, String name, float x, float y) {
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(38);
        name = shorten(name, 560);
        float half = text.measureText(name) / 2 + 34;
        x = Math.max(half + 16, Math.min(width - half - 16, x));
        fill(0x26000000);
        canvas.drawRoundRect(x - half - 1, y + 4, x + half + 3, y + 70, 33, 33, paint);
        fill(0xFFF9FAFA);
        canvas.drawRoundRect(x - half, y, x + half, y + 64, 32, 32, paint);
        stroke(0xFFC2C7CA, 3);
        canvas.drawRoundRect(x - half, y, x + half, y + 64, 32, 32, paint);
        text.setColor(DARK_LETTERS);
        canvas.drawText(name, x, y + 46, text);
    }

    /** The lower part with the clock, the date and the two round buttons. */
    private void drawBand(Canvas canvas, float width) {
        if (width != bandWidth) shapeBand(width);
        fill(Color.WHITE);
        paint.setShader(bandColours);
        canvas.drawPath(band, paint);
        paint.setShader(null);
        canvas.save();
        canvas.translate(0, 9);
        stroke(0x1C000000, 14);
        canvas.drawPath(bandEdge, paint);
        canvas.restore();
        stroke(BLUE, 6);
        canvas.drawPath(bandEdge, paint);

        String time = clock();
        if (!time.equals(dateTime)) {
            dateTime = time;
            date = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEMd"), new Date()).toString();
        }
        drawClock(canvas, time, width / 2);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(DATE_SIZE);
        text.setColor(LETTERS);
        canvas.drawText(date, width / 2, DATE_Y, text);
        drawButton(canvas, 0, BUTTON_X, -1);
        drawButton(canvas, 1, width - BUTTON_X, 1);
    }

    private void shapeBand(float width) {
        bandWidth = width;
        for (Path path : new Path[]{band, bandEdge}) {
            path.rewind();
            path.moveTo(-20, SIDE_Y);
            path.lineTo(width * 0.16f, SIDE_Y);
            path.cubicTo(width * 0.235f, SIDE_Y, width * 0.24f, MIDDLE_Y, width * 0.32f, MIDDLE_Y);
            path.lineTo(width * 0.68f, MIDDLE_Y);
            path.cubicTo(width * 0.76f, MIDDLE_Y, width * 0.765f, SIDE_Y, width * 0.84f, SIDE_Y);
            path.lineTo(width + 20, SIDE_Y);
        }
        band.lineTo(width + 20, 1080);
        band.lineTo(-20, 1080);
        band.close();
    }

    /** @param side -1 at the left edge, 1 at the right one */
    private void drawButton(Canvas canvas, int button, float x, int side) {
        boolean chosen = page == HOME && lines == home && line == BUTTONS;
        float near = chosen ? close(button, placePosition[BUTTONS]) : 0, size = BUTTON * (1 + 0.07f * near);
        canvas.save();
        canvas.translate(x, BUTTON_Y);
        // The hollow in which it lies reaches to the edge of the screen
        fill(0xFFC0C5C9);
        canvas.drawRoundRect(side < 0 ? -BUTTON_X - 200 : -118, -114, side < 0 ? 118 : BUTTON_X + 200, 118, 116, 116, paint);
        fill(0xFFD9DDE0);
        canvas.drawRoundRect(side < 0 ? -BUTTON_X - 200 : -114, -108, side < 0 ? 114 : BUTTON_X + 200, 118, 112, 112, paint);
        if (near > 0) {
            fill(fade(BLUE, 0.35f * near));
            canvas.drawCircle(0, 0, size + 17, paint);
        }
        fill(0x30000000);
        canvas.drawCircle(3, 7, size + 3, paint);
        fill(Color.WHITE);
        paint.setShader(roundColours);
        canvas.drawCircle(0, 0, size, paint);
        paint.setShader(null);
        stroke(BLUE, 6 + 3 * near);
        canvas.drawCircle(0, 0, size, paint);
        if (button == 0) {
            drawIcon(canvas, R.drawable.line_settings, 0, 0, 92, 0xFF8E9295);
        } else {
            drawIcon(canvas, R.drawable.line_news, 0, news.isEmpty() ? 0 : -16, 84, 0xFF8E9295);
            if (!news.isEmpty()) {
                text.setTextAlign(Paint.Align.CENTER);
                text.setTextSize(38);
                text.setColor(LETTERS);
                canvas.drawText(String.valueOf(news.size()), 0, 58, text);
            }
        }
        canvas.restore();
    }

    /** In digits made of seven lines. What is no digit, like AM, is written small after them. */
    private void drawClock(Canvas canvas, String time, float x) {
        int end = time.length();
        while (end > 0 && !Character.isDigit(time.charAt(end - 1))) end--;
        String rest = time.substring(end).trim();
        time = time.substring(0, end);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(40);
        float wide = -20, last = rest.isEmpty() ? 0 : 24 + text.measureText(rest);
        for (int i = 0; i < time.length(); i++) wide += Character.isDigit(time.charAt(i)) ? 74 : 38;
        x -= (wide + last) / 2;
        float top = CLOCK_Y - CLOCK_HIGH / 2;
        for (int i = 0; i < time.length(); i++) {
            int digit = Character.digit(time.charAt(i), 10);
            if (digit < 0) {
                fill(DIGITS);
                canvas.drawRect(x + 3, top + 20, x + 14, top + 31, paint);
                canvas.drawRect(x + 3, top + 51, x + 14, top + 62, paint);
                x += 38;
            } else {
                drawDigit(canvas, SEGMENTS[digit], x, top);
                x += 74;
            }
        }
        text.setColor(DIGITS);
        canvas.drawText(rest, x + 4, top + CLOCK_HIGH, text);
    }

    private void drawDigit(Canvas canvas, int on, float x, float top) {
        float wide = 54, half = CLOCK_HIGH / 2;
        stroke(DIGITS, 10);
        if ((on & 64) != 0) canvas.drawLine(x + 7, top + 5, x + wide - 7, top + 5, paint);
        if ((on & 32) != 0) canvas.drawLine(x + 5, top + 7, x + 5, top + half - 2, paint);
        if ((on & 16) != 0) canvas.drawLine(x + wide - 5, top + 7, x + wide - 5, top + half - 2, paint);
        if ((on & 8) != 0) canvas.drawLine(x + 7, top + half, x + wide - 7, top + half, paint);
        if ((on & 4) != 0) canvas.drawLine(x + 5, top + half + 2, x + 5, top + CLOCK_HIGH - 7, paint);
        if ((on & 2) != 0) canvas.drawLine(x + wide - 5, top + half + 2, x + wide - 5, top + CLOCK_HIGH - 7, paint);
        if ((on & 1) != 0) canvas.drawLine(x + 7, top + CLOCK_HIGH - 5, x + wide - 7, top + CLOCK_HIGH - 5, paint);
    }

    /** The television grows from its place until it fills the screen. @param open from 0 to 1 */
    private void drawChannel(Canvas canvas, float width, long now, float open) {
        Apps.Item item = chosen();
        int across = across(), inPage = inPage(), i = place[CHANNELS];
        float side = (width - across * STEP_X + STEP_X - WIDE) / 2;
        float left = mix(side + (i / inPage * across + i % inPage % across) * STEP_X - scroll * across * STEP_X, 0, open);
        float top = mix(TOP + i % inPage / across * STEP_Y, 0, open), right = left + mix(WIDE, width, open), bottom = top + mix(HIGH, 1080, open);
        Bitmap picture = faded.computeIfAbsent(item, app -> fadeEdges(app.picture.bitmap));
        canvas.save();
        Path corners = new Path();
        corners.addRoundRect(left, top, right, bottom, CORNER * (1 - open), CORNER * (1 - open), Path.Direction.CW);
        canvas.clipPath(corners);
        fill(Color.WHITE);
        canvas.drawRect(left, top, right, bottom, paint);
        drawInto(canvas, backs.computeIfAbsent(item, app -> coloursOf(app.picture.bitmap)), left, top, right, bottom);
        // The picture does not fill the screen, or else it is not sharp. The board covers the lower part, so it moves up
        float high = (bottom - top) * (isBanner(picture) ? mix(1, 0.62f, open) : mix(0.76f, 0.4f, open));
        float wide = high * picture.getWidth() / picture.getHeight(), x = (left + right) / 2, middle = mix((top + bottom) / 2, 350, open);
        drawInto(canvas, picture, x - wide / 2, middle - high / 2, x + wide / 2, middle + high / 2);
        canvas.restore();
        if (open < 0.5f) return;

        float rest = (open - 0.5f) * 2, y = 400 * (1 - rest);
        if (item != written) write(item, width);
        fill(fade(Color.BLACK, 0.62f * rest));
        canvas.drawRect(0, 650, width, BOARD_Y + 4, paint);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(56);
        text.setColor(fade(Color.WHITE, rest));
        canvas.drawText(shorten(item.name, width * 0.86f), width / 2, 716, text);
        text.setTextSize(33);
        text.setColor(fade(0xFFD5DADC, rest));
        canvas.drawText(told, width / 2, 770, text);

        canvas.save();
        canvas.translate(0, y);
        fill(0xFF1C1E20);
        canvas.drawRect(0, BOARD_Y, width, 1080, paint);
        float edge = width * BOARD_X;
        Path board = new Path();
        board.moveTo(edge, BOARD_Y);
        board.lineTo(width - edge, BOARD_Y);
        board.cubicTo(width - edge - 8, 960, width - edge - 20, 1040, width - edge - 120, 1046);
        board.lineTo(edge + 120, 1046);
        board.cubicTo(edge + 20, 1040, edge + 8, 960, edge, BOARD_Y);
        board.close();
        fill(0xFFDCDFDE);
        canvas.drawPath(board, paint);
        stroke(0xFFF6F7F7, 5);
        canvas.drawPath(board, paint);
        for (int button = 0; button < 2; button++) {
            drawPill(canvas, width * PILL_X[button], width * PILL_WIDE, getContext().getString(button == 1 ? R.string.start : R.string.menu),
                    button == 1 ? startPosition : 1 - startPosition, now);
        }
        canvas.restore();
    }

    private void write(Apps.Item item, float width) {
        written = item;
        Facts.App app = facts.app(item.id);
        text.setTextSize(33);
        String gap = "      ";
        told = shorten(say(R.string.last_opened, ago(app.last)) + gap + say(R.string.times_opened, String.valueOf(app.opened)) + gap
                + say(R.string.trophies, getContext().getString(R.string.place_of, Facts.earned(app.trophies).size(), app.trophies.size())) + gap
                + say(R.string.size, Facts.size(app.size)), width - 80);
    }

    private String say(int what, String how) {
        return getContext().getString(R.string.fact, getContext().getString(what), how);
    }

    private void drawPill(Canvas canvas, float left, float wide, String name, float near, long now) {
        float round = PILL_HIGH / 2;
        canvas.save();
        canvas.translate(left, PILL_Y);
        if (near > 0) {
            stroke(fade(BLUE, near * (0.35f + 0.12f * (float) Math.sin(now / 260.0))), 26);
            canvas.drawRoundRect(0, 0, wide, PILL_HIGH, round, round, paint);
        }
        fill(Color.WHITE);
        paint.setShader(pillColours);
        canvas.drawRoundRect(0, 0, wide, PILL_HIGH, round, round, paint);
        paint.setShader(null);
        stroke(near > 0.5f ? BLUE : SOFT_BLUE, 5 + 4 * near);
        canvas.drawRoundRect(0, 0, wide, PILL_HIGH, round, round, paint);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(62);
        text.setColor(DARK_LETTERS);
        canvas.drawText(name, wide / 2, round + 22, text);
        canvas.restore();
    }

    // ---- The settings and the letters ----

    private void drawList(Canvas canvas, float width, long now, int which, float open) {
        canvas.save();
        canvas.translate(0, 1080 * (1 - open));
        fill(Color.WHITE);
        drawInto(canvas, paper, 0, 0, width, 1080);
        fill(0xFFDDE1E3);
        canvas.drawRect(0, 0, width, 136, paint);
        fill(BLUE);
        canvas.drawRect(0, 136, width, 141, paint);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(58);
        text.setColor(LETTERS);
        canvas.drawText(getContext().getString(which == SETTINGS ? R.string.column_settings : R.string.news), 90, 90, text);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(38);
        String right = which == NEWS ? date : Build.VERSION.RELEASE == null ? "" : getContext().getString(R.string.version) + " " + Build.VERSION.RELEASE;
        canvas.drawText(right, width - 90, 84, text);
        if (which == SETTINGS) drawSettings(canvas, width, now);
        else drawLetters(canvas, width);

        // How to go back
        float x = width / 2, y = 1006;
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(40);
        String back = getContext().getString(R.string.back);
        float half = (text.measureText(back) + 74) / 2;
        fill(LETTERS);
        canvas.drawCircle(x - half + 27, y, 27, paint);
        drawKey(canvas, true, x - half + 27, y, 26, Color.WHITE);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(40);
        text.setColor(LETTERS);
        canvas.drawText(back, x - half + 74, y + 14, text);
        canvas.restore();
    }

    private void drawSettings(Canvas canvas, float width, long now) {
        int pages = (settings.size() + SETTINGS_SEEN - 1) / SETTINGS_SEEN, chosen = page == SETTINGS ? place[0] : -1;
        float wide = Math.min(1240, width - 300), left = (width - wide) / 2;
        for (int i = 0; i < settings.size(); i++) {
            float x = left + (i / SETTINGS_SEEN - settingsScroll) * width;
            if (x > width || x + wide < 0) continue;
            Apps.Item item = settings.get(i);
            canvas.save();
            canvas.translate(x, ROW_Y + i % SETTINGS_SEEN * ROW_STEP);
            if (i == chosen) {
                stroke(fade(BLUE, 0.32f + 0.1f * (float) Math.sin(now / 260.0)), 22);
                canvas.drawRoundRect(0, 0, wide, ROW_HIGH, 30, 30, paint);
            }
            fill(Color.WHITE);
            paint.setShader(rowColours);
            canvas.drawRoundRect(0, 0, wide, ROW_HIGH, 30, 30, paint);
            paint.setShader(null);
            stroke(i == chosen ? BLUE : SOFT_BLUE, i == chosen ? 8 : 4);
            canvas.drawRoundRect(0, 0, wide, ROW_HIGH, 30, 30, paint);
            drawIcon(canvas, icons.getOrDefault(item.id, R.drawable.line_settings), 74, ROW_HIGH / 2, 64, i == chosen ? BLUE : 0xFF9A9EA1);
            text.setTextAlign(Paint.Align.LEFT);
            text.setTextSize(44);
            text.setColor(DARK_LETTERS);
            canvas.drawText(shorten(item.name, wide - 170), 134, 54, text);
            text.setTextSize(28);
            text.setColor(0xFF868A8D);
            canvas.drawText(shorten(item.about, wide - 170), 134, 95, text);
            canvas.restore();
        }
        if (settingsScroll > 0.5f) drawArrow(canvas, 90, 530, -1, now);
        if (settingsScroll < pages - 1.5f) drawArrow(canvas, width - 90, 530, 1, now);
        // Which page it is
        for (int i = 0; i < pages; i++) {
            float near = close(i, settingsScroll);
            fill(0xFFC4C9CC);
            canvas.drawCircle(width / 2 + (i - (pages - 1) / 2f) * 38, 926, 9, paint);
            fill(fade(BLUE, near));
            canvas.drawCircle(width / 2 + (i - (pages - 1) / 2f) * 38, 926, 11, paint);
        }
    }

    /** A sheet of paper for every new app. */
    private void drawLetters(Canvas canvas, float width) {
        if (news.isEmpty()) {
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(48);
            text.setColor(LETTERS);
            canvas.drawText(getContext().getString(R.string.whats_new_none), width / 2, 540, text);
            return;
        }
        float step = (width - 140) / LETTERS_ACROSS, wide = step - 34, high = wide * HIGH / WIDE * 0.62f;
        for (int i = 0; i < news.size(); i++) {
            boolean chosen = page == NEWS && place[0] == i;
            canvas.save();
            canvas.translate(87 + i % LETTERS_ACROSS * step, LETTER_Y + i / LETTERS_ACROSS * LETTER_STEP);
            fill(0x22000000);
            canvas.drawRoundRect(5, 8, wide + 5, LETTER_HIGH + 8, 14, 14, paint);
            fill(Color.WHITE);
            canvas.drawRoundRect(0, 0, wide, LETTER_HIGH, 14, 14, paint);
            float half = high * WIDE / HIGH / 2;
            drawInto(canvas, pictures.computeIfAbsent(news.get(i), this::drawPicture), wide / 2 - half, 22, wide / 2 + half, 22 + high);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(36);
            text.setColor(DARK_LETTERS);
            canvas.drawText(shorten(news.get(i).name, wide - 40), wide / 2, high + 74, text);
            text.setTextSize(29);
            text.setColor(0xFF868A8D);
            canvas.drawText(newsLines.get(i), wide / 2, high + 116, text);
            canvas.drawText(newsTimes.get(i), wide / 2, high + 152, text);
            stroke(chosen ? BLUE : 0xFFCDD2D5, chosen ? 9 : 3);
            canvas.drawRoundRect(0, 0, wide, LETTER_HIGH, 14, 14, paint);
            canvas.restore();
        }
    }

    @Override
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        float left = width - 720 * seen, top = 60;
        fill(0xFFF9FAFA);
        canvas.drawRoundRect(left, top, left + 660, top + 130, 40, 40, paint);
        stroke(BLUE, 6);
        canvas.drawRoundRect(left, top, left + 660, top + 130, 40, 40, paint);
        drawIcon(canvas, note.icon, left + 74, top + 65, 64, BLUE);
        drawNoteText(canvas, note, left + 134, top + 56, 490, 34, DARK_LETTERS, LETTERS);
    }

    // ---- Made once ----

    private Bitmap drawPicture(Apps.Item item) {
        Bitmap bitmap = Bitmap.createBitmap(mask.getWidth(), mask.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawPicture(canvas, item.picture.bitmap, softColours(item.picture.bitmap, WIDE / HIGH), 0, 0, bitmap.getWidth(), bitmap.getHeight(), 0.76f, 0.5f);
        Paint cut = new Paint();
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        canvas.drawBitmap(mask, 0, 0, cut);
        bitmap.setHasMipMap(true);
        return bitmap;
    }

    /** A wide picture without hard edges, so that it can lie on its own colours. */
    private static Bitmap fadeEdges(Bitmap picture) {
        if (!isBanner(picture)) return picture;
        int width = picture.getWidth(), height = picture.getHeight();
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawBitmap(picture, 0, 0, null);
        int[] colours = {0, Color.BLACK, Color.BLACK, 0};
        float[] stops = {0, 0.16f, 0.84f, 1};
        cover(canvas, width, height, new LinearGradient(0, 0, width, 0, colours, stops, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN);
        cover(canvas, width, height, new LinearGradient(0, 0, 0, height, colours, stops, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN);
        return bitmap;
    }

    /** The shape of an old television, its sides are a bit round. */
    private static Path screen(float wide, float high) {
        float round = 4, corner = CORNER;
        Path path = new Path();
        path.moveTo(corner, 2);
        path.quadTo(wide / 2, -round, wide - corner, 2);
        path.quadTo(wide - 3, 4, wide - 2, corner);
        path.quadTo(wide + round, high / 2, wide - 2, high - corner);
        path.quadTo(wide - 3, high - 4, wide - corner, high - 2);
        path.quadTo(wide / 2, high + round, corner, high - 2);
        path.quadTo(3, high - 4, 2, high - corner);
        path.quadTo(-round, high / 2, 2, corner);
        path.quadTo(3, 4, corner, 2);
        path.close();
        return path;
    }

    private static Bitmap drawMask() {
        int width = 368;
        Bitmap bitmap = Bitmap.createBitmap(width, Math.round(width * HIGH / WIDE), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.scale(width / WIDE, width / WIDE);
        canvas.drawPath(screen(WIDE, HIGH), new Paint(Paint.ANTI_ALIAS_FLAG));
        return bitmap;
    }

    /** White with very fine stripes. */
    private static Bitmap drawPaper() {
        Bitmap bitmap = Bitmap.createBitmap(1, 270, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < 270; y++) bitmap.setPixel(0, y, y % 2 == 0 ? WHITE : STRIPE);
        return bitmap;
    }

    private static Shader down(float from, float to, int[] colours) {
        return new LinearGradient(0, from, 0, to, colours, null, Shader.TileMode.CLAMP);
    }
}
