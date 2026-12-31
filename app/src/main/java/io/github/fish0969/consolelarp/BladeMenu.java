package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Rect;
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
 * Pages in one strong soft colour each, between tall curved blades of metal. Every blade has a tab with the name of
 * its page. The next page slides across the screen together with its blade. For the achievements the blades make room.
 */
final class BladeMenu extends ScoreMenu {

    // Looks: change these freely
    private static final int METAL_LEFT = 0xFFA6A8A7, METAL_RIGHT = 0xFFC4C7C5, BLADE = 0xFFCBCECC, OWN_BLADE = 0xFFDFE1E0;
    private static final int TAB = 0xFFAFB2B1, DARK = 0xFF323633, LETTERS = 0xE8120E0A, WHITE = 0xFFEFEDE8;
    private static final int BUTTON = 0xFF3FAF3A, BACK_BUTTON = 0xFFC8372A;
    /** The colours of a page: at the top, in the middle, its cloudy light, at the bottom, and the upper and the lower band. */
    private static final int[][] COLOURS = new int[Apps.NAMES.length][];
    static {
        COLOURS[Apps.HOME] = new int[]{0xFFA97C4C, 0xFFC78E36, 0xFFDDBA44, 0xFFB2965A, 0xFF9E5F27, 0xFFC28A34};
        COLOURS[Apps.VIDEO] = new int[]{0xFF6C93B4, 0xFF4C92CC, 0xFF6CC0F0, 0xFF7C9DB4, 0xFF2F659C, 0xFF3F7FB4};
        COLOURS[Apps.GAMES] = new int[]{0xFF6DA262, 0xFF55AB48, 0xFF7ADB5C, 0xFF6BA262, 0xFF397F32, 0xFF458C3C};
        COLOURS[Apps.MUSIC] = new int[]{0xFFB47A98, 0xFFCB5F92, 0xFFF08CB6, 0xFFB4859C, 0xFF98305F, 0xFFAF4A7A};
        COLOURS[Apps.PHOTOS] = new int[]{0xFF6AA5A0, 0xFF3EAAA0, 0xFF6CDCCB, 0xFF72A5A0, 0xFF1F7871, 0xFF318A82};
        COLOURS[Apps.APPS] = new int[]{0xFFB47A6C, 0xFFCC6650, 0xFFF09A74, 0xFFB48A7E, 0xFF9A3527, 0xFFB04F3C};
        COLOURS[Apps.SETTINGS] = new int[]{0xFF9A7EC0, 0xFF9C7AE0, 0xFFB48CFF, 0xFF8C7CAA, 0xFF7E55B8, 0xFF6A5C86};
    }
    // The blades: from one to the next, the wide of one, how much they are curved, and where the middle of the curve is
    private static final float STEP = 70, WIDE = 80, CURVE = 33, CURVE_Y = 510;
    private static final float PAGE_WIDE = 1284, LEAST_SIDE = 40;
    private static final float TITLE_X = 51, TITLE_Y = 78, TITLE_SIZE = 50, TAB_SIZE = 46;
    /** How much thicker the letters are than those of the font. */
    private static final float STRONGER = 0.9f;
    // The rows, as they are on a page that is PAGE_WIDE
    private static final float ROW = 76, ROW_X = 47, ROW_RIGHT = 626, NAME_X = 138, NAME_SIZE = 41;
    private static final float ROWS_Y = 162, HOME_ROWS_Y = 354, ROWS_END = 885;
    // The box of the first page, and the picture and the text at the right
    private static final float BOX_X = 33, BOX_RIGHT = 633, BOX_Y = 114, BOX_END = 339;
    private static final float ABOUT_X = 680, PICTURE_Y = 114, PICTURE_HIGH = 214, ABOUT_SIZE = 39, ABOUT_LINE = 52;
    /** How strong the light behind the chosen row is, from left to right. */
    private static final float[] BAR_LIGHT = {0.12f, 0.17f, 0.3f, 0.47f, 0.61f, 0.68f, 0.61f, 0.45f, 0.27f, 0.12f, 0};
    // The long button at the bottom of the first page, and the round one at its left
    private static final float PILL_X = 51, PILL_Y = 842, PILL_HIGH = 74, KNOB_X = 88, KNOB = 57, PILL_NAME_X = 166;
    // The box with the news on the first page
    private static final float NEWS_Y = 606, NEWS_END = 766;
    private static final int NEWS = 0xF0484D4E;
    // The page of the achievements: how wide it is, its list, and the box beside the list
    private static final float GOALS_WIDE = 1424, GOALS_Y = 236, GOALS_LIST = 690;
    private static final int GOALS_SEEN = 7;
    private static final float BAND = 98, LOWER_BAND = 918, HINT_Y = 1013;

    /** The order of the pages, by the kinds in Apps. */
    private static final int[] ORDER = {Apps.HOME, Apps.VIDEO, Apps.GAMES, Apps.MUSIC, Apps.PHOTOS,
            Apps.APPS, Apps.SETTINGS};

    // The drawing of a blade has room for its shadow and its curve, and is higher than the screen because it moves down
    private static final int ART_X = 90, ART_WIDE = 220, RIGHT_ART_X = ART_WIDE - ART_X - (int) WIDE, ART_Y = 114, ART_HIGH = 1200, STRIP = 60;

    private static final class Page {
        final int kind;
        final String title, tab;
        final List<Apps.Item> items;
        /** How many of them are rows. The first page also has the news and a long button, which are somewhere else, or -1. */
        int rows, newsPlace = -1, buttonPlace = -1;
        /** What the text at the right is about, and its lines. */
        Apps.Item shown;
        String[] name;
        final List<String> about = new ArrayList<>();
        /** A bar below the lines, from 0 to 1, or -1 for none. */
        float bar;
        /** The line under a long list, like "3 of 12". */
        String place;
        /** How far the picture at the right has come, from 0 to 1. */
        float seen = 1;

        Page(int kind, String title, List<Apps.Item> items) {
            this.kind = kind;
            this.title = title;
            this.tab = title.toLowerCase(Locale.ENGLISH);
            this.items = items;
            rows = items.size();
        }
    }

    private final List<Page> pages = new ArrayList<>();
    private final Map<String, Integer> pageIcons;
    private List<Apps.Column> columns;
    /** What is in the box of the first page: names and numbers. */
    private final String[] boxNames = new String[3], boxNumbers = new String[3];
    /** The achievement that the box beside the list is about, and how to earn it. */
    private Goal told;
    private String[] howTo;
    private String goalPlace;
    private int firstGoal;
    private float goalScroll;

    private final Typeface semibold;
    private final Rect strip = new Rect();
    private final Bitmap metal = drawMetal(), blade = drawBlade(null), rightBlade = mirrored(blade), wall = drawWall();
    private final Bitmap bar = drawBar(), corner = drawCorner(), side = drawSide(), ball = drawBall(BUTTON), redBall = drawBall(BACK_BUTTON);
    /** By kind: the blade of the open page, its background, and the colours of its bands. */
    private final Bitmap[] ownBlades = new Bitmap[COLOURS.length], clouds = new Bitmap[COLOURS.length];
    private final Shader[] upper = new Shader[COLOURS.length], lower = new Shader[COLOURS.length];
    private Shader pillLight;
    private final Path upperBand = new Path(), lowerBand = new Path(), upperLight = new Path(), lowerLight = new Path();

    /** By kind, because they stay when the apps are loaded again. */
    private final int[] first = new int[COLOURS.length];
    private final float[] scroll = new float[COLOURS.length];
    /** How wide a page is, and where the first blade is. */
    private float pageWide, firstBlade, madeFor;

    BladeMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        semibold = Typeface.createFromAsset(context.getAssets(), "selawik-semibold.ttf");
        pageIcons = loadPageIcons();
        text.setLetterSpacing(0.03f);
        // A bit stronger than the font, but not as strong as its next one
        text.setStyle(Paint.Style.FILL_AND_STROKE);
        text.setStrokeWidth(STRONGER);
    }

    // ---- What is on which page ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        this.columns = columns;
        List<List<Apps.Item>> kinds = Apps.byKind(columns);
        List<Apps.Item> recent = recent(columns, facts), home = new ArrayList<>(), pagesOfHome = new ArrayList<>(kinds.get(Apps.HOME));
        prepare(recent);
        // The last settings page of the first kind is the long button, the others go to the settings
        pagesOfHome.removeIf(item -> item.about == null);
        Apps.Item button = pagesOfHome.isEmpty() ? null : pagesOfHome.remove(pagesOfHome.size() - 1);
        kinds.get(Apps.SETTINGS).addAll(0, pagesOfHome);
        home.add(card);
        home.addAll(recent.subList(0, Math.min(recent.size(), news.isEmpty() ? 4 : 2)));
        int rows = home.size();
        if (!news.isEmpty()) home.add(news.get(spot));
        if (button != null) home.add(button);
        kinds.set(Apps.HOME, home);

        boxNames[0] = getContext().getString(R.string.column_apps);
        boxNames[1] = getContext().getString(R.string.points_name);
        boxNames[2] = card.name;
        boxNumbers[0] = String.valueOf(recent.size());
        boxNumbers[1] = score;
        boxNumbers[2] = String.valueOf(Facts.earned(facts.trophies).size());
        pages.clear();
        List<List<Apps.Item>> lines = new ArrayList<>();
        for (int kind : ORDER) {
            List<Apps.Item> items = kinds.get(kind);
            if (items.isEmpty()) continue;
            Page page = new Page(kind, getContext().getString(Apps.NAMES[kind]), items);
            if (kind == Apps.HOME) {
                page.rows = rows;
                if (!news.isEmpty()) page.newsPlace = rows;
                if (button != null) page.buttonPlace = items.size() - 1;
            }
            pages.add(page);
            lines.add(items);
            if (clouds[kind] != null) continue;
            int[] colours = COLOURS[kind];
            ownBlades[kind] = drawBlade(colours);
            clouds[kind] = drawClouds(colours);
            upper[kind] = new LinearGradient(0, 0, 0, BAND, blend(colours[4], colours[0], 0.55f), colours[4], Shader.TileMode.CLAMP);
            lower[kind] = new LinearGradient(0, LOWER_BAND, 0, 1080, new int[]{blend(colours[5], Color.BLACK, 0.12f),
                    colours[5], blend(colours[5], colours[2], 0.18f)}, new float[]{0, 0.35f, 1}, Shader.TileMode.CLAMP);
        }
        madeFor = 0;
        setMenu(lines, 0, news.isEmpty() ? -1 : rows, stayOn);
    }

    @Override
    String lineName() {
        return inside ? card.name : pages.get(line).title;
    }

    @Override
    void go(int x, int y) {
        if (!inside) {
            // Whoever is quick does not have to wait for the blades
            opened = 0;
            started = 1;
        }
        move(inside ? 0 : x, y);
    }

    /** While the achievements are open, their card is chosen on the first page. */
    private int placeOf(int index) {
        return inside ? 0 : place[index];
    }

    private float positionOf(int index) {
        return inside ? 0 : placePosition[index];
    }

    // ---- Drawing ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        for (int i = 0; i < pages.size(); i++) {
            Page page = pages.get(i);
            first[page.kind] = Math.min(Motion.firstSeen(first[page.kind], placeOf(i), rowsSeen(page)),
                    Math.max(0, page.items.size() - rowsSeen(page)));
            scroll[page.kind] = Motion.approach(scroll[page.kind], first[page.kind], seconds);
            page.seen = Motion.approach(page.seen, 1, seconds * 0.7f);
            moving |= scroll[page.kind] != first[page.kind] || page.seen != 1;
        }
        firstGoal = Motion.firstSeen(inside ? firstGoal : 0, inside ? place[0] : 0, GOALS_SEEN);
        goalScroll = Motion.approach(goalScroll, firstGoal, seconds);
        return moving || goalScroll != firstGoal;
    }

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        if (pages.isEmpty()) {
            drawMetal(canvas, 0, width);
            return;
        }
        if (width != madeFor) layOut(width);
        // At the start the blades come in from both sides
        float spread = Math.max(ease(opened), 1 - ease(started * 1.4f - 0.35f));
        if (spread > 0) {
            drawMetal(canvas, 0, width);
            drawSpread(canvas, width, spread);
            return;
        }

        // Everything before this blade is at the left, everything after it at the right, and it is on its way
        int moving = (int) Math.ceil(linePosition);
        float there = 1 - (moving - linePosition);
        boolean still = there == 1;
        // In the middle the pages cover the metal
        drawMetal(canvas, 0, leftOf(still ? moving : moving - 1) + WIDE / 2 + 2);
        drawMetal(canvas, rightOf(moving + 1) + CURVE + 10, width);
        for (int i = 0; i < moving - (still ? 0 : 1); i++) drawLeft(canvas, i);
        if (!still) {
            drawPage(canvas, moving - 1, leftOf(moving - 1));
            drawLeft(canvas, moving - 1);
        }
        float x = mix(rightOf(moving), leftOf(moving), there);
        canvas.save();
        canvas.clipRect(x + WIDE / 2, 0, rightOf(moving + 1) + CURVE + 12, 1080);
        drawPage(canvas, moving, x);
        canvas.restore();

        fill(Color.WHITE);
        // Only the last page ends there. With other blades before it, its edge would look out behind them
        if (moving == pages.size() - 1) canvas.drawBitmap(wall, rightOf(pages.size()) - ART_X, -ART_Y, paint);
        for (int i = pages.size() - 1; i > moving; i--) drawRight(canvas, i);
        if (still) drawLeft(canvas, moving);
        else drawMoving(canvas, moving, x, there);
    }

    /** What is behind everything, only between two places. */
    private void drawMetal(Canvas canvas, float from, float to) {
        canvas.save();
        canvas.clipRect(from, 0, to, 1080);
        fill(Color.WHITE);
        drawInto(canvas, metal, 0, 0, width(), 1080);
        canvas.restore();
    }

    /** The blades move away to both sides, and the open page gets as wide as the screen. */
    private void drawSpread(Canvas canvas, float width, float spread) {
        float left = spread * (leftOf(line) + WIDE + CURVE + 40), right = spread * (width - rightOf(line + 1) + 90);
        float from = leftOf(line) - left + WIDE / 2, to = rightOf(line + 1) + right + CURVE + 12, soft = ease(2 * spread);
        canvas.save();
        canvas.clipRect(from, 0, to, 1080);
        // Softly from the usual page to an empty one, and from there to the achievements
        if (soft < 1) {
            drawEmpty(canvas, from, to, 1);
            drawPage(canvas, line, leftOf(line));
        }
        drawEmpty(canvas, from, to, soft);
        if (opened > 0.5f) {
            drawGoals(canvas, width);
            drawEmpty(canvas, from, to, 1 - ease(2 * opened - 1));
        }
        canvas.restore();

        canvas.save();
        canvas.translate(right, 0);
        fill(Color.WHITE);
        if (line == pages.size() - 1) canvas.drawBitmap(wall, rightOf(pages.size()) - ART_X, -ART_Y, paint);
        for (int i = pages.size() - 1; i > line; i--) drawRight(canvas, i);
        canvas.translate(-right - left, 0);
        for (int i = 0; i <= line; i++) drawLeft(canvas, i);
        canvas.restore();
    }

    /** A page with straight bands and nothing on it. */
    private void drawEmpty(Canvas canvas, float left, float right, float alpha) {
        if (alpha == 0) return;
        int kind = pages.get(line).kind;
        fill(fade(Color.WHITE, alpha));
        drawInto(canvas, clouds[kind], left, 0, right, 1080);
        paint.setShader(upper[kind]);
        canvas.drawRect(left, 0, right, BAND, paint);
        paint.setShader(lower[kind]);
        canvas.drawRect(left, LOWER_BAND, right, 1080, paint);
        paint.setShader(null);
        fill(fade(Color.BLACK, 0.4f * alpha));
        canvas.drawRect(left, BAND - 1, right, BAND + 1, paint);
        canvas.drawRect(left, LOWER_BAND - 1, right, LOWER_BAND + 1, paint);
    }

    /** Where a blade is when its page was open or is open, and when it was not yet. */
    private float leftOf(int index) {
        return firstBlade + index * STEP;
    }

    private float rightOf(int index) {
        return leftOf(index) + pageWide + WIDE - STEP;
    }

    /** The further away its page is, the lower is the tab. */
    private float down(int index) {
        float away = Math.abs(index - linePosition);
        return Math.min(1, away) * 37 + Math.max(0, away - 1) * 15;
    }

    private void layOut(float width) {
        madeFor = width;
        pageWide = Math.min(PAGE_WIDE, width - pages.size() * STEP - 2 * LEAST_SIDE);
        firstBlade = (width - pages.size() * STEP - pageWide) / 2;
        makeBand(upperBand, -10, BAND, 0);
        makeBand(lowerBand, 1090, LOWER_BAND, 0);
        makeBand(upperLight, -10, BAND - 3, 20);
        makeBand(lowerLight, 1090, LOWER_BAND + 3, 20);
        pillLight = barLight(PILL_X, pageWide - 58);
        for (Page page : pages) page.shown = null;
    }

    /** A band from the edge of the screen to y, with round corners where it meets the blades. */
    private void makeBand(Path path, float edge, float y, float inside) {
        float up = y > edge ? -1 : 1, left = inside, right = pageWide - inside;
        path.reset();
        path.moveTo(left - 45 + inside, edge);
        path.lineTo(left - 28, y + up * 46);
        path.quadTo(left - 18, y, left + 36, y);
        path.lineTo(right - 36, y);
        path.quadTo(right + 18, y, right + 28, y + up * 46);
        path.lineTo(right + 45 - inside, edge);
        path.close();
    }

    private void drawRight(Canvas canvas, int index) {
        fill(Color.WHITE);
        canvas.drawBitmap(rightBlade, rightOf(index) - RIGHT_ART_X, down(index) - ART_Y, paint);
        drawTab(canvas, index, rightOf(index), 0);
    }

    private void drawLeft(Canvas canvas, int index) {
        canvas.save();
        canvas.translate(leftOf(index), down(index));
        fill(Color.WHITE);
        canvas.drawBitmap(blade, -ART_X, -ART_Y, paint);
        float own = close(index, linePosition);
        if (own > 0) {
            fill(fade(Color.WHITE, own));
            canvas.drawBitmap(ownBlades[pages.get(index).kind], -ART_X, -ART_Y, paint);
        }
        canvas.restore();
        drawTab(canvas, index, leftOf(index), 1);
    }

    /** On the way its curve turns around, and it gets the colour of its page. */
    private void drawMoving(Canvas canvas, int index, float x, float there) {
        float curve = 2 * there - 1;
        canvas.save();
        // Whole pixels on a screen of 720 and of 1080 lines, or the strips would be seen
        canvas.translate(x, Math.round(down(index) / 3) * 3);
        fill(Color.WHITE);
        drawBent(canvas, rightBlade, curve + 1, RIGHT_ART_X);
        fill(fade(Color.WHITE, Math.max(0, Math.min(1, there * 2.5f - 0.75f))));
        drawBent(canvas, ownBlades[pages.get(index).kind], curve - 1, ART_X);
        canvas.restore();
        drawTab(canvas, index, x, there);
    }

    /** The name on a blade, from top to bottom. */
    private void drawTab(Canvas canvas, int index, float x, float left) {
        text.setTypeface(normal);
        text.setTextSize(TAB_SIZE);
        text.setTextAlign(Paint.Align.LEFT);
        canvas.save();
        canvas.translate(x + mix(31, 26, left) + (2 * left - 1) * bow(ART_Y + 250), down(index) + 172);
        canvas.rotate(90);
        text.setColor(0x60FFFFFF);
        canvas.drawText(pages.get(index).tab, 1.5f, 2, text);
        text.setColor(0xB0181A18);
        canvas.drawText(pages.get(index).tab, 0, 0, text);
        canvas.restore();
    }

    /** @param blade where the blade at its left is */
    private void drawPage(Canvas canvas, int index, float blade) {
        Page page = pages.get(index);
        canvas.save();
        canvas.translate(blade + WIDE, 0);
        fill(Color.WHITE);
        drawInto(canvas, clouds[page.kind], -45, 0, pageWide + 45, 1080);
        paint.setShader(upper[page.kind]);
        canvas.drawPath(upperBand, paint);
        paint.setShader(lower[page.kind]);
        canvas.drawPath(lowerBand, paint);
        paint.setShader(null);
        fill(0x0CFFFFFF);
        canvas.drawPath(upperLight, paint);
        canvas.drawPath(lowerLight, paint);
        stroke(0x66000000, 2);
        canvas.drawPath(upperBand, paint);
        canvas.drawPath(lowerBand, paint);

        text.setTypeface(normal);
        text.setTextAlign(Paint.Align.LEFT);
        drawWhite(canvas, page.title, TITLE_X, TITLE_Y, TITLE_SIZE);
        if (page.kind != Apps.HOME) drawWhite(canvas, clock(), TITLE_X, HINT_Y, NAME_SIZE);
        drawHint(canvas, pageWide - 53, R.string.select, ball);
        float narrow = pageWide / PAGE_WIDE;
        if (page.kind == Apps.HOME) drawBox(canvas, BOX_X, BOX_RIGHT * narrow);
        float left = ABOUT_X * narrow, right = pageWide - 30;
        if (page.shown != page.items.get(placeOf(index))) describe(page, placeOf(index), right - left);
        drawRows(canvas, page, index, ROW_RIGHT * narrow);
        drawAbout(canvas, page, left, right);
        canvas.restore();
    }

    private void drawWhite(Canvas canvas, String words, float x, float y, float size) {
        text.setTextSize(size);
        text.setColor(0x80000000);
        canvas.drawText(words, x + 2, y + 2.5f, text);
        text.setColor(WHITE);
        canvas.drawText(words, x, y, text);
    }

    /** What a button does. x is the middle of its ball. */
    private void drawHint(Canvas canvas, float x, int words, Bitmap ball) {
        fill(Color.WHITE);
        drawInto(canvas, ball, x - 38, HINT_Y - 52, x + 38, HINT_Y + 24);
        text.setTextAlign(Paint.Align.RIGHT);
        drawWhite(canvas, getContext().getString(words), x - 40, HINT_Y, NAME_SIZE);
        text.setTypeface(semibold);
        drawKey(canvas, ball == redBall, x, HINT_Y - 12, 28, 0x80001000);
        drawKey(canvas, ball == redBall, x, HINT_Y - 14, 28, Color.WHITE);
        text.setTypeface(normal);
        text.setTextAlign(Paint.Align.LEFT);
    }

    /** Nobody in particular, the time, and what was reached. */
    private void drawBox(Canvas canvas, float left, float right) {
        drawFrame(canvas, left, BOX_Y, right, BOX_END);
        text.setColor(LETTERS);
        text.setTextSize(NAME_SIZE);
        canvas.drawText(shorten(player(), right - left - 190), left + 21, BOX_Y + 42, text);
        // On a narrow screen there is no room for the picture
        boolean narrow = right - left < 520;
        if (!narrow) {
            drawFramed(canvas, R.drawable.line_user, left + 25, BOX_Y + 80, 0xFFE4E6E4);
            drawFace(canvas, left + 84, BOX_Y + 139, 115, false, 1);
        }
        text.setColor(LETTERS);
        for (int i = 0; i < boxNames.length; i++) {
            canvas.drawText(boxNames[i], left + (narrow ? 21 : 163), BOX_Y + 96 + i * 50, text);
        }
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(clock(), right - 20, BOX_Y + 42, text);
        for (int i = 0; i < boxNumbers.length; i++) canvas.drawText(boxNumbers[i], right - 20, BOX_Y + 96 + i * 50, text);
        text.setTextAlign(Paint.Align.LEFT);
    }

    /** A box with round corners and a darker head. */
    private void drawFrame(Canvas canvas, float left, float top, float right, float bottom) {
        fill(0x30FFFFFF);
        canvas.drawRoundRect(left, top, right, bottom, 14, 14, paint);
        fill(0x38302010);
        canvas.drawRoundRect(left, top, right, top + 54, 14, 14, paint);
        stroke(0x8A201408, 3);
        canvas.drawRoundRect(left, top, right, bottom, 14, 14, paint);
        stroke(0x40FFFFFF, 2);
        canvas.drawRoundRect(left + 3, top + 3, right - 3, bottom - 3, 11, 11, paint);
    }

    /** An icon on a small grey picture. */
    private void drawFramed(Canvas canvas, int icon, float left, float top, int colour) {
        fill(0xFF6E7472);
        canvas.drawRect(left, top, left + 118, top + 118, paint);
        drawIcon(canvas, icon, left + 59, top + 63, 104, colour);
        stroke(0xA0201408, 3);
        canvas.drawRect(left, top, left + 118, top + 118, paint);
    }

    private void drawBar(Canvas canvas, float left, float y, float right, float part) {
        fill(0x50201408);
        canvas.drawRoundRect(left, y, right, y + 18, 9, 9, paint);
        fill(0xD8FFFFFF);
        canvas.drawRoundRect(left, y, mix(left + 18, right, part), y + 18, 9, 9, paint);
    }

    // ---- The news and the achievements ----

    /** A dark box, in which the news come up from below, one after the other. */
    private void drawNews(Canvas canvas, float left, float right, float chosen) {
        fill(NEWS);
        canvas.drawRoundRect(left, NEWS_Y, right, NEWS_END, 14, 14, paint);
        canvas.save();
        canvas.clipRect(left + 3, NEWS_Y + 3, right - 3, NEWS_END - 3);
        // Waves of light from the left edge
        for (int i = 0; i < 5; i++) {
            stroke(fade(Color.WHITE, 0.22f - 0.04f * i), 7);
            canvas.drawCircle(left - 20, (NEWS_Y + NEWS_END) / 2, 40 + 22 * i, paint);
        }
        if (chosen > 0) drawLight(canvas, (left + right) / 2, NEWS_END, right - left, 260, fade(Color.WHITE, 0.45f * chosen));
        float turn = ease(spotTurn), high = NEWS_END - NEWS_Y;
        if (turn < 1 && spotBefore < news.size()) drawNewsLine(canvas, spotBefore, left, right, -turn * high);
        drawNewsLine(canvas, spot, left, right, (1 - turn) * high);
        canvas.restore();
        stroke(blend(0xFF201408, Color.WHITE, chosen), 3 + chosen);
        canvas.drawRoundRect(left, NEWS_Y, right, NEWS_END, 14, 14, paint);
    }

    private void drawNewsLine(Canvas canvas, int index, float left, float right, float down) {
        Bitmap picture = news.get(index).picture.bitmap;
        float middle = (NEWS_Y + NEWS_END) / 2 + down, wide = Math.min(190, (right - left) * 0.32f);
        float high = Math.min(110, wide * picture.getHeight() / picture.getWidth()), x = left + 26;
        wide = high * picture.getWidth() / picture.getHeight();
        fill(Color.WHITE);
        drawInto(canvas, picture, x, middle - high / 2, x + wide, middle + high / 2);
        x += wide + 22;
        text.setTextSize(36);
        drawWhite(canvas, shorten(news.get(index).name, right - x - 18), x, middle - 8, 36);
        text.setTextSize(29);
        text.setColor(0xFFC9CECB);
        canvas.drawText(shorten(newsLines.get(index), right - x - 18), x, middle + 36, text);
    }

    private void drawGoals(Canvas canvas, float width) {
        int chosen = inside ? place[0] : 0;
        Goal goal = goals.get(chosen);
        float wide = Math.min(GOALS_WIDE, width - 160), list = ROW_X + GOALS_LIST * wide / GOALS_WIDE;
        float left = list + 36, right = ROW_X + wide;
        canvas.save();
        canvas.translate((width - wide) / 2 - ROW_X, 0);
        text.setTypeface(normal);
        text.setTextAlign(Paint.Align.LEFT);
        drawWhite(canvas, card.name, TITLE_X, TITLE_Y, TITLE_SIZE);
        drawWhite(canvas, level, TITLE_X, GOALS_Y - 46, NAME_SIZE);
        drawWhite(canvas, clock(), TITLE_X, HINT_Y, NAME_SIZE);
        drawHint(canvas, right - 32, R.string.back, redBall);
        text.setTextAlign(Paint.Align.RIGHT);
        drawWhite(canvas, score, right - 60, GOALS_Y - 46, NAME_SIZE);
        drawIcon(canvas, R.drawable.line_trophy, right - 26, GOALS_Y - 60, 44, WHITE);

        float barY = GOALS_Y + ((inside ? placePosition[0] : 0) - goalScroll) * ROW, end = GOALS_Y + GOALS_SEEN * ROW;
        text.setTextSize(NAME_SIZE);
        canvas.save();
        canvas.clipRect(0, GOALS_Y - 2, list + 20, end + 12);
        fill(Color.WHITE);
        drawInto(canvas, bar, ROW_X, barY, list, barY + ROW + 12);
        for (int i = (int) goalScroll; i < Math.min(goals.size(), goalScroll + GOALS_SEEN); i++) {
            Goal one = goals.get(i);
            float y = GOALS_Y + (i - goalScroll) * ROW;
            if (i > goalScroll) drawLine(canvas, list, y);
            drawIcon(canvas, R.drawable.line_trophy, (ROW_X + NAME_X) / 2 - 2.5f, y + ROW / 2 + 2.5f, 52, one.earned ? 0x90000000 : 0);
            drawIcon(canvas, R.drawable.line_trophy, (ROW_X + NAME_X) / 2 - 4, y + ROW / 2, 52, one.earned ? 0xF0F6F2EE : 0x60201408);
            text.setColor(fade(LETTERS, one.earned || i == chosen ? 1 : 0.6f));
            text.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(one.item.name, NAME_X, y + ROW / 2 + 14, text);
            text.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(one.points, list - 24, y + ROW / 2 + 14, text);
        }
        canvas.restore();
        drawLine(canvas, list, GOALS_Y);
        drawLine(canvas, list, end);
        drawSide(canvas, list, barY + ROW, ROWS_END - barY - ROW, 1);
        drawSide(canvas, list, barY, barY - GOALS_Y + 24, -1);
        text.setTextAlign(Paint.Align.LEFT);

        drawFrame(canvas, left, GOALS_Y, right, ROWS_END - 17);
        fill(0x38302010);
        canvas.drawRect(left + 2, GOALS_Y + 290, right - 2, GOALS_Y + 344, paint);
        text.setColor(LETTERS);
        text.setTextSize(NAME_SIZE);
        canvas.drawText(goal.item.name, left + 21, GOALS_Y + 41, text);
        canvas.drawText(getContext().getString(R.string.how_to_earn), left + 21, GOALS_Y + 331, text);
        drawFramed(canvas, R.drawable.line_trophy, left + 25, GOALS_Y + 90, goal.earned ? 0xFFF6F2EE : 0xFF4E5452);
        text.setTextSize(ABOUT_SIZE);
        if (goal != told) {
            told = goal;
            goalPlace = getContext().getString(R.string.place_of, chosen + 1, goals.size());
            howTo = wrap(goal.item.about, right - left - 42, 3);
        }
        text.setColor(LETTERS);
        canvas.drawText(goalPlace, list - 170, end + 52, text);
        canvas.drawText(goal.points, left + 168, GOALS_Y + 128, text);
        drawIcon(canvas, R.drawable.line_trophy, left + 168 + text.measureText(goal.points) + 32, GOALS_Y + 115, 40, LETTERS);
        canvas.drawText(shorten(goal.state, right - left - 188), left + 168, GOALS_Y + 180, text);
        if (!goal.earned) drawBar(canvas, left + 168, GOALS_Y + 200, right - 24, goal.progress);
        for (int i = 0; i < howTo.length; i++) canvas.drawText(howTo[i], left + 21, GOALS_Y + 396 + i * ABOUT_LINE, text);
        canvas.restore();
    }

    // ---- The rows of a page ----

    private static float rowsY(Page page) {
        return page.kind == Apps.HOME ? HOME_ROWS_Y : ROWS_Y;
    }

    /** How many rows fit on the page. A longer list needs room for the line with the numbers. */
    private static int rowsSeen(Page page) {
        int fit = (int) ((ROWS_END - rowsY(page)) / ROW);
        return page.rows > fit ? fit - 1 : fit;
    }

    private void drawRows(Canvas canvas, Page page, int index, float right) {
        float top = rowsY(page), away = scroll[page.kind], barY = top + (positionOf(index) - away) * ROW;
        int seen = rowsSeen(page), count = page.rows;
        if (page.newsPlace >= 0) drawNews(canvas, BOX_X, right + 7, close(page.newsPlace, positionOf(index)));
        if (page.buttonPlace >= 0) {
            drawPill(canvas, page.items.get(page.buttonPlace), close(page.buttonPlace, positionOf(index)));
        }
        float end = top + Math.min(seen, count) * ROW;

        canvas.save();
        canvas.clipRect(0, top - 2, right + 20, end + 12);
        fill(fade(Color.WHITE, Math.min(1, count - positionOf(index)))); // none when something below the rows is chosen
        drawInto(canvas, bar, ROW_X, barY, right, barY + ROW + 12);
        for (int i = (int) away; i < Math.min(count, away + seen); i++) {
            float y = top + (i - away) * ROW;
            if (i > away) drawLine(canvas, right, y);
            drawRow(canvas, page.items.get(i), y, right);
        }
        canvas.restore();
        drawLine(canvas, right, top);
        drawLine(canvas, right, end);
        if (page.kind != Apps.HOME) {
            drawSide(canvas, right, barY + ROW, ROWS_END - barY - ROW, 1);
            drawSide(canvas, right, barY, barY - top + 24, -1);
        }
        if (count <= seen) return;
        text.setTextSize(33);
        text.setColor(LETTERS);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(page.place, right - 60, end + 52, text);
        text.setTextAlign(Paint.Align.LEFT);
    }

    /** The last thing on the first page is a long button of glass. */
    private void drawPill(Canvas canvas, Apps.Item item, float chosen) {
        float top = PILL_Y - PILL_HIGH / 2, bottom = PILL_Y + PILL_HIGH / 2, right = pageWide - 58, round = PILL_HIGH / 2;
        fill(0x20FFFFFF);
        canvas.drawRoundRect(PILL_X, top, right, bottom, round, round, paint);
        fill(fade(Color.BLACK, chosen));
        paint.setShader(pillLight);
        canvas.drawRoundRect(PILL_X, top, right, bottom, round, round, paint);
        paint.setShader(null);
        stroke(0x70201408, 3);
        canvas.drawRoundRect(PILL_X, top, right, bottom, round, round, paint);
        stroke(0x30FFFFFF, 2);
        canvas.drawRoundRect(PILL_X + 3, top + 3, right - 3, bottom - 3, round - 3, round - 3, paint);
        fill(0x20302010);
        canvas.drawCircle(KNOB_X, PILL_Y, KNOB, paint);
        stroke(0x80201408, 4);
        canvas.drawCircle(KNOB_X, PILL_Y, KNOB, paint);
        stroke(0x30FFFFFF, 2);
        canvas.drawCircle(KNOB_X, PILL_Y, KNOB - 4, paint);
        drawSmall(canvas, item, KNOB_X, PILL_Y);
        text.setTextSize(NAME_SIZE);
        text.setColor(LETTERS);
        canvas.drawText(shorten(item.name, right - PILL_NAME_X - 40), PILL_NAME_X, PILL_Y + 14, text);
    }

    /** Beside the rows after the chosen one, or before it when down is -1. */
    private void drawSide(Canvas canvas, float right, float y, float high, int down) {
        if (high < 48) return;
        canvas.save();
        canvas.translate(right, y);
        canvas.scale(1, down);
        fill(Color.WHITE);
        drawInto(canvas, corner, 0, -1, 32, 23);
        drawInto(canvas, side, 0, 23, 32, high);
        canvas.restore();
    }

    private void drawLine(Canvas canvas, float right, float y) {
        fill(0x78000000);
        canvas.drawRect(ROW_X, y - 1.5f, right, y + 1, paint);
        fill(0x30FFFFFF);
        canvas.drawRect(ROW_X, y + 1, right, y + 2.5f, paint);
    }

    private void drawRow(Canvas canvas, Apps.Item item, float y, float right) {
        float middle = y + ROW / 2;
        drawSmall(canvas, item, (ROW_X + NAME_X) / 2 - 4, middle);
        text.setTextSize(NAME_SIZE);
        text.setColor(LETTERS);
        canvas.drawText(shorten(item.name, right - NAME_X - 12), NAME_X, middle + 14, text);
    }

    /** The flat icon of a settings page, the store and the achievements, or null for apps, which have a picture. */
    private Integer iconOf(Apps.Item item) {
        return item == card ? Integer.valueOf(R.drawable.line_trophy) : pageIcons.get(item.id);
    }

    /** The small picture before a name. x and y are its middle. */
    private void drawSmall(Canvas canvas, Apps.Item item, float x, float y) {
        Integer icon = iconOf(item);
        if (icon != null) {
            drawIcon(canvas, icon, x + 1.5f, y + 2.5f, 52, 0x90000000);
            drawIcon(canvas, icon, x, y, 52, 0xF0F6F2EE);
            return;
        }
        Bitmap picture = item.picture.bitmap;
        float high = isBanner(picture) ? 40 : 56, wide = high * picture.getWidth() / picture.getHeight();
        fill(Color.WHITE);
        drawInto(canvas, picture, x - wide / 2, y - high / 2, x + wide / 2, y + high / 2);
    }

    /** Prepares the words for what is chosen now. */
    private void describe(Page page, int chosen, float wide) {
        // Only when something else is chosen the picture comes softly
        if (page.shown != null) page.seen = 0;
        page.shown = page.items.get(chosen);
        page.place = getContext().getString(R.string.place_of, chosen + 1, page.rows);
        text.setTextSize(NAME_SIZE);
        page.name = wrap(page.shown.name, wide, 3);
        text.setTextSize(ABOUT_SIZE);
        page.about.clear();
        page.bar = -1;
        if (page.shown.about == null) {
            if (chosen == page.newsPlace) page.about.add(newsLines.get(spot));
            describeApp(page.about, page.shown);
        } else {
            describePage(page, wide);
        }
        page.about.replaceAll(words -> shorten(words, wide));
    }

    /** Only what is known about it. */
    private void describeApp(List<String> about, Apps.Item item) {
        Facts.App app = facts.app(item.id);
        about.add(kindOf(columns, item));
        about.add(factOf(item));
        if (app.opened > 0) about.add(say(R.string.times_opened, String.valueOf(app.opened)));
        if (!app.version.isEmpty()) about.add(say(R.string.version, app.version));
        if (app.size > 0) about.add(say(R.string.size, Facts.size(app.size)));
    }

    /** What it is for, and below that how it is now. */
    private void describePage(Page page, float wide) {
        Apps.Item item = page.shown;
        if (item == card) {
            page.bar = toNextLevel;
            Collections.addAll(page.about, earned, getContext().getString(R.string.points, Integer.parseInt(score)), level);
            return;
        }
        Collections.addAll(page.about, wrap(item.about, wide, 5));
        String fact = factOf(item);
        if (!fact.equals(item.about)) page.about.add(fact);
        if (item.id.equals(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) && facts.space > 0) page.bar = 1 - facts.free / (float) facts.space;
    }

    /** The right side: the picture of what is chosen, its name, and a sentence about it. */
    private void drawAbout(Canvas canvas, Page page, float left, float right) {
        Apps.Item item = page.shown;
        float middle = (left + right) / 2, down = PICTURE_Y + PICTURE_HIGH / 2;
        Integer icon = iconOf(item);
        if (icon != null) {
            drawIcon(canvas, icon, middle + 3, down + 5, 190, fade(Color.BLACK, 0.4f * page.seen));
            drawIcon(canvas, icon, middle, down, 190, fade(0xFFF6F3F0, page.seen));
        } else {
            Bitmap picture = item.picture.bitmap;
            float high = PICTURE_HIGH / 2, wide = high * picture.getWidth() / picture.getHeight();
            fill(fade(Color.WHITE, page.seen));
            drawInto(canvas, picture, middle - wide, down - high, middle + wide, down + high);
            // An icon often has round corners, a frame would not fit them
            if (isBanner(picture)) {
                stroke(fade(Color.WHITE, 0.75f * page.seen), 3);
                canvas.drawRect(middle - wide, down - high, middle + wide, down + high, paint);
                stroke(fade(Color.BLACK, 0.35f * page.seen), 2);
                canvas.drawRect(middle - wide - 2.5f, down - high - 2.5f, middle + wide + 2.5f, down + high + 2.5f, paint);
            }
        }
        fill(0x70000000);
        canvas.drawRect(left, 350, right, 352, paint);

        float y = 408;
        text.setTextSize(NAME_SIZE);
        text.setColor(LETTERS);
        for (String line : page.name) {
            canvas.drawText(line, left, y, text);
            y += ABOUT_LINE;
        }
        text.setTextSize(ABOUT_SIZE);
        y += 8;
        // On the first page the long button is below
        float end = page.kind == Apps.HOME ? 780 : 900;
        for (int i = 0; i < page.about.size() && y < end; i++, y += ABOUT_LINE) canvas.drawText(page.about.get(i), left + 2, y, text);
        if (page.bar >= 0 && y < end) drawBar(canvas, left, y - 20, right, page.bar);
        if (item.about != null || y > end + 12) return;
        List<Facts.Trophy> trophies = facts.app(item.id).trophies;
        for (int i = 0; i < trophies.size(); i++) {
            drawIcon(canvas, R.drawable.line_trophy, left + 24 + i * 58, y - 14, 44, trophies.get(i).earned > 0 ? 0xF0F6F2EE : 0x40201408);
        }
    }

    // ---- Coming and going ----

    @Override
    float startTime() {
        return 1.3f;
    }

    /** Only a bright light, which goes out while the blades come in. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        fill(fade(0xFFFFFCF4, ease(left * 1.8f - 0.8f)));
        canvas.drawRect(0, 0, width, 1080, paint);
        float size = ease(left * 1.2f);
        drawLight(canvas, width / 2, 540, width * 1.8f * size, 1900 * size, fade(0xFFFFFCF4, size));
    }

    /** The blades close in the middle like two doors, and it gets dark behind them. */
    @Override
    void drawGone(Canvas canvas, float width, float gone) {
        float way = ease(gone * 1.25f), left = way * (width / 2 + CURVE), right = width - left;
        if (gone < 1) {
            fill(Color.WHITE);
            canvas.save();
            canvas.clipRect(0, 0, left - 2 * STEP, 1080);
            drawInto(canvas, metal, 0, 0, width, 1080);
            canvas.restore();
            canvas.save();
            canvas.clipRect(right + 2 * STEP, 0, width, 1080);
            drawInto(canvas, metal, 0, 0, width, 1080);
            canvas.restore();
            for (int i = 2; i >= 0; i--) {
                canvas.drawBitmap(blade, left - WIDE - (2 - i) * STEP - ART_X, -ART_Y, paint);
                canvas.drawBitmap(rightBlade, right + i * STEP - RIGHT_ART_X, -ART_Y, paint);
            }
        }
        fill(fade(Color.BLACK, ease(gone * 2.5f - 1.5f)));
        canvas.drawRect(0, 0, width, 1080, paint);
    }

    // ---- Pictures, made once because they are the same in every frame ----

    /** How far the curve moves a line of a drawing, which is highest in its middle. */
    private static float bow(float artY) {
        float away = (artY - ART_Y - CURVE_Y) / CURVE_Y;
        return -CURVE * away * away;
    }

    /** Draws a picture of a blade with another curve, in short strips that lean. */
    private void drawBent(Canvas canvas, Bitmap picture, float amount, float left) {
        paint.setAntiAlias(false); // soft edges would leave lines between the strips
        for (int y = 0; y < ART_HIGH; y += STRIP) {
            float here = amount * bow(y), next = amount * bow(y + STRIP);
            strip.set(0, y, picture.getWidth(), y + STRIP);
            box.set(-left, 0, picture.getWidth() - left, STRIP);
            canvas.save();
            canvas.translate(here, y - ART_Y);
            canvas.skew((next - here) / STRIP, 0);
            canvas.drawBitmap(picture, strip, box, paint);
            canvas.restore();
        }
        paint.setAntiAlias(true);
    }

    /** Metal is a bit darker above the middle of its lower half, and gets a warm light at the bottom. */
    private static LinearGradient metalLight(int colour) {
        return new LinearGradient(0, ART_Y, 0, ART_Y + 1080, new int[]{blend(colour, Color.WHITE, 0.04f), colour,
                blend(colour, 0xFF70706C, 0.12f), blend(colour, 0xFFC9AFAB, 0.26f), blend(colour, 0xFFE6DAD8, 0.34f)},
                new float[]{0, 0.4f, 0.67f, 0.84f, 1}, Shader.TileMode.CLAMP);
    }

    private static Bitmap drawMetal() {
        Bitmap bitmap = Bitmap.createBitmap(240, 270, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        for (int i = 0; i < 2; i++) {
            Bitmap side = Bitmap.createBitmap(240, 270, Bitmap.Config.ARGB_8888);
            Canvas on = new Canvas(side);
            on.scale(1, 0.25f);
            on.translate(0, -ART_Y);
            cover(on, 240, ART_HIGH, metalLight(i == 0 ? METAL_LEFT : METAL_RIGHT), null);
            // The right half lies over the left one and starts softly
            if (i == 1) cover(new Canvas(side), 240, 270, new LinearGradient(72, 0, 144, 0, 0, Color.BLACK, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN);
            canvas.drawBitmap(side, 0, 0, null);
        }
        return bitmap;
    }

    private static LinearGradient sideways(float from, float to, int[] colours, float... places) {
        return new LinearGradient(from, 0, to, 0, colours, places.length == 0 ? null : places, Shader.TileMode.CLAMP);
    }

    private static void band(Canvas canvas, Paint brush, float left, float right, Shader colours) {
        brush.setColor(Color.BLACK);
        brush.setShader(colours);
        canvas.drawRect(left, 0, right, ART_HIGH, brush);
        brush.setShader(null);
    }

    /**
     * One blade as it stands at the left. Its edge is at 0, the next one starts at STEP.
     *
     * @param colours the ones of its page when that is open, or null
     */
    private Bitmap drawBlade(int[] colours) {
        boolean own = colours != null;
        Bitmap flat = Bitmap.createBitmap(ART_WIDE, ART_HIGH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(flat);
        Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        canvas.translate(ART_X, 0);
        int dark = own ? blend(colours[1], Color.BLACK, 0.78f) : DARK;

        // The shadow on what is behind it
        band(canvas, brush, -42, 0, sideways(-42, 0, new int[]{0, fade(DARK, 0.07f), fade(DARK, 0.24f), fade(DARK, 0.5f), fade(DARK, 0.85f)},
                0, 0.35f, 0.65f, 0.86f, 1));
        band(canvas, brush, 0, WIDE, metalLight(own ? OWN_BLADE : BLADE));

        // The tab lies in the blade: thin at the top and at the bottom, wide between them
        Path tab = new Path();
        float top = ART_Y + 147, thin = 65, lip = 8;
        tab.moveTo(thin - 2, 0);
        tab.lineTo(thin, top - 14);
        tab.quadTo(thin, top, thin - 14, top);
        tab.lineTo(lip + 14, top);
        tab.quadTo(lip, top, lip, top + 15);
        tab.lineTo(lip, top + 520);
        tab.cubicTo(lip, top + 590, thin, top + 625, thin, top + 730);
        tab.lineTo(thin, ART_HIGH);
        tab.lineTo(WIDE, ART_HIGH);
        tab.lineTo(WIDE, 0);
        tab.close();
        int[] tabColours = own
                ? new int[]{blend(colours[1], colours[4], 0.5f), blend(colours[1], colours[0], 0.2f), blend(colours[1], colours[4], 0.15f),
                        blend(colours[1], colours[3], 0.2f), blend(colours[1], colours[3], 0.4f), blend(colours[1], colours[5], 0.6f)}
                : new int[]{blend(TAB, Color.BLACK, 0.14f), blend(TAB, Color.BLACK, 0.12f), TAB, blend(TAB, Color.WHITE, 0.25f), TAB,
                        blend(TAB, 0xFF9A8A7A, 0.35f)};
        brush.setShader(new LinearGradient(0, ART_Y, 0, ART_Y + 1080, tabColours, new float[]{0, 0.14f, 0.24f, 0.42f, 0.66f, 1}, Shader.TileMode.CLAMP));
        canvas.drawPath(tab, brush);
        brush.setShader(null);

        canvas.save();
        canvas.clipPath(tab);
        // Light on the upper end of the tab, and where it gets thin again
        brush.setShader(new LinearGradient(lip, top, lip + 20, top + 95, new int[]{fade(Color.WHITE, own ? 0.42f : 0.1f),
                fade(Color.WHITE, own ? 0.2f : 0.03f), 0}, new float[]{0, 0.8f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, top, WIDE, top + 130, brush);
        if (own) {
            brush.setShader(new LinearGradient(0, top + 480, 0, top + 740, new int[]{fade(Color.WHITE, 0.3f), fade(Color.WHITE, 0.22f), 0},
                    null, Shader.TileMode.CLAMP));
            canvas.save();
            canvas.rotate(-12, lip, top + 480);
            canvas.drawOval(lip - 42, top + 486, lip + 34, top + 780, brush);
            canvas.restore();
        }
        brush.setShader(null);
        canvas.restore();

        brush.setStyle(Paint.Style.STROKE);
        brush.setStrokeWidth(3);
        brush.setColor(fade(Color.WHITE, 0.25f));
        canvas.translate(-2, -2);
        canvas.drawPath(tab, brush);
        canvas.translate(2, 2);
        brush.setStrokeWidth(2.2f);
        brush.setColor(fade(own ? dark : DARK, 0.66f));
        canvas.drawPath(tab, brush);
        brush.setStyle(Paint.Style.FILL);

        // Round along its width: dark at the edge, then a thin light, and dark again where the page begins
        band(canvas, brush, 0, 14, sideways(0, 14, new int[]{fade(DARK, 0.5f), fade(DARK, 0.2f), 0}, 0, 0.3f, 1));
        band(canvas, brush, 5, 13, sideways(5, 13, new int[]{0, fade(Color.WHITE, 0.3f), 0}));
        brush.setColor(fade(DARK, 0.9f));
        canvas.drawRect(-2.5f, 0, 0.8f, ART_HIGH, brush);
        if (own) band(canvas, brush, 34, WIDE, sideways(34, WIDE, new int[]{0, fade(dark, 0.2f), fade(dark, 0.56f)}, 0, 0.6f, 1));
        else band(canvas, brush, WIDE - 6, WIDE, sideways(WIDE - 6, WIDE, new int[]{0, fade(DARK, 0.32f)}));
        brush.setColor(fade(dark, own ? 0.95f : 0.6f));
        canvas.drawRect(WIDE - 1, 0, WIDE + (own ? 2.5f : 1.5f), ART_HIGH, brush);
        float soft = own ? 36 : 26;
        band(canvas, brush, WIDE, WIDE + soft, sideways(WIDE, WIDE + soft, new int[]{fade(dark, own ? 0.59f : 0.42f), fade(dark, 0.15f), 0}));
        return bent(flat);
    }

    /** The end of the last page at the right: a thin bright edge, and behind it only metal. */
    private Bitmap drawWall() {
        Bitmap flat = Bitmap.createBitmap(ART_WIDE, ART_HIGH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(flat);
        Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        canvas.translate(ART_X, 0);
        band(canvas, brush, -30, 0, sideways(-30, 0, new int[]{0, fade(DARK, 0.2f), fade(DARK, 0.6f)}));
        band(canvas, brush, 0, 110, metalLight(METAL_RIGHT));
        band(canvas, brush, 0, 12, sideways(0, 12, new int[]{fade(DARK, 0.85f), fade(Color.WHITE, 0.6f), fade(Color.WHITE, 0.4f), fade(DARK, 0.7f)},
                0, 0.3f, 0.7f, 1));
        band(canvas, brush, 12, 60, sideways(12, 60, new int[]{fade(DARK, 0.7f), fade(DARK, 0.3f), fade(DARK, 0.1f), 0}, 0, 0.2f, 0.55f, 1));
        // It ends softly in the metal behind it
        cover(new Canvas(flat), ART_WIDE, ART_HIGH, sideways(ART_X + 60, ART_X + 110, new int[]{Color.BLACK, 0}), PorterDuff.Mode.DST_IN);
        // Curved the other way, like the blades beside it
        Bitmap bitmap = Bitmap.createBitmap(ART_WIDE, ART_HIGH, Bitmap.Config.ARGB_8888);
        Canvas on = new Canvas(bitmap);
        on.translate(ART_X, ART_Y);
        fill(Color.WHITE);
        drawBent(on, flat, -1, ART_X);
        return bitmap;
    }

    private Bitmap bent(Bitmap flat) {
        Bitmap bitmap = Bitmap.createBitmap(ART_WIDE, ART_HIGH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.translate(ART_X, ART_Y);
        fill(Color.WHITE);
        drawBent(canvas, flat, 1, ART_X);
        return bitmap;
    }

    /** The soft light of a page. Small, because nothing in it is sharp. */
    private static Bitmap drawClouds(int[] colours) {
        int wide = 320, high = 270;
        Bitmap bitmap = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        cover(canvas, wide, high, new LinearGradient(0, 0, 0, high, new int[]{colours[0], colours[0], colours[1], colours[1], colours[3], colours[3]},
                new float[]{0, 0.1f, 0.32f, 0.6f, 0.83f, 1}, Shader.TileMode.CLAMP), null);
        // Left, down, how wide, how strong
        float[][] lights = {{0.12f, 0.5f, 0.3f, 0.75f}, {0.75f, 0.55f, 0.42f, 0.8f}, {0.45f, 0.72f, 0.3f, 0.55f}, {0.9f, 0.3f, 0.2f, 0.3f}};
        Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (float[] light : lights) {
            canvas.save();
            canvas.translate(light[0] * wide, light[1] * high);
            canvas.scale(1, 0.6f);
            brush.setShader(new RadialGradient(0, 0, light[2] * wide, fade(colours[2], light[3]), 0, Shader.TileMode.CLAMP));
            canvas.drawCircle(0, 0, light[2] * wide, brush);
            canvas.restore();
        }
        brush.setShader(null);
        // Wide rings, hardly seen
        brush.setStyle(Paint.Style.STROKE);
        brush.setMaskFilter(new BlurMaskFilter(13, BlurMaskFilter.Blur.NORMAL));
        for (int i = 0; i < 4; i++) {
            brush.setStrokeWidth(10 + 5 * i);
            brush.setColor(i % 2 == 0 ? fade(blend(colours[1], Color.BLACK, 0.4f), 0.13f) : fade(colours[2], 0.2f));
            float size = 50 + 42 * i;
            canvas.drawOval(wide * 0.6f - size * 1.3f, high * 0.5f - size, wide * 0.6f + size * 1.3f, high * 0.5f + size, brush);
        }
        return bitmap;
    }

    private static LinearGradient barLight(float from, float to) {
        int[] light = new int[BAR_LIGHT.length];
        for (int i = 0; i < light.length; i++) light[i] = fade(Color.WHITE, BAR_LIGHT[i]);
        return sideways(from, to, light);
    }

    /** The light bar behind the chosen row: strong in its middle, gone at both ends, with a shadow below it. */
    private static Bitmap drawBar() {
        int wide = 256, high = 88;
        Bitmap bitmap = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint brush = new Paint();
        brush.setShader(new LinearGradient(0, ROW, 0, high, 0x9A000000, 0, Shader.TileMode.CLAMP));
        canvas.drawRect(0, ROW, wide, high, brush);
        cover(canvas, wide, high, sideways(0, wide, new int[]{0x10000000, 0x70000000, Color.BLACK, Color.BLACK, 0x50000000},
                0, 0.2f, 0.45f, 0.65f, 1), PorterDuff.Mode.DST_IN);
        brush.setShader(barLight(0, wide));
        canvas.drawRect(0, 0, wide, ROW, brush);
        canvas.drawRect(0, 1, wide, 4, brush); // its upper edge shines
        return bitmap;
    }

    private static Bitmap mirrored(Bitmap picture) {
        Bitmap bitmap = Bitmap.createBitmap(ART_WIDE, ART_HIGH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.scale(-1, 1);
        canvas.drawBitmap(picture, -ART_WIDE, 0, null);
        return bitmap;
    }

    /** The line under the chosen row turns down at its end. */
    private static Bitmap drawCorner() {
        Bitmap bitmap = Bitmap.createBitmap(32, 24, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Path path = new Path();
        path.moveTo(0, 1.5f);
        path.lineTo(12, 1.5f);
        path.quadTo(26, 1.5f, 26, 16);
        path.lineTo(26, 30);
        Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        brush.setStyle(Paint.Style.STROKE);
        brush.setStrokeWidth(3);
        brush.setColor(0xA0000000);
        canvas.drawPath(path, brush);
        brush.setStrokeWidth(1.5f);
        brush.setColor(0x38FFFFFF);
        canvas.translate(2.25f, -2.25f);
        canvas.drawPath(path, brush);
        canvas.translate(-2.25f, 2.25f);
        // The shade beside the line, inside its curve
        brush.setColor(Color.BLACK);
        path.lineTo(0, 30);
        path.close();
        brush.setStyle(Paint.Style.FILL);
        brush.setShader(new LinearGradient(8, 0, 26, 0, 0, 0x38000000, Shader.TileMode.CLAMP));
        canvas.drawPath(path, brush);
        return bitmap;
    }

    /** Below that it fades away. The rows are a bit darker beside it. */
    private static Bitmap drawSide() {
        Bitmap bitmap = Bitmap.createBitmap(32, 64, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint brush = new Paint();
        brush.setShader(new LinearGradient(8, 0, 26, 0, 0, 0x38000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, 26, 64, brush);
        brush.setShader(null);
        brush.setColor(0xA0000000);
        canvas.drawRect(24.5f, 0, 27.5f, 64, brush);
        brush.setColor(0x38FFFFFF);
        canvas.drawRect(27.5f, 0, 29, 64, brush);
        cover(canvas, 32, 64, new LinearGradient(0, 0, 0, 64, Color.BLACK, 0, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN);
        return bitmap;
    }

    /** A glass ball for the button. */
    private static Bitmap drawBall(int colour) {
        Bitmap bitmap = Bitmap.createBitmap(76, 76, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        brush.setShader(new RadialGradient(39, 40, 36, new int[]{0x90000000, 0x90000000, 0}, new float[]{0, 0.8f, 1}, Shader.TileMode.CLAMP));
        canvas.drawCircle(39, 40, 36, brush);
        brush.setShader(new RadialGradient(38, 48, 36, new int[]{colour, blend(colour, Color.BLACK, 0.12f), blend(colour, Color.BLACK, 0.5f)},
                new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
        canvas.drawCircle(38, 38, 30, brush);
        // Only a narrow light at the upper edge, so the letters are easy to read
        brush.setShader(new LinearGradient(0, 10, 0, 24, 0xA0FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawOval(20, 10, 56, 26, brush);
        return bitmap;
    }
}
