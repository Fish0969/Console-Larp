package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A glass ball in a green cave, with a sign of metal in it. Small balls hang around it on cables, one for every kind of
 * apps. Behind them is a machine with the list of the apps, a small screen for the picture of the chosen one, and a plate
 * that tells about it. The glass and the metal are a body in space, see Orb and Wave. Here is everything that is written.
 */
final class OrbMenu extends Menu {

    // Looks: change these freely
    private static final int WORD = 0xFF9CCB4C, DARK_WORD = 0xFF182A00, LINE = 0xFF79B834, BRIGHT = 0xFFD2F37C, HOLE = 0xF0010A00, GLOW = 0xFFE4F26A;
    private static final int[] BAR = {0xD0031000, 0xB0103406, 0x90205A0C}, CHOSEN_BAR = {0xFFD9E43A, 0xFFA9BC12, 0xFF8BA30E, 0xFFB7C822};
    // Everything is measured from the middle of the screen, the ball and the machine are in Orb
    private static final float BAR_X = 84, BAR_WIDE = 540, BAR_TEXT = 53, TILT = -1.2f;
    private static final float SIGN = 236;
    private static final float LIST_X = -170, LIST_WIDE = 594, LIST_Y = 214, ROW = 71, ROW_TEXT = 45, TITLE_Y = 166, TITLE_SIZE = 62;
    private static final int ROWS = 8;
    private static final float ABOUT_X = -664, ABOUT_Y = 572, ABOUT_WIDE = 452, ABOUT_TEXT = 29;
    private static final float HINT_X = 330, HINT_Y = 926, HINT_TEXT = 42;

    /** The order of the lists, by the numbers in Apps, and the sign in the ball for each of them. */
    private static final int[][] ORDER = {{Apps.HOME, R.drawable.icon_home}, {Apps.VIDEO, R.drawable.icon_video},
            {Apps.GAMES, R.drawable.icon_games}, {Apps.MUSIC, R.drawable.icon_music}, {Apps.PHOTOS, R.drawable.icon_photos},
            {Apps.APPS, R.drawable.icon_apps}, {Apps.SETTINGS, R.drawable.icon_settings}};

    private final Typeface square, plain;
    private final List<String> titles = new ArrayList<>();
    private final List<Integer> signs = new ArrayList<>();
    /** The signs of metal, made when they are seen for the first time. */
    private final Map<Integer, Bitmap> metal = new HashMap<>();
    /** The names as they are written, made when they are seen for the first time. */
    private final Map<Apps.Item, String> names = new HashMap<>();
    private final Map<Apps.Item, Bitmap> colours = new HashMap<>();
    private final Map<String, Integer> pages = loadPageIcons();

    private boolean inside;
    /** From 0 on the first page to 1 beside the list. */
    private float depth;
    private int firstRow;
    private float scroll;

    /** What is written on the plate, made again when something else is chosen: the names at the left, values at the right. */
    private Apps.Item written;
    private String[] about = {}, values = {};

    private final Bitmap ball = drawRound(200, new int[]{0x90061C00, 0xA00E3006, 0xC0286A10, 0xE66FB82C, 0xFFC4EA66, 0xFFD6F07E, 0x00B0E050},
            new float[]{0, 0.45f, 0.72f, 0.87f, 0.95f, 0.975f, 1});
    private final Bitmap light = drawRound(128, new int[]{Color.WHITE, 0x90FFFFFF, 0x28FFFFFF, 0x00FFFFFF}, null);
    private final Shader bar = new LinearGradient(0, 0, BAR_WIDE, 0, BAR, null, Shader.TileMode.CLAMP);
    private final Shader chosenBar = new LinearGradient(0, 0, BAR_WIDE, 0, CHOSEN_BAR, null, Shader.TileMode.CLAMP);
    /** Bright at the upper and the lower edge, darker between them, like a tube. */
    private final Shader round = new LinearGradient(0, 2, 0, 58, new int[]{0x90FFFFD0, 0x20FFFFC0, 0x38102000, 0x00102000, 0x70FBFF9C},
            new float[]{0, 0.22f, 0.5f, 0.74f, 1}, Shader.TileMode.CLAMP);
    private final Shader mirror = new LinearGradient(-190, -130, 60, 120, new int[]{0x50E8FFC0, 0x18E8FFC0, 0x00E8FFC0}, new float[]{0, 0.45f, 0.46f}, Shader.TileMode.CLAMP);

    private final Path barShape = shape(0, 11, 9, 2, 96, 2, 105, -7, 150, -7, 159, 2, BAR_WIDE - 13, 2, BAR_WIDE, 15, BAR_WIDE, 50, 58, 50, 49, 60, 9, 60, 0, 51);
    private final Path rowShape = shape(0, 14, 14, 2, LIST_WIDE - 34, 2, LIST_WIDE - 22, 14, LIST_WIDE - 22, ROW - 14, LIST_WIDE - 34, ROW - 2, 14, ROW - 2, 0, ROW - 14);
    private final Path hintCable = new Path(), backCable = new Path();
    /** How much room there is around a bar in its picture, for the light and the cable. */
    private static final int AROUND = 64;
    private final Bitmap darkBar, lightBar, lightRow = drawBar(rowShape, null, true);
    /** How large the small balls are made, from the middle to the edge. */
    private static final float SMALL = 96;
    private final Bitmap darkBall = drawGlass(false), lightBall = drawGlass(true);

    OrbMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        square = Typeface.createFromAsset(context.getAssets(), "geo.ttf");
        plain = Typeface.createFromAsset(context.getAssets(), "selawik.ttf");
        text.setLetterSpacing(0.04f);
        for (int[] kind : ORDER) loadIcon(kind[1]);
        // From a small ball to its bar
        Path cable = new Path();
        cable.moveTo(-54, -4);
        cable.cubicTo(-58, -40, -40, -34, -38, -18);
        cable.cubicTo(-36, 2, -24, -22, -22, -4);
        cable.lineTo(-22, 26);
        cable.lineTo(-8, 42);
        cable.moveTo(-22, -4);
        cable.lineTo(-10, -13);
        cable.lineTo(90, -13);
        darkBar = drawBar(barShape, cable, false);
        lightBar = drawBar(barShape, cable, true);
        hintCable.moveTo(34, -14);
        hintCable.cubicTo(120, -72, 300, -30, 392, 200);
        backCable.moveTo(-34, -14);
        backCable.cubicTo(-120, -72, -270, -30, -350, 200);
    }

    // ---- What is where ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        if (columns.isEmpty()) return;
        List<List<Apps.Item>> kinds = Apps.byKind(columns), loaded = new ArrayList<>();
        titles.clear();
        signs.clear();
        names.clear();
        colours.clear();
        written = null; // the facts can be new
        for (int[] kind : ORDER) {
            if (kinds.get(kind[0]).isEmpty()) continue;
            loaded.add(kinds.get(kind[0]));
            titles.add(getContext().getString(Apps.NAMES[kind[0]]));
            signs.add(kind[1]);
        }
        setLines(loaded, 0, stayOn);
        // When the app is gone, this is another list than before
        if (!chosenId().equals(stayOn)) inside = false;
        showList();
    }

    /** A list that is opened starts where it belongs, without moving there. */
    private void showList() {
        firstRow = Motion.firstSeen(0, place[line], ROWS);
        scroll = firstRow;
    }

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        if (inside) {
            if (x < 0) enter(false);
            else move(0, y);
        } else if (x > 0) {
            enter(true);
        } else {
            move(y, 0);
        }
    }

    private void enter(boolean in) {
        inside = in;
        if (in) showList();
        changed();
    }

    @Override
    void press() {
        if (inside) super.press();
        else if (!lines.isEmpty()) enter(true);
    }

    @Override
    boolean back() {
        if (!inside) return false;
        enter(false);
        return true;
    }

    @Override
    String spoken() {
        return inside ? super.spoken() : titles.get(line);
    }

    @Override
    String lineName() {
        return titles.get(line);
    }

    /** What the plate tells about the chosen app or page. All of it is real. */
    private void write(Apps.Item item) {
        written = item;
        text.setTypeface(plain);
        text.setTextSize(ABOUT_TEXT);
        if (item.about == null) {
            Facts.App app = facts.app(item.id);
            about = new String[]{words(R.string.last_opened), words(R.string.times_opened), words(R.string.trophies),
                    words(R.string.size), words(R.string.version)};
            values = new String[]{ago(app.last), String.valueOf(app.opened),
                    getContext().getString(R.string.place_of, Facts.earned(app.trophies).size(), app.trophies.size()),
                    Facts.size(app.size), app.version};
            for (int i = 0; i < values.length; i++) {
                values[i] = shorten(values[i], ABOUT_WIDE - 76 - text.measureText(about[i])).toUpperCase(Locale.ROOT);
            }
        } else if (item.id.equals(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) && facts.space > 0) {
            about = new String[]{words(R.string.memory_total), words(R.string.memory_free)};
            values = new String[]{Facts.size(facts.space), Facts.size(facts.free)};
        } else {
            about = wrap(item.about, ABOUT_WIDE - 66, 5);
            values = new String[about.length];
        }
    }

    private String words(int name) {
        return getContext().getString(name).toUpperCase(Locale.ROOT);
    }

    // ---- Drawing ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        depth = Motion.approach(depth, inside ? 1 : 0, seconds * 0.4f);
        if (inside) firstRow = Motion.firstSeen(firstRow, place[line], ROWS);
        scroll = Motion.approach(scroll, firstRow, seconds);
        return moving || depth != (inside ? 1 : 0) || scroll != firstRow;
    }

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        // The glass behind this moves with it
        Orb.depth = depth;
        Orb.position = linePosition;
        Orb.count = Math.min(Orb.MOST_BALLS, lines.size());
        Orb.start = started;

        float fit = Orb.fit(width / 2);
        canvas.save();
        canvas.translate(width / 2, 540);
        canvas.scale(fit, fit);
        canvas.translate(0, -540);
        float lit = Math.min(1, Math.max(0, started * 3.4f - 2.1f));
        float before = Math.max(0, 1 - depth * 2.2f) * lit, after = Math.min(1, Math.max(0, depth * 5 - 3.5f));
        if (!lines.isEmpty()) {
            if (before > 0) {
                drawSign(canvas, before, now);
                drawKinds(canvas, before, now);
            }
            if (after > 0) drawMachine(canvas, after, now);
            drawHint(canvas, false, HINT_X, words(inside ? R.string.start : R.string.select), lit);
            if (after > 0) drawHint(canvas, true, -HINT_X, words(R.string.back), after);
        }
        tell(canvas, clock(), 868, 120, 46, WORD, Paint.Align.RIGHT);
        canvas.restore();
    }

    /** The sign of the chosen list hangs in the ball. It turns over to the next one. */
    private void drawSign(Canvas canvas, float seen, long now) {
        int index = Math.max(0, Math.min(signs.size() - 1, Math.round(linePosition)));
        int icon = signs.get(index);
        double turn = Math.PI * (linePosition - index) + 0.30 * Math.sin(now / 1900.0);
        float wide = Math.max(0.03f, (float) Math.cos(turn)), side = (float) Math.sin(turn);
        float[] at = Orb.ball(depth);
        canvas.save();
        canvas.translate(at[0], at[1]);
        canvas.scale(at[2] / Orb.BALL[2] * wide, at[2] / Orb.BALL[2]);
        // Its shadow, and then its side, which is seen when it turns
        drawIcon(canvas, icon, 6, 15, SIGN * 1.05f, part(0x48101800, seen));
        for (int i = 7; i > 0; i -= Math.abs(side) < 0.4f ? 3 : 1) drawIcon(canvas, icon, -i * 2.6f * side / wide, i * 0.8f, SIGN, part(i == 7 ? 0xFF85A82E : 0xFF2C4408, seen));
        fill(fade(Color.WHITE, seen));
        drawInto(canvas, metal.computeIfAbsent(icon, id -> drawMetal(BitmapFactory.decodeResource(getResources(), id))), -SIGN / 2, -SIGN / 2, SIGN / 2, SIGN / 2);
        canvas.restore();
    }

    /** The first page: a bar for every list, beside its small ball. */
    private void drawKinds(Canvas canvas, float seen, long now) {
        int count = lines.size();
        float[] at = Orb.ball(depth);
        for (int i = 0; i < count; i++) {
            float y = Orb.smallY(i, count), near = close(i, linePosition);
            // It grows at the same time as its cord in orb.vert
            float come = Math.max(0, Math.min(1, (started - 0.45f - 0.04f * i) / 0.27f));
            canvas.save();
            canvas.translate(at[0] + Orb.smallX(y), at[1] + y);
            float size = (43 + 5 * near) * come * come * (3 - 2 * come) / SMALL;
            canvas.scale(size, size);
            canvas.rotate(3 * (float) Math.sin(now / 2400.0 + 1.7f * i));
            drawSmall(canvas, darkBall, seen * (1 - near));
            drawSmall(canvas, lightBall, seen * near);
            canvas.restore();
            canvas.save();
            canvas.translate(Orb.BALL[0] + Orb.smallX(y) + BAR_X + 60 * (1 - seen) + 10 * near, Orb.BALL[1] + y - 26);
            canvas.rotate(TILT);
            drawOnce(canvas, darkBar, seen * (1 - near));
            drawOnce(canvas, lightBar, seen * near);
            write(canvas, squared(titles.get(i)), 24, 43, BAR_TEXT, BAR_WIDE - 60, part(near > 0.5f ? DARK_WORD : WORD, seen));
            canvas.restore();
        }
    }

    /**
     * A glass tube with a thin line of light around it. Drawn once: such shapes are the most expensive thing for the chip of a TV.
     *
     * @param line the cable that belongs to it, or null
     */
    private Bitmap drawBar(Path shape, Path line, boolean chosen) {
        Bitmap bitmap = Bitmap.createBitmap((int) LIST_WIDE + 2 * AROUND, 2 * AROUND + 72, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.translate(AROUND, AROUND);
        if (line != null) {
            stroke(chosen ? 0xE0C6E04C : 0xA06FB02E, 2.4f);
            canvas.drawPath(line, paint);
        }
        drawPlate(canvas, shape, chosen ? chosenBar : bar);
        if (chosen) {
            drawPlate(canvas, shape, round);
            // The light around it
            for (int i = 1; i < 4; i++) {
                stroke(fade(GLOW, 0.13f), 2 + i * 7);
                canvas.drawPath(shape, paint);
            }
        }
        stroke(chosen ? 0xFFF2FA9C : 0xB07CBC34, chosen ? 2.6f : 2);
        canvas.drawPath(shape, paint);
        return bitmap;
    }

    private void drawSmall(Canvas canvas, Bitmap ball, float seen) {
        if (seen <= 0) return;
        fill(fade(Color.WHITE, seen));
        float half = ball.getWidth() / 2f;
        drawInto(canvas, ball, -half, -half, half, half);
    }

    /**
     * A small glass ball in its clamp, with an eye inside. Made once and larger than it is seen, so it is sharp on every TV
     * and costs nothing. The background is too small for such small things.
     */
    private Bitmap drawGlass(boolean chosen) {
        int side = (int) (SMALL * 2.7f), rim = chosen ? 0xFFCFEB70 : 0xFF8FCB3C;
        float half = side / 2f;
        int[] pixels = new int[side * side];
        for (int i = 0; i < pixels.length; i++) {
            float x = (i % side + 0.5f - half) / SMALL, y = (i / side + 0.5f - half) / SMALL, far = (float) Math.sqrt(x * x + y * y);
            // One pixel at the edge is only partly there
            float there = Math.min(1, (1 - far) * SMALL + 0.5f);
            if (there <= 0) continue;
            float z = (float) Math.sqrt(Math.max(0, 1 - far * far));
            // Its front, and its back that is seen through it
            pixels[i] = glass(x, y, z, chosen, there);
        }
        Bitmap bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(pixels, 0, side, 0, 0, side, side);
        Canvas canvas = new Canvas(bitmap);
        canvas.translate(half, half);
        canvas.scale(SMALL, SMALL);
        for (float[] ring : new float[][]{{0.30f, 0.045f}, {0.55f, 0.034f}}) {
            stroke(fade(rim, 0.22f), 2 * ring[1]);
            canvas.drawCircle(-0.10f, 0.18f, ring[0], paint);
            stroke(fade(rim, 0.55f), 0.014f);
            canvas.drawCircle(-0.10f, 0.18f, ring[0] - ring[1], paint);
            canvas.drawCircle(-0.10f, 0.18f, ring[0] + ring[1], paint);
        }
        for (int i = 0; i < 3; i++) {
            float from = -143 + 120 * i, wide = i == 1 ? 57 : 36;
            Path clamp = new Path();
            clamp.arcTo(-1.26f, -1.26f, 1.26f, 1.26f, from, wide, true);
            clamp.arcTo(-1.05f, -1.05f, 1.05f, 1.05f, from + wide, -wide, false);
            clamp.close();
            fill(fade(rim, 0.30f));
            canvas.drawPath(clamp, paint);
            stroke(fade(rim, 0.75f), 0.022f);
            canvas.drawPath(clamp, paint);
        }
        bitmap.setHasMipMap(true);
        return bitmap;
    }

    /** The same glass as in orb.vert and orb.frag: bright where it is seen from the side, with a lamp above and a weak one below. */
    private static int glass(float x, float y, float z, boolean chosen, float there) {
        float edge = (1 - z) * (1 - z), cover = chosen ? 0.45f : 0.50f, all = 0;
        float[] face = chosen ? new float[]{0.130f, 0.170f, 0.035f} : new float[]{0.006f, 0.030f, 0},
                rim = chosen ? new float[]{0.62f, 0.74f, 0.26f} : new float[]{0.40f, 0.58f, 0.16f}, light = new float[3];
        for (int side = 1; side >= -1; side -= 2) {
            float lamp = eighth(-0.227f * x * side - 0.335f * y * side + 0.898f * z), floor = eighth(0.350f * x * side + 0.445f * y * side + 0.826f * z);
            lamp = lamp * lamp * lamp * lamp * lamp * lamp;
            for (int i = 0; i < 3; i++) {
                float shine = 0.66f * ((i == 0 ? 0.80f : i == 1 ? 0.92f : 0.62f) * lamp + (i == 0 ? 0.16f : i == 1 ? 0.30f : 0.05f) * floor);
                light[i] += (side > 0 ? 1 : 1 - cover) * (face[i] + rim[i] * edge + shine);
            }
            all += (1 - all) * cover;
        }
        // Android wants the colour without what it covers, and light alone covers nothing
        all = Math.min(1, Math.max(all, Math.max(light[0], Math.max(light[1], light[2]))));
        int colour = (int) (255 * all * there);
        for (float part : light) colour = colour << 8 | (int) (255 * Math.min(1, part / all));
        return colour;
    }

    /** Much quicker than Math.pow, and there are a hundred thousand of them. */
    private static float eighth(float number) {
        if (number <= 0) return 0;
        float four = number * number * number * number;
        return four * four;
    }

    private void drawOnce(Canvas canvas, Bitmap bar, float seen) {
        if (seen <= 0) return;
        fill(fade(Color.WHITE, seen));
        drawInto(canvas, bar, -AROUND, -AROUND, bar.getWidth() - AROUND, bar.getHeight() - AROUND);
    }

    private void drawMachine(Canvas canvas, float seen, long now) {
        write(canvas, squared(titles.get(line)), -84, TITLE_Y, TITLE_SIZE, 400, part(BRIGHT, seen));
        stroke(part(0xFF3C7A16, seen), 2);
        canvas.drawLine(-84, TITLE_Y + 22, 360, TITLE_Y + 22, paint);
        drawList(canvas, seen, now);

        Apps.Item item = chosen();
        if (item != written) write(item);
        drawScreen(canvas, item, seen);
        float y = ABOUT_Y + 72;
        for (int i = 0; i < about.length; i++) {
            tell(canvas, about[i], ABOUT_X + 34, y, ABOUT_TEXT, part(WORD, seen), Paint.Align.LEFT);
            if (values[i] != null) tell(canvas, values[i], ABOUT_X + ABOUT_WIDE - 28, y, ABOUT_TEXT, part(BRIGHT, seen), Paint.Align.RIGHT);
            y += 46;
        }
    }

    private void drawList(Canvas canvas, float seen, long now) {
        List<Apps.Item> items = lines.get(line);
        float right = LIST_X + LIST_WIDE, bottom = LIST_Y + ROWS * ROW;
        fill(part(HOLE, seen));
        canvas.drawRect(LIST_X, LIST_Y - 8, right, bottom + 8, paint);
        // A hole in the metal: dark at its upper edge, light at the lower one
        stroke(part(0xFF020A00, seen), 4);
        canvas.drawLine(LIST_X, LIST_Y - 10, right, LIST_Y - 10, paint);
        canvas.drawLine(LIST_X - 2, LIST_Y - 10, LIST_X - 2, bottom + 10, paint);
        stroke(part(0xFF4F8E22, seen), 3);
        canvas.drawLine(LIST_X, bottom + 10, right, bottom + 10, paint);
        canvas.drawLine(right + 1, LIST_Y - 10, right + 1, bottom + 10, paint);

        canvas.save();
        canvas.clipRect(LIST_X, LIST_Y - 8, right, bottom + 8);
        canvas.translate(LIST_X + 11, LIST_Y - scroll * ROW);
        // Also the empty rows are there
        for (int i = (int) scroll; i <= scroll + ROWS; i++) {
            float top = i * ROW;
            stroke(part(0x8046841C, seen), 2);
            canvas.drawLine(0, top + ROW - 14, 14, top + ROW - 1, paint);
            canvas.drawLine(14, top + ROW - 1, LIST_WIDE - 22, top + ROW - 1, paint);
        }
        canvas.save();
        canvas.translate(0, placePosition[line] * ROW);
        drawOnce(canvas, lightRow, seen * (0.92f + 0.08f * (float) Math.sin(now / 420.0)));
        canvas.restore();
        for (int i = (int) scroll; i <= scroll + ROWS && i < items.size(); i++) {
            boolean chosen = close(i, placePosition[line]) > 0.5f;
            String name = names.computeIfAbsent(items.get(i), item -> squared(item.name));
            write(canvas, name, 20, i * ROW + 51, ROW_TEXT, LIST_WIDE - 106, part(chosen ? DARK_WORD : WORD, seen));
        }
        canvas.restore();
        if (firstRow > 0) drawArrow(canvas, LIST_Y + 34, -1, place[line] == firstRow ? DARK_WORD : BRIGHT, seen);
        if (firstRow + ROWS < items.size()) {
            drawArrow(canvas, LIST_Y + ROWS * ROW - 36, 1, place[line] == firstRow + ROWS - 1 ? DARK_WORD : BRIGHT, seen);
        }
    }

    private void drawArrow(Canvas canvas, float y, int down, int colour, float seen) {
        float x = LIST_X + LIST_WIDE - 52;
        stroke(part(colour, seen), 7);
        canvas.drawLine(x - 11, y - 9 * down, x, y + 11 * down, paint);
        canvas.drawLine(x, y + 11 * down, x + 11, y - 9 * down, paint);
    }

    /** The picture of the chosen app on the small screen, which is turned like its glass frame. */
    private void drawScreen(Canvas canvas, Apps.Item item, float seen) {
        float x = Orb.SCREEN_WIDE, y = Orb.SCREEN_HIGH;
        float[] a = Orb.corner(-1, -1), b = Orb.corner(1, -1), c = Orb.corner(-1, 1), d = Orb.corner(1, 1);
        float wide = (b[0] + d[0] - a[0] - c[0]) / 4, up = (b[1] + d[1] - a[1] - c[1]) / 4, high = (c[1] + d[1] - a[1] - b[1]) / 4;
        canvas.save();
        canvas.translate((a[0] + b[0] + c[0] + d[0]) / 4, (a[1] + b[1] + c[1] + d[1]) / 4);
        canvas.skew(0, up / wide);
        canvas.scale(wide / x, high / y);
        fill(part(HOLE, seen));
        canvas.drawRoundRect(-x - 12, -y - 12, x + 12, y + 12, 20, 20, paint);
        if (item.about != null) {
            drawIcon(canvas, pages.getOrDefault(item.id, R.drawable.line_apps), 0, 0, 170, part(BRIGHT, seen));
        } else if (seen > 0.6f) {
            Bitmap back = colours.computeIfAbsent(item, app -> softColours(app.picture.bitmap, x / y));
            drawPicture(canvas, item.picture.bitmap, back, -x, -y, x, y, 0.78f, 0.5f);
        }
        // The window is mirrored in the glass
        fill(fade(Color.WHITE, seen));
        paint.setShader(mirror);
        canvas.drawRect(-x, -y, x, y, paint);
        paint.setShader(null);
        for (int i = 0; i < 3; i++) {
            stroke(part(i == 2 ? 0xFFB4E05A : fade(LINE, 0.25f), seen), i == 2 ? 3 : 16 - 7 * i);
            canvas.drawRoundRect(-x - 12, -y - 12, x + 12, y + 12, 20, 20, paint);
        }
        canvas.restore();
    }

    /** A button of the remote control on a cable. */
    private void drawHint(Canvas canvas, boolean back, float x, String name, float seen) {
        canvas.save();
        canvas.translate(x, HINT_Y);
        stroke(part(0xFF163C08, seen), 7);
        canvas.drawPath(back ? backCable : hintCable, paint);
        stroke(part(0xFF6CA82E, seen), 2);
        canvas.drawPath(back ? backCable : hintCable, paint);
        canvas.rotate(back ? -5 : 5);
        fill(part(0xFF0C3A06, seen));
        canvas.drawCircle(0, 0, 37, paint);
        fill(fade(Color.WHITE, seen));
        drawInto(canvas, ball, -41, -41, 41, 41);
        text.setTypeface(square);
        drawKey(canvas, back, 0, 0, back ? 30 : 40, part(0xFFDDF58C, seen));
        tell(canvas, name, back ? -60 : 60, 13, HINT_TEXT, part(WORD, seen), back ? Paint.Align.RIGHT : Paint.Align.LEFT);
        canvas.restore();
    }

    /** In thick square letters. They get narrower before anything has to be cut off. */
    private void write(Canvas canvas, String words, float x, float y, float size, float most, int colour) {
        text.setTypeface(square);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(size);
        text.setTextScaleX(1);
        text.setColor(colour);
        text.setStyle(Paint.Style.FILL_AND_STROKE);
        text.setStrokeWidth(size * 0.042f);
        float wide = Math.max(0.85f, Math.min(1.24f, most / text.measureText(words)));
        text.setTextScaleX(wide);
        canvas.drawText(wide > 0.85f ? words : shorten(words, most), x, y, text);
        text.setTextScaleX(1);
        text.setStyle(Paint.Style.FILL);
    }

    /** In small plain letters. */
    private void tell(Canvas canvas, String words, float x, float y, float size, int colour, Paint.Align align) {
        text.setTypeface(plain);
        text.setTextAlign(align);
        text.setTextSize(size);
        text.setColor(colour);
        canvas.drawText(words, x, y, text);
    }

    /** The number one of this font looks like a seven, but its letter I looks like a one. */
    private static String squared(String name) {
        return name.toUpperCase(Locale.ROOT).replace('1', 'I');
    }

    private void drawPlate(Canvas canvas, Path shape, Shader colours) {
        fill(Color.WHITE);
        paint.setShader(colours);
        canvas.drawPath(shape, paint);
        paint.setShader(null);
    }

    /** The ball starts to glow in the dark, and its glass comes from all sides. */
    @Override
    float startTime() {
        return 1.9f;
    }

    @Override
    void drawStart(Canvas canvas, float width, float left) {
        fill(fade(Color.BLACK, Math.min(1, Math.max(0, left * 5 - 4))));
        canvas.drawRect(0, 0, width, 1080, paint);
        // A flash when everything is in its place
        float flash = Math.max(0, 1 - Math.abs(left - 0.38f) * 5), size = 300 + 1500 * (1 - left), x = width / 2 + Orb.BALL[0] * Orb.fit(width / 2);
        fill(fade(0xFFDFF58A, 0.5f * flash));
        drawInto(canvas, light, x - size, Orb.BALL[1] - size, x + size, Orb.BALL[1] + size);
    }

    @Override
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        float left = width - 720 * seen, top = 60;
        fill(0xFF082E04);
        canvas.drawRoundRect(left, top, left + 660, top + 130, 12, 12, paint);
        stroke(LINE, 3);
        canvas.drawRoundRect(left, top, left + 660, top + 130, 12, 12, paint);
        drawIcon(canvas, note.icon, left + 70, top + 65, 64, BRIGHT);
        text.setTypeface(plain);
        drawNoteText(canvas, note, left + 130, top + 56, 500, 36, BRIGHT, WORD);
    }

    // ---- Made once ----

    /** The same colour, but only partly seen. */
    private static int part(int colour, float seen) {
        return colour & 0xFFFFFF | (int) ((colour >>> 24) * seen) << 24;
    }

    private static Path shape(float... corners) {
        Path path = new Path();
        path.moveTo(corners[0], corners[1]);
        for (int i = 2; i < corners.length; i += 2) path.lineTo(corners[i], corners[i + 1]);
        path.close();
        return path;
    }

    private static Bitmap drawRound(int size, int[] colours, float[] stops) {
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        float half = size / 2f;
        cover(new Canvas(bitmap), size, size, new RadialGradient(half, half, half, colours, stops, Shader.TileMode.CLAMP), null);
        bitmap.setHasMipMap(true);
        return bitmap;
    }

    /**
     * Makes shining metal out of a flat icon. Its edges are round like on a coin, and what is mirrored there depends on
     * where the surface looks: the light above, the dark line of the horizon, or the green floor.
     */
    private static Bitmap drawMetal(Bitmap icon) {
        int wide = icon.getWidth(), high = icon.getHeight();
        int[] pixels = new int[wide * high];
        icon.getPixels(pixels, 0, wide, 0, 0, wide, high);
        float[] height = new float[pixels.length];
        for (int i = 0; i < pixels.length; i++) height[i] = pixels[i] >>> 24;
        // Soft three times in both directions, so that the edge becomes a slope
        for (int i = 0; i < 6; i++) height = soften(height, wide, i % 2 == 0 ? 1 : wide, wide / 48);
        for (int y = 1; y < high - 1; y++) {
            for (int x = 1; x < wide - 1; x++) {
                int i = y * wide + x;
                if (pixels[i] >>> 24 == 0) continue;
                float toX = (height[i - 1] - height[i + 1]) * 0.075f, toY = (height[i - wide] - height[i + wide]) * 0.075f;
                float size = (float) Math.sqrt(toX * toX + toY * toY + 1);
                toX /= size;
                toY /= size;
                // From 0, the light above, to 1, the floor
                float look = Math.min(1, Math.max(0, 0.5f + 0.46f * toY + 0.10f * toX + 0.40f * (y / (float) high - 0.5f)));
                float lamp = Math.max(0, (-0.45f * toX - 0.62f * toY + 0.64f / size));
                pixels[i] = pixels[i] & 0xFF000000 | mirrored(look, (float) Math.pow(lamp, 22) * 0.8f);
            }
        }
        Bitmap bitmap = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(pixels, 0, wide, 0, 0, wide, high);
        bitmap.setHasMipMap(true);
        return bitmap;
    }

    /** What the metal mirrors, from above to below, and how much of the lamp is in it. */
    private static final float[][] MIRRORED = {{0, 250, 255, 236}, {0.30f, 206, 224, 178}, {0.47f, 112, 138, 84}, {0.505f, 22, 36, 8},
            {0.60f, 58, 92, 26}, {0.80f, 150, 190, 84}, {1, 232, 248, 176}};

    private static int mirrored(float look, float lamp) {
        int i = 1;
        while (look > MIRRORED[i][0]) i++;
        float part = (look - MIRRORED[i - 1][0]) / (MIRRORED[i][0] - MIRRORED[i - 1][0]);
        int colour = 0;
        for (int n = 1; n < 4; n++) {
            colour = colour << 8 | (int) mix(mix(MIRRORED[i - 1][n], MIRRORED[i][n], part), 255, Math.min(1, lamp));
        }
        return colour;
    }

    /** Every number becomes the average of its neighbours. @param step 1 for those beside it, the width for above and below */
    private static float[] soften(float[] from, int wide, int step, int far) {
        float[] to = new float[from.length];
        int lines = step == 1 ? from.length / wide : wide, along = from.length / lines;
        for (int n = 0; n < lines; n++) {
            int first = step == 1 ? n * wide : n;
            float sum = 0;
            for (int i = -far; i < along; i++) {
                if (i + far < along) sum += from[first + (i + far) * step];
                if (i - far > 0) sum -= from[first + (i - far - 1) * step];
                if (i >= 0) to[first + i * step] = sum / (2 * far + 1);
            }
        }
        return to;
    }
}
