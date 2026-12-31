package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.provider.Settings;
import android.text.format.DateFormat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A cube of dark glass in a black room, with a word at each of its four sides. An arrow turns the cube to that side:
 * the apps that were opened last, a calendar, all apps as small tiles of blue glass, and the settings.
 */
final class GlassMenu extends Menu {

    // Looks: change these freely. The lines of the room, frames, and the light behind OK and Back
    private static final int LINES = 0xFF2A2A2A, FRAME = 0xFFBBBBBB, OK = 0xFF18A878, BACK = 0xFFC02848, QUIET = 0xFFB4B8C8;
    /** The plate at the bottom, from above to below. */
    private static final int PLATE_TOP = 0xFF02008C, PLATE_BOTTOM = 0xFF38005C;
    /** The inside of the cube, three colours beside each other and three rows. */
    private static final int[] INSIDE = {0xFF485C50, 0xFF5C7969, 0xFF66847A, 0xFF2B2233, 0xFF434A48, 0xFF33435C, 0xFF181F45, 0xFF353C5E, 0xFF1C3548};
    /** The lines along the edges of the glass, from the outside to the inside, and how far inside they are. */
    private static final int[] EDGES = {0xFF5468D8, 0xFF2E7A56, 0xFF8C7CA8, 0xFF283C9C};
    private static final float[] EDGES_IN = {0, 0.045f, 0.085f, 0.14f};
    /** Half of how big the cube is, how far away the eye is (compared to that), and how much its corners are cut. */
    private static final float CUBE = 300, EYE = 5.7f, CUT = 0.07f;
    private static final float WORD = 64, WORD_AWAY = 266;
    /** How long the cube turns, in seconds. */
    private static final float TURN = 0.6f;
    // The tiles: how big, how far from one to the next, where the first row is, and how much bigger the chosen one is
    private static final float TILE_WIDE = 164, TILE_HIGH = 106, GAP_X = 190, GAP_Y = 134, FIRST_Y = 262, GROW = 0.36f;
    private static final int ROWS = 4;
    private static final float RECENT_Y = 384, TITLE_Y = 142,PLATE_Y = 772, PLATE_HIGH = 172, HINT_Y = 1010;
    /** The names of the days in the calendar, and how far they are from each other. */
    private static final float DAY_X = 104, DAY_Y = 78;

    /** The lists. Two of them are beside each other on one page. */
    private static final int START = 0, CALENDAR = 1, APPS = 2, GAMES = 3, OPTIONS = 4;
    /** The words at the sides of the cube: above, right, below, left. And the list behind each. */
    private static final int[] WORDS = {R.string.start, R.string.calendar, R.string.library, R.string.options};
    private static final int[] BEHIND = {START, CALENDAR, APPS, OPTIONS};

    private final Map<Apps.Item, Bitmap> colours = new HashMap<>();
    private final Map<String, Integer> pages = loadPageIcons();
    private final Bitmap glow = ScoreMenu.drawGlow(), inside = drawInside(), tile = drawTile(false), bright = drawTile(true);
    private final PorterDuffXfermode light = new PorterDuffXfermode(PorterDuff.Mode.ADD);
    private final LinearGradient[] shine = new LinearGradient[EDGES.length], bands = new LinearGradient[EDGES.length / 2];
    private final LinearGradient plate =new LinearGradient(0, PLATE_Y, 0, PLATE_Y + PLATE_HIGH, PLATE_TOP, PLATE_BOTTOM, Shader.TileMode.CLAMP);

    /** The side where the cube has turned to, or -1 while all four words are seen. The last one stays known on the way back. */
    private int side = -1, turned = 0;
    /** From 0 at the four words to 1 on a page. */
    private float way;
    /** Where the light is among the tiles, counted in tiles, and the first row of every list. */
    private float lightX, lightY;
    private final int[] firstRow = new int[5];
    private final float[] scroll = new float[5];

    private final Path path = new Path();
    /** The turned cube: where a step to the right, down and to the front goes. */
    private final float[] turn = new float[9];
    private final float[] point = new float[2];
    private final Matrix matrix = new Matrix();
    private final float[] matrixValues = {0, 0, 0, 0, 0, 0, 0, 0, 1};

    /** What is written about the chosen one, made again when something else is chosen. */
    private Apps.Item written;
    private String name = "", fact = "", many = "";
    /** The calendar, made again every minute. */
    private String calendarFrom, month = "", day = "", latest = "";
    private int today, days, firstDay;
    private final String[] dayNames = new String[7];
    private final boolean[] busy = new boolean[32];

    GlassMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        for (int i = 0; i < EDGES.length; i++) {
            shine[i] = shineOf(EDGES[i]);
            if (i % 2 > 0) bands[i / 2] = shineOf(blend(EDGES[i - 1], EDGES[i], 0.5f));
        }
        text.setStrokeJoin(Paint.Join.ROUND);
    }

    // ---- What is where ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        written = null;
        calendarFrom = null;
        List<List<Apps.Item>> loaded = new ArrayList<>();
        for (int i = 0; i < 5; i++) loaded.add(new ArrayList<>());
        loaded.get(START).addAll(ScoreMenu.recent(columns, facts));
        colours.clear();
        for (Apps.Column column : columns) {
            for (Apps.Item item : column.items) {
                if (item.about != null) loaded.get(item.id.equals(Settings.ACTION_DATE_SETTINGS) ? CALENDAR : OPTIONS).add(item);
                else loaded.get(column.kind == Apps.GAMES ? GAMES : APPS).add(item);
                if (item.about == null) colours.put(item, softColours(item.picture.bitmap, TILE_WIDE / TILE_HIGH));
            }
        }
        // Without games the other apps get both halves
        int before = line;
        if (columns.isEmpty()) {
            lines = new ArrayList<>();
            return;
        }
        int start = START;
        while (loaded.get(start).isEmpty()) start++;
        setLines(loaded, start, stayOn);
        // The page is still the same, also when its app is gone
        if (side >= 0 && !isBehind(side, line)) {
            line = loaded.get(before).isEmpty() ? line : before;
            linePosition = line;
        }
        if (side >= 0 && !isBehind(side, line)) side = -1;
        stopMoving();
    }

    private static boolean isBehind(int side, int list) {
        return BEHIND[side] == list || side == 2 && list == GAMES;
    }

    /** The list on a side of the cube, or -1 when nothing is there. */
    private int listOf(int side) {
        if (lines.isEmpty()) return -1;
        if (!lines.get(BEHIND[side]).isEmpty()) return BEHIND[side];
        return side == 2 && !lines.get(GAMES).isEmpty() ? GAMES : -1;
    }

    private void stopMoving() {
        if (lines.isEmpty()) return;
        aim();
        lightX = column(line, place[line]);
        lightY = place[line] / inRow(line);
        System.arraycopy(new float[]{firstRow[0], firstRow[1], firstRow[2], firstRow[3], firstRow[4]}, 0, scroll, 0, 5);
    }

    private void aim() {
        for (int i = APPS; i <= OPTIONS; i++) {
            int rows = (lines.get(i).size() + inRow(i) - 1) / inRow(i);
            firstRow[i] = Math.min(Math.max(0, rows - ROWS), Motion.firstSeen(firstRow[i], place[i] / inRow(i), ROWS));
        }
    }

    /** How many tiles are beside each other. The settings have the whole width. */
    private int inRow(int list) {
        return Math.max(2, (int) ((list == OPTIONS ? width() - 160 : width() / 2 - 90) / GAP_X));
    }

    /** Where a tile is, counted in tiles from the left. There is some room between the two lists. */
    private float column(int list, int index) {
        return index % inRow(list) + (list == GAMES ? inRow(APPS) + 0.4f : 0);
    }

    /** The middle of the first tile. */
    private float firstX(int list) {
        float all = list == OPTIONS ? inRow(list) : 2 * inRow(list) + 0.4f;
        return width() / 2 - (all - 1) * GAP_X / 2;
    }

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        if (side < 0) {
            enter(y < 0 ? 0 : x > 0 ? 1 : y > 0 ? 2 : 3);
            return;
        }
        if (line == CALENDAR) return;
        if (line == START) {
            move(0, x);
            return;
        }
        int inRow = inRow(line), here = place[line], last = lines.get(line).size() - 1, row = here / inRow;
        if (y != 0) {
            if (row + y >= 0 && row + y <= last / inRow) move(0, y * inRow);
        } else if (x > 0 && (here % inRow == inRow - 1 || here == last)) {
            if (line == APPS) cross(GAMES, row - firstRow[APPS], 0);
        } else if (x < 0 && here % inRow == 0) {
            if (line == GAMES) cross(APPS, row - firstRow[GAMES], inRow - 1);
        } else {
            move(0, x);
        }
    }

    /** Goes to the other list, in the row that is beside this one on the screen. */
    private void cross(int list, int row, int column) {
        if (lines.get(list).isEmpty()) return;
        // Keys can be faster than the pictures, then the rows of this list are not where they will be
        place[list] = Math.min(lines.get(list).size() - 1, (firstRow[list] + Math.max(0, row)) * inRow(list) + column);
        line = list;
        changed();
    }

    private void enter(int to) {
        int list = listOf(to);
        if (list < 0) return;
        side = turned = to;
        line = list;
        if (list == START) place[START] = 0;
        stopMoving();
        changed();
    }

    @Override
    void press() {
        if (lines.isEmpty()) return;
        if (side >= 0) super.press();
        else enter(listOf(0) < 0 ? 3 : 0);
    }

    @Override
    boolean back() {
        if (side < 0) return false;
        side = -1;
        changed();
        return true;
    }

    @Override
    String spoken() {
        return side < 0 ? getContext().getString(R.string.menu) : super.spoken();
    }

    @Override
    String lineName() {
        return getContext().getString(line == GAMES ? R.string.column_games : line == APPS ? R.string.column_apps : WORDS[Math.max(0, side)]);
    }

    @Override
    boolean animate(float seconds) {
        float goal = side < 0 ? 0 : 1;
        way = side < 0 ? Math.max(0, way - seconds / TURN) : Math.min(1, way + seconds / TURN);
        boolean moving = super.animate(seconds) | way != goal;
        if (lines.isEmpty()) return moving;
        aim();
        float x = column(line, place[line]), y = place[line] / inRow(line);
        lightX = Motion.approach(lightX, x, seconds);
        lightY = Motion.approach(lightY, y, seconds);
        moving |= lightX != x || lightY != y;
        for (int i = APPS; i <= OPTIONS; i++) {
            scroll[i] = Motion.approach(scroll[i], firstRow[i], seconds);
            moving |= scroll[i] != firstRow[i];
        }
        return moving;
    }

    /** Only the cube sways, and it is not seen behind the calendar, the library and the options. */
    @Override
    long rest(long now) {
        return way == 1 && turned != 0 ? STILL : super.rest(now);
    }

    // ---- Drawing ----

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        fill(Color.BLACK);
        canvas.drawRect(0, 0, width, 1080, paint);
        // After this time all three ways to sway are at their beginning, or it would jump
        float seconds = now % 41888 / 1000f;
        if (way < 0.6f || turned == 0) drawCube(canvas, width, seconds);
        if (way > 0.5f && !lines.isEmpty()) drawPage(canvas, width);
        // The cube goes into the dark while it turns, and the page comes out of it
        float dark = turned == 0 ? 0 : way < 0.55f ? ScoreMenu.ease((way - 0.25f) / 0.3f) : 1 - (way - 0.55f) / 0.45f;
        if (dark > 0) {
            fill(fade(Color.BLACK, dark));
            canvas.drawRect(0, 0, width, 1080, paint);
        }
    }

    private void drawCube(Canvas canvas, float width, float seconds) {
        float turning = ScoreMenu.ease(way) * (float) Math.PI / 2;
        // It never stands quite still
        float swayX = 0.05f * (float) Math.sin(seconds * 0.9), swayY = 0.07f * (float) Math.sin(seconds * 0.6);
        float tilt = -0.075f + 0.045f * (float) Math.sin(seconds * 0.45);
        float up = turned == 0 ? 1 : turned == 2 ? -1 : 0, right = turned == 1 ? -1 : turned == 3 ? 1 : 0;
        // On its first page it stays behind the apps, a bit smaller
        float size = CUBE * (turned == 0 ? 1 - 0.09f * way : 1 + 0.12f * way);
        canvas.save();
        canvas.translate(width / 2, turned == 0 ? mix(500, RECENT_Y, way) : 500);
        drawGlass(canvas, size, swayX - up * turning, swayY + right * turning, tilt);
        canvas.rotate((float) Math.toDegrees(tilt));
        float seen = 1 - Math.min(1, way * 3);
        if (seen > 0) {
            for (int i = 0; i < 4; i++) drawWord(canvas, i, seen);
        }
        canvas.restore();
        if (seen > 0) drawArrowHint(canvas, width / 2, seen);
    }

    private void drawWord(Canvas canvas, int i, float seen) {
        canvas.save();
        canvas.translate(i == 1 ? WORD_AWAY : i == 3 ? -WORD_AWAY : 0, i == 0 ? -WORD_AWAY : i == 2 ? WORD_AWAY : 0);
        if (i % 2 == 1) canvas.rotate(i == 1 ? 90 : -90);
        // Nothing is behind a dark one
        write(canvas, getContext().getString(WORDS[i]), 0, WORD * 0.36f, WORD, fade(Color.WHITE, (listOf(i) < 0 ? 0.3f : 0.96f) * seen), Paint.Align.CENTER, true);
        canvas.restore();
    }

    /** Four small arrows in a circle: any of them turns the cube. */
    private void drawArrowHint(Canvas canvas, float x, float seen) {
        float y = HINT_Y - 34;
        String words = "… " + getContext().getString(R.string.select);
        text.setTextSize(44);
        float left = x - (text.measureText(words) + 90) / 2 + 32;
        stroke(fade(0xFF9098A0, seen), 3);
        canvas.drawCircle(left, y, 34, paint);
        fill(fade(Color.WHITE, seen));
        for (int i = 0; i < 4; i++) {
            canvas.save();
            canvas.rotate(90 * i, left, y);
            drawTriangle(canvas, left, y - 17, 9, true);
            canvas.restore();
        }
        write(canvas, words, left + 54, y + 16, 44, fade(Color.WHITE, seen), Paint.Align.LEFT, false);
    }

    /** x and y are the middle. */
    private void drawTriangle(Canvas canvas, float x, float y, float half, boolean up) {
        float tip = up ? -half * 0.8f : half * 0.8f;
        path.reset();
        path.moveTo(x, y + tip);
        path.lineTo(x + half, y - tip);
        path.lineTo(x - half, y - tip);
        path.close();
        canvas.drawPath(path, paint);
    }

    /**
     * All six sides, those at the back first. Everything only adds light, as in glass.
     *
     * @param up    how far it is turned up,
     * @param right to the right, and
     * @param tilt  like the hand of a clock, all in radians
     */
    private void drawGlass(Canvas canvas, float size, float up, float right, float tilt) {
        float cx = (float) Math.cos(up), sx = (float) Math.sin(up), cy = (float) Math.cos(right), sy = (float) Math.sin(right);
        float cz = (float) Math.cos(tilt), sz = (float) Math.sin(tilt);
        for (int i = 0; i < 3; i++) {
            float x = i == 0 ? cy : i == 2 ? sy : 0, z = i == 0 ? -sy : i == 2 ? cy : 0, y = i == 1 ? 1 : 0;
            float down = y * cx - z * sx, front = y * sx + z * cx;
            turn[i * 3] = x * cz - down * sz;
            turn[i * 3 + 1] = x * sz + down * cz;
            turn[i * 3 + 2] = front;
        }
        paint.setXfermode(light);
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 6; i++) {
                int axis = i / 2, sign = i % 2 == 0 ? 1 : -1;
                float outX = turn[axis * 3] * sign, outY = turn[axis * 3 + 1] * sign, front = turn[axis * 3 + 2] * sign;
                boolean near = front * EYE > 1;
                if (near != (pass == 1)) continue;
                drawSide(canvas, size, axis, sign, outX, outY, front, near);
            }
        }
        paint.setXfermode(null);
    }

    private void drawSide(Canvas canvas, float size, int axis, int sign, float outX, float outY, float front, boolean near) {
        // The side that is furthest away has the colours of the inside
        float far = Math.max(0, -front);
        if (far > 0.1f) {
            pullTo(canvas, size, axis, sign);
            fill(fade(Color.WHITE, far * far));
            drawInto(canvas, inside, -1, -1, 1, 1);
            canvas.restore();
        }
        // Light falls in from the top right
        float lit = Math.max(0, outX * 0.75f - outY * 0.45f);
        outline(size, axis, sign, 0);
        fill(near ? fade(0xFF8FA6B8, 0.05f + 0.10f * lit) : blend(0xFF070D22, 0xFF46525C, lit * (1 - far)));
        if (far < 0.9f) canvas.drawPath(path, paint);
        // Thick glass is wide and soft at its edges, with thin lines of colour in it
        for (int i = 0; i < EDGES.length; i++) {
            if (i % 2 == 0) {
                // One wide band for two lines. From 20 real points on, Android draws such a band without the graphics chip,
                // and that is what made this menu slow
                paint.setShader(bands[i / 2]);
                outline(size, axis, sign, EDGES_IN[i] + 0.04f);
                stroke(fade(Color.WHITE, near ? 0.4f : 0.22f), Math.min(size * 0.075f, 19 * 1080f / getHeight()));
                canvas.drawPath(path, paint);
            }
            paint.setShader(shine[i]);
            outline(size, axis, sign, EDGES_IN[i]);
            stroke(fade(Color.WHITE, near ? 0.55f : 0.28f), size * 0.014f);
            canvas.drawPath(path, paint);
        }
        paint.setShader(null);
    }

    /** One colour of the edges: dark at the bottom left, and nearly white where the light falls in at the top right. */
    private static LinearGradient shineOf(int colour) {
        float far = CUBE * 1.2f;
        return new LinearGradient(-far, far, far, -far, new int[]{blend(Color.BLACK, colour, 0.75f), blend(Color.BLACK, colour, 0.6f), colour, blend(colour, Color.WHITE, 0.75f)},
                new float[]{0, 0.4f, 0.75f, 1}, Shader.TileMode.CLAMP);
    }

    /** A square with cut corners on one side of the cube. @param in how much smaller than the side it is */
    private void outline(float size, int axis, int sign, float in) {
        path.reset();
        float edge = 1 - in, cut = edge - CUT;
        for (int i = 0; i < 8; i++) {
            // The two points of every corner, one after the other around the side
            int corner = i / 2;
            float a = corner == 0 || corner == 3 ? 1 : -1, b = corner < 2 ? 1 : -1;
            boolean first = i % 2 == 0 == (corner % 2 == 0);
            put(size, axis, sign, a * (first ? edge : cut), b * (first ? cut : edge));
            if (i == 0) path.moveTo(point[0], point[1]);
            else path.lineTo(point[0], point[1]);
        }
        path.close();
    }

    /** Where a point of a side is on the screen, with a and b from -1 to 1. */
    private void put(float size, int axis, int sign, float a, float b) {
        int right = (axis + 1) % 3 * 3, down = (axis + 2) % 3 * 3, out = axis * 3;
        float x = turn[out] * sign + turn[right] * a + turn[down] * b;
        float y = turn[out + 1] * sign + turn[right + 1] * a + turn[down + 1] * b;
        float z = turn[out + 2] * sign + turn[right + 2] * a + turn[down + 2] * b;
        float near = size * EYE / (EYE - z);
        point[0] = x * near;
        point[1] = y * near;
    }

    /** Until restore, a square from -1 to 1 lies on this side. The picture always stands upright. */
    private void pullTo(Canvas canvas, float size, int axis, int sign) {
        put(size, axis, sign, 0, 0);
        float x = point[0], y = point[1];
        put(size, axis, sign, 1, 0);
        float ax = point[0] - x, ay = point[1] - y;
        put(size, axis, sign, 0, 1);
        float bx = point[0] - x, by = point[1] - y;
        boolean aRight = Math.abs(ax) > Math.abs(bx);
        float rightX = aRight ? ax : bx, rightY = aRight ? ay : by, downX = aRight ? bx : ax, downY = aRight ? by : ay;
        float flipRight = rightX < 0 ? -1 : 1, flipDown = downY < 0 ? -1 : 1;
        matrixValues[0] = rightX * flipRight;
        matrixValues[1] = downX * flipDown;
        matrixValues[2] = x;
        matrixValues[3] = rightY * flipRight;
        matrixValues[4] = downY * flipDown;
        matrixValues[5] = y;
        matrix.setValues(matrixValues);
        canvas.save();
        canvas.concat(matrix);
    }

    // ---- The pages ----

    private void drawPage(Canvas canvas, float width) {
        if (chosen() != written) write();
        if (turned == 0) {
            float seen = Math.min(1, way * 2 - 1);
            int layer = seen < 1 ? canvas.saveLayerAlpha(0, 0, width, 1080, (int) (255 * seen)) : canvas.save();
            drawRecent(canvas, width);
            drawPlate(canvas, width);
            canvas.restoreToCount(layer);
            return;
        }
        drawRoom(canvas, width);
        if (turned == 1) drawCalendar(canvas, width);
        else if (turned == 3) {
            drawTitle(canvas, OPTIONS, getContext().getString(R.string.options));
            drawTiles(canvas, OPTIONS);
        } else {
            drawTitle(canvas, APPS, getContext().getString(R.string.column_apps));
            drawTitle(canvas, GAMES, getContext().getString(R.string.column_games));
            // The list with the light lies over the other one
            drawTiles(canvas, line == APPS ? GAMES : APPS);
            drawTiles(canvas, line == APPS ? APPS : GAMES);
        }
        drawPlate(canvas, width);
    }

    /** Thin lines that get lost at the sides. */
    private void drawRoom(Canvas canvas, float width) {
        float step = 38.6f;
        for (float away = step / 2; away < width / 2; away += step) {
            stroke(fade(LINES, 1 - 0.95f * away * 2 / width), 3);
            canvas.drawLine(width / 2 - away, 0, width / 2 - away, 1080, paint);
            canvas.drawLine(width / 2 + away, 0, width / 2 + away, 1080, paint);
        }
        for (float away = step / 2; away < 540; away += step) {
            stroke(fade(LINES, 1 - 0.8f * away / 540), 3);
            canvas.drawLine(0, 540 - away, width, 540 - away, paint);
            canvas.drawLine(0, 540 + away, width, 540 + away, paint);
        }
    }

    /** The name of a list, and how many are in it. */
    private void drawTitle(Canvas canvas, int list, String title) {
        float x = firstX(list) + column(list, 0) * GAP_X - TILE_WIDE / 2;
        x += write(canvas, title, x, TITLE_Y, 70, Color.WHITE, Paint.Align.LEFT, true) + 44;
        drawCount(canvas, String.valueOf(lines.get(list).size()), x, TITLE_Y - 25);
        if (!lines.get(list).isEmpty()) return;
        float middle = firstX(list) + (column(list, 0) + (inRow(list) - 1) / 2f) * GAP_X;
        write(canvas, getContext().getString(list == GAMES ? R.string.no_games : R.string.library_none), middle, FIRST_Y + 1.5f * GAP_Y + 16, 44,
                Color.WHITE, Paint.Align.CENTER, false);
    }

    /** A number in a frame. y is the middle. @return how wide the frame is */
    private float drawCount(Canvas canvas, String number, float x, float y) {
        text.setTextSize(42);
        float wide = Math.max(96, text.measureText(number) + 44);
        fill(Color.BLACK);
        canvas.drawRect(x, y - 28, x + wide, y + 28, paint);
        stroke(FRAME, 4.5f);
        canvas.drawRect(x, y - 28, x + wide, y + 28, paint);
        write(canvas, number, x + wide / 2, y + 15, 42, Color.WHITE, Paint.Align.CENTER, false);
        return wide;
    }

    private void drawTiles(Canvas canvas, int list) {
        List<Apps.Item> items = lines.get(list);
        int inRow = inRow(list), rows = (items.size() + inRow - 1) / inRow;
        float left = firstX(list);
        // The one with the light is drawn last, because it lies over its neighbours
        for (int pass = 0; pass < 2; pass++) {
            for (int i = Math.max(0, ((int) scroll[list]) * inRow); i < items.size() && i / inRow < scroll[list] + ROWS; i++) {
                float row = i / inRow - scroll[list], column = column(list, i);
                float away = Math.max(Math.abs(column - lightX), Math.abs(i / inRow - lightY));
                float grown = list == line ? Math.max(0, 1 - away) : 0;
                if (grown > 0 != (pass == 1)) continue;
                float seen = Math.min(1, Math.min(row + 1, ROWS - row));
                drawTile(canvas, items.get(i), left + column * GAP_X, FIRST_Y + row * GAP_Y, 1 + GROW * grown, grown, seen);
            }
        }
        fill(Color.WHITE);
        float middle = left + (column(list, 0) + (inRow - 1) / 2f) * GAP_X;
        if (firstRow[list] > 0) drawMore(canvas, middle, FIRST_Y - TILE_HIGH / 2 - 14, true);
        if (firstRow[list] + ROWS < rows) drawMore(canvas, middle, FIRST_Y + (ROWS - 1) * GAP_Y + TILE_HIGH / 2 + 14, false);
    }

    /** An empty arrow: there are more rows. */
    private void drawMore(Canvas canvas, float x, float y, boolean up) {
        fill(Color.BLACK);
        drawTriangle(canvas, x, y, 26, up);
        stroke(Color.WHITE, 5);
        drawTriangle(canvas, x, y, 26, up);
    }

    /** x and y are the middle. @param chosen from 0 to 1 */
    private void drawTile(Canvas canvas, Apps.Item item, float x, float y, float scale, float chosen, float seen) {
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(scale, scale);
        // The chosen one leans a bit, as if somebody holds it
        canvas.rotate(-3 * chosen);
        float right = TILE_WIDE / 2, bottom = TILE_HIGH / 2;
        fill(fade(Color.WHITE, seen));
        drawInto(canvas, tile, -right, -bottom, right, bottom);
        if (chosen > 0) {
            fill(fade(Color.WHITE, chosen));
            drawInto(canvas, bright, -right, -bottom, right, bottom);
        }
        if (seen > 0.5f) {
            if (item.about != null) drawIcon(canvas, pages.get(item.id), 0, 0, 66, blend(0xFFE4ECFF, 0xFF06206C, chosen));
            else drawPicture(canvas, item.picture.bitmap, colours.get(item), -right + 12, -bottom + 10, right - 12, bottom - 10, 0.92f, 0.5f);
            // Glass lies over the picture
            fill(fade(0xFF0818A0, 0.14f * (1 - chosen)));
            if (item.about == null) canvas.drawRect(-right + 12, -bottom + 10, right - 12, bottom - 10, paint);
        }
        canvas.restore();
    }

    /** The apps that were opened last float in the cube, one after the other. */
    private void drawRecent(Canvas canvas, float width) {
        List<Apps.Item> items = lines.get(START);
        float position = placePosition[START];
        for (int i = Math.max(0, (int) position - 1); i < Math.min(items.size(), position + 3); i++) {
            float away = i - position, near = Math.max(0, 1 - Math.abs(away)), seen = 1 - Math.abs(away) * 0.6f;
            if (seen <= 0) continue;
            float x = width / 2 + away * 480;
            int layer = seen < 1 ? canvas.saveLayerAlpha(x - 220, 200, x + 220, 580, (int) (255 * seen)) : canvas.save();
            drawTile(canvas, items.get(i), x, RECENT_Y, 1.1f + 1.05f * near, near, 1);
            canvas.restoreToCount(layer);
        }
        fill(Color.WHITE);
        for (int step = -1; step <= 1; step += 2) {
            if (place[START] + step < 0 || place[START] + step >= items.size()) continue;
            canvas.save();
            canvas.translate(width / 2 + step * 640, RECENT_Y);
            canvas.rotate(90 * step);
            drawTriangle(canvas, 0, 0, 24, true);
            canvas.restore();
        }
    }

    // ---- The calendar ----

    private void drawCalendar(Canvas canvas, float width) {
        if (!clock().equals(calendarFrom)) tellCalendar();
        float left = width / 2 - 6.9f * DAY_X, right = width / 2 + 0.6f * DAY_X;
        // Smaller on a narrow screen, it is 14 days wide
        float fit = Math.min(1, (width - 140) / (14 * DAY_X));
        canvas.save();
        canvas.scale(fit, fit, width / 2, TITLE_Y);
        write(canvas, getContext().getString(R.string.calendar), left, TITLE_Y, 70, Color.WHITE, Paint.Align.LEFT, true);
        write(canvas, clock(), left, 400, 150, Color.WHITE, Paint.Align.LEFT, false);
        write(canvas, day, left, 480, 46, Color.WHITE, Paint.Align.LEFT, false);
        text.setTextSize(34);
        write(canvas, shorten(latest, right - left - 40), left, 600, 34, QUIET, Paint.Align.LEFT, false);

        write(canvas, month, right + 3 * DAY_X, TITLE_Y, 48, Color.WHITE, Paint.Align.CENTER, false);
        for (int i = 0; i < 7; i++) write(canvas, dayNames[i], right + i * DAY_X, 212, 30, QUIET, Paint.Align.CENTER, false);
        for (int i = 1; i <= days; i++) {
            int cell = firstDay + i - 1;
            float x = right + cell % 7 * DAY_X, y = 270 + cell / 7 * DAY_Y;
            boolean now = i == today;
            if (now || busy[i]) {
                fill(Color.WHITE);
                drawInto(canvas, now ? bright : tile, x - 46, y - 35, x + 46, y + 35);
            }
            write(canvas, String.valueOf(i), x, y + 14, 40, now ? Color.BLACK : Color.WHITE, Paint.Align.CENTER, now);
        }
        canvas.restore();
    }

    /** Blue days are the ones when an app was installed or updated. */
    private void tellCalendar() {
        calendarFrom = clock();
        Calendar time = Calendar.getInstance();
        Date now = time.getTime();
        month = words("yMMMM", now);
        day = words("EEEEdMMMM", now);
        today = time.get(Calendar.DAY_OF_MONTH);
        days = time.getActualMaximum(Calendar.DAY_OF_MONTH);
        int thisMonth = time.get(Calendar.MONTH), thisYear = time.get(Calendar.YEAR);
        time.set(Calendar.DAY_OF_MONTH, 1);
        firstDay = (time.get(Calendar.DAY_OF_WEEK) - time.getFirstDayOfWeek() + 7) % 7;
        for (int i = 0; i < 7; i++) {
            time.set(Calendar.DAY_OF_WEEK, (time.getFirstDayOfWeek() - 1 + i) % 7 + 1);
            dayNames[i] = words("EEE", time.getTime());
        }
        Arrays.fill(busy, false);
        for (Facts.News news : facts.news) {
            time.setTimeInMillis(news.when);
            if (time.get(Calendar.MONTH) == thisMonth && time.get(Calendar.YEAR) == thisYear) busy[time.get(Calendar.DAY_OF_MONTH)] = true;
        }
        latest = "";
        if (facts.news.isEmpty()) return;
        Facts.News news = facts.news.get(0);
        for (List<Apps.Item> list : lines) {
            for (Apps.Item item : list) {
                if (item.id.equals(news.id)) latest = getContext().getString(news.added ? R.string.installed : R.string.updated) + " " + ago(news.when) + ": " + item.name;
            }
        }
    }

    private static String words(String what, Date when) {
        return DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), what), when).toString();
    }

    // ---- The plate at the bottom ----

    /** What is chosen, and what the buttons do. */
    private void drawPlate(Canvas canvas, float width) {
        float left = Math.max(70, width / 2 - 780), right = width - left, middle = PLATE_Y + PLATE_HIGH / 2;
        paint.setShader(plate);
        fill(Color.WHITE);
        canvas.drawRect(left, PLATE_Y, right, PLATE_Y + PLATE_HIGH, paint);
        paint.setShader(null);
        stroke(FRAME, 5);
        canvas.drawRect(left, PLATE_Y, right, PLATE_Y + PLATE_HIGH, paint);
        float high = 126, wide = high * 16 / 9, x = left + 26;
        if (written.about == null) {
            drawPicture(canvas, written.picture.bitmap, colours.get(written), x, middle - high / 2, x + wide, middle + high / 2, 0.92f, 0.5f);
        } else {
            fill(Color.WHITE);
            drawInto(canvas, tile, x, middle - high / 2, x + wide, middle + high / 2);
            drawIcon(canvas, pages.get(written.id), x + wide / 2, middle, 84, Color.WHITE);
        }
        x += wide + 36;
        text.setTextSize(50);
        write(canvas, shorten(name, right - x - 30), x, middle - 14, 50, Color.WHITE, Paint.Align.LEFT, false);
        float line = x;
        if (!many.isEmpty()) line += drawCount(canvas, many, x, middle + 44) + 30;
        text.setTextSize(40);
        write(canvas, shorten(fact, right - line - 30), line, middle + 58, 40, Color.WHITE, Paint.Align.LEFT, false);

        float end = drawHint(canvas, false, width / 2 - 330, written.about == null ? R.string.start : R.string.select);
        drawHint(canvas, true, Math.max(end + 90, width / 2 + 90), R.string.back);
    }

    /** A button in its own light, some dots, and what it does. @return where it ends */
    private float drawHint(Canvas canvas, boolean back, float x, int what) {
        float y = HINT_Y - 16;
        fill(back ? BACK : OK);
        drawInto(canvas, glow, x - 62, y - 62, x + 62, y + 62);
        drawKey(canvas, back, x, y, 40, Color.WHITE);
        return x + 62 + write(canvas, "… " + getContext().getString(what), x + 62, HINT_Y, 44, Color.WHITE, Paint.Align.LEFT, false);
    }

    private void write() {
        written = chosen();
        name = written.name;
        Facts.App app = facts.app(written.id);
        boolean page = written.about != null;
        many = page || app.size == 0 ? "" : Facts.size(app.size);
        fact = page ? written.about : getContext().getString(R.string.fact, getContext().getString(R.string.last_opened), ago(app.last));
    }

    /** @return how wide it is */
    private float write(Canvas canvas, String words, float x, float y, float size, int colour, Paint.Align align, boolean bold) {
        text.setTextAlign(align);
        text.setTextSize(size);
        text.setColor(colour);
        if (bold) {
            text.setStyle(Paint.Style.FILL_AND_STROKE);
            text.setStrokeWidth(size * 0.04f);
        }
        canvas.drawText(words, x, y, text);
        text.setStyle(Paint.Style.FILL);
        return text.measureText(words);
    }

    // ---- Coming, going and telling ----

    @Override
    float startTime() {
        return 1.4f;
    }

    /** The cube rolls in from far away. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        if (side >= 0) return;
        fill(Color.BLACK);
        canvas.drawRect(0, 0, width, 1080, paint);
        float far = left * left;
        canvas.save();
        canvas.translate(width / 2 - 420 * far, 500 - 260 * far * (1 - far));
        drawGlass(canvas, CUBE * (1 - 0.8f * far), 5.2f * far, -6.4f * far, -0.075f - 1.5f * far);
        canvas.restore();
        fill(fade(Color.BLACK, Math.max(0, left * 5 - 4)));
        canvas.drawRect(0, 0, width, 1080, paint);
    }

    /** A plate like the one at the bottom, it comes from above. */
    @Override
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        float left = width / 2 - 400, right = width / 2 + 400, top = -150 + 190 * seen;
        canvas.save();
        canvas.translate(0, top - PLATE_Y);
        paint.setShader(plate);
        fill(Color.WHITE);
        canvas.drawRect(left, PLATE_Y, right, PLATE_Y + 136, paint);
        paint.setShader(null);
        stroke(FRAME, 5);
        canvas.drawRect(left, PLATE_Y, right, PLATE_Y + 136, paint);
        fill(Color.WHITE);
        drawInto(canvas, bright, left + 26, PLATE_Y + 22, left + 118, PLATE_Y + 114);
        drawIcon(canvas, note.icon, left + 72, PLATE_Y + 68, 56, 0xFF06206C);
        drawNoteText(canvas, note, left + 150, PLATE_Y + 58, 600, 40, Color.WHITE, 0xFFD8DCF4);
        canvas.restore();
    }

    // ---- Soft pictures, made once because they are the same in every frame ----

    private static Bitmap drawInside() {
        Bitmap small = Bitmap.createBitmap(3, 3, Bitmap.Config.ARGB_8888);
        small.setPixels(INSIDE, 0, 3, 0, 0, 3, 3);
        return Bitmap.createScaledBitmap(small, 48, 48, true);
    }

    /** A tile of blue glass with light in its edges. @param chosen the light one */
    private static Bitmap drawTile(boolean chosen) {
        int wide = 256, high = 166;
        Bitmap bitmap = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        cover(canvas, wide, high, new LinearGradient(0, 0, 60, high, chosen ? new int[]{0xFFE4FAFF, 0xFF6EC4E8, 0xFF9CE4FA}
                : new int[]{0xFF2C50E8, 0xFF0A1C9C, 0xFF040A58}, null, Shader.TileMode.CLAMP), null);
        Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(4);
        edge.setColor(chosen ? 0xFFF4FFFF : 0xFF3C64FF);
        canvas.drawRect(2, 2, wide - 2, high - 2, edge);
        edge.setStrokeWidth(3);
        edge.setColor(chosen ? 0x802C88B8 : 0xA0081060);
        canvas.drawRect(9, 9, wide - 9, high - 9, edge);
        // Light in two corners
        edge.setColor(chosen ? 0xFFFFFFFF : 0xFF88A8FF);
        canvas.drawLine(4, 5, 70, 5, edge);
        canvas.drawLine(5, 4, 5, 46, edge);
        canvas.drawLine(wide - 5, high - 60, wide - 5, high - 5, edge);
        return bitmap;
    }
}
