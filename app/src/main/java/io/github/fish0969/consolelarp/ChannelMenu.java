package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/** A fresh green room: big glossy panels stand one behind the other, and the names of the channels are above them. */
final class ChannelMenu extends Menu {

    // Looks: change these freely
    private static final float WIDE = 630, HIGH = 480, ROUND = 8;
    // The middle of the first panel, the point where all panels would meet, and how fast they get smaller
    private static final float FRONT_X = 460, FRONT_Y = 612, FAR_X = 2573, FAR_Y = 570, DEPTH = 0.35f;
    private static final int SEEN = 10;
    // How far a panel flies out to the front, counted in panels, until nothing is left of it
    private static final float GONE = 0.8f;
    // Changing the channel: how many seconds it takes, which part of it a panel sinks, and how much later the next one starts
    private static final float CHANGE = 0.42f, SINK = 0.28f, LATER = 0.04f;
    private static final float ICON = 290, MIRROR = 130;
    private static final float NAME_SIZE = 38, NAME_X = 27, NAME_Y = 67;
    private static final int NAME = 0xFFF4F7EC, COUNTER = 0xFF666F74, HINT = 0xFFF0F2F4;

    /** The names of the channels, from the chosen one upwards: base line, size and how well they are seen. */
    private static final float LIST_X = 145;
    private static final float[] LIST_Y = {325, 252, 201, 157, 120, 90}, LIST_SIZE = {60, 43.5f, 34.5f, 28, 26, 24},
            LIST_SEEN = {1, 0.52f, 0.36f, 0.24f, 0.13f, 0};

    /** The colours of a panel from top to bottom, and how far down they are. */
    private static final int[] PANEL_COLOURS = {0xFFC4D21C, 0xFFC9DA22, 0xFFBAD418, 0xFFA2CA10, 0xFF94C30B, 0xFF7AB106,
            0xFF528203, 0xFF385A02, 0xFF1F3602, 0xFF152502};
    private static final float[] PANEL_PLACES = {0, 0.05f, 0.24f, 0.44f, 0.58f, 0.68f, 0.78f, 0.87f, 0.95f, 1};

    /** The order of the channels, by the kinds in Apps. The last one is seen just above the first one. */
    private static final int[] ORDER = {Apps.HOME, Apps.SETTINGS, Apps.APPS, Apps.PHOTOS, Apps.MUSIC,
            Apps.GAMES, Apps.VIDEO};

    private static final class Panel {
        final Apps.Item item;
        String name;
        /** The big silver icon of a green panel, or null when the app shows its own picture. */
        Bitmap icon;
        Shader picture, colours;
        Bitmap mirror;

        Panel(Apps.Item item) {
            this.item = item;
        }
    }

    private final List<Panel[]> channels = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    /** What is a green panel, and its icon. */
    private final Map<String, Integer> green;
    private final Map<Integer, Bitmap> silver = new HashMap<>();

    private final Typeface normal, bold;
    private final Bitmap room = drawRoom(), shadow = drawShadow(), gloss = drawGloss(), ball = drawBall(), user;
    private final Bitmap[] faces = {drawFace(0.48f, 3), drawFace(0.66f, 8), drawFace(0.12f, 21)};

    /** The list of names goes round endlessly, so this counts on and on: 7 can be the same channel as 0. */
    private int turn;
    private float turnPosition;
    /** The channel before, and how much of the change to the new one is over, from 0 to 1. */
    private int before;
    private float change = 1;
    /** Which panel of how many is in front, or null when that has changed. */
    private String counter;

    ChannelMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        normal = Typeface.createFromAsset(context.getAssets(), "selawik.ttf");
        bold = Typeface.createFromAsset(context.getAssets(), "selawik-semibold.ttf");
        green = loadPageIcons();
        loadIcon(R.drawable.line_user);
        user = drawUser();
    }

    // ---- What is in which channel ----

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        List<List<Apps.Item>> kinds = Apps.byKind(columns), lines = new ArrayList<>();
        // The first channel ends with the settings, so that also with few apps its panels reach far into the room
        if (!kinds.get(Apps.SETTINGS).isEmpty()) kinds.get(Apps.HOME).add(kinds.get(Apps.SETTINGS).get(0));
        channels.clear();
        names.clear();
        text.setTypeface(normal);
        text.setTextSize(NAME_SIZE);
        for (int kind : ORDER) {
            List<Apps.Item> items = kinds.get(kind);
            if (items.isEmpty()) continue;
            Panel[] panels = new Panel[items.size()];
            for (int i = 0; i < panels.length; i++) panels[i] = load(items.get(i), i);
            channels.add(panels);
            names.add(getContext().getString(Apps.NAMES[kind]));
            lines.add(items);
        }
        if (lines.isEmpty()) {
            this.lines = lines;
            return;
        }
        setLines(lines, 0, stayOn);
        turn = before = line;
        turnPosition = turn;
        change = 1;
        counter = null;
    }

    private Panel load(Apps.Item item, int index) {
        Panel panel = new Panel(item);
        panel.name = shorten(item.name, WIDE - 2 * NAME_X);
        Integer icon = green.get(item.id);
        if (icon != null) {
            panel.icon = silver.computeIfAbsent(icon, this::drawSilver);
        } else {
            // A shader, because only so a picture gets round corners without cutting in every frame
            Bitmap picture = item.picture.bitmap;
            panel.colours = stretched(softColours(picture, WIDE / HIGH), WIDE, HIGH);
            if (isBanner(picture)) panel.picture = stretched(picture, WIDE, WIDE * picture.getHeight() / picture.getWidth());
        }
        panel.mirror = drawMirror(panel, index);
        return panel;
    }

    private static Shader stretched(Bitmap picture, float wide, float high) {
        Shader shader = new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix matrix = new Matrix();
        // The middle of the first and the last dot lies on the edge, else the colours of the edges get mixed
        matrix.setTranslate(-0.5f, -0.5f);
        matrix.postScale(wide / (picture.getWidth() - 1), high / (picture.getHeight() - 1));
        matrix.postTranslate(0, (HIGH - high) / 2);
        shader.setLocalMatrix(matrix);
        return shader;
    }

    @Override
    String lineName() {
        return names.get(line);
    }

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        counter = null;
        if (y == 0) {
            move(0, x);
            return;
        }
        if (lines.size() == 1) return;
        // When the last change is not over yet, the panels that are seen sink from where they are
        if (change > SINK) {
            before = line;
            change = SINK * Math.max(0, 1 - (change - SINK) / (1 - SINK - 5 * LATER));
        }
        line = Math.floorMod(line + y, lines.size());
        turn += y;
        changed();
    }

    // ---- Drawing ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        turnPosition = Motion.approach(turnPosition, turn, seconds);
        change = Math.min(1, change + seconds / CHANGE);
        return moving || turnPosition != turn || change != 1;
    }

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        fill(Color.WHITE);
        drawInto(canvas, room, 0, 0, width, 1080);
        drawStatus(canvas, width);
        if (lines.isEmpty()) return;

        if (change < 1) drawPanels(canvas, before, true, width);
        drawPanels(canvas, line, false, width);
        drawList(canvas);

        text.setTypeface(normal);
        text.setTextSize(30);
        text.setColor(COUNTER);
        if (counter == null) {
            counter = getContext().getString(R.string.place_of, place[line] + 1, lines.get(line).size());
        }
        canvas.drawText(counter, LIST_X, 891, text);
    }

    /** @param old true for the channel that was just left: its panels sink into the floor before the new ones rise */
    private void drawPanels(Canvas canvas, int channel, boolean old, float width) {
        Panel[] panels = channels.get(channel);
        float position = placePosition[channel];
        for (int i = Math.min(panels.length - 1, (int) position + SEEN); i >= 0; i--) {
            float away = i - position;
            if (away <= -GONE) return;
            float size = 1 / (1 + DEPTH * away), x = middle(size);
            if (x - WIDE / 2 * size > width) continue;
            // The one that flies out to the left fades, and so do the ones that are very far away
            float alpha = Math.min(1, Math.min((away + GONE) / 0.45f, (SEEN - away) / 3));
            float up = up(away, old);
            if (up == 0) continue;
            canvas.save();
            canvas.translate(x, FAR_Y + (FRONT_Y + HIGH / 2 - FAR_Y) * size);
            canvas.scale(size, size * up);
            canvas.translate(-WIDE / 2, -HIGH);
            // Where the panel in front of this one ends
            float front = 1 / (1 + DEPTH * (away - 1)), edge = (middle(front) + WIDE / 2 * front - x) / size + WIDE / 2;
            boolean behind = i > 0 && away > 0.3f && edge > -34;
            fill(fade(Color.WHITE, alpha));
            canvas.save();
            if (behind) canvas.clipRect(Math.max(0, edge), HIGH, WIDE, HIGH + MIRROR); // or two mirror images lie on each other
            drawInto(canvas, panels[i].mirror, 0, HIGH, WIDE, HIGH + MIRROR);
            canvas.restore();
            drawPanel(canvas, panels[i], i, alpha);
            // Only the first two names can be read, the others are partly behind a panel
            float name = alpha * Math.max(0, Math.min(1, (1.15f - away) / 0.15f));
            drawName(canvas, panels[i].name, name);
            if (behind) {
                // While the panel in front sinks, its shadow goes first
                float high = Math.max(0, 4 * up(away - 1, old) - 3);
                fill(fade(Color.WHITE, alpha * high * Math.min(1, 1 + edge / 34)));
                drawInto(canvas, shadow, Math.max(0, edge), 0, Math.max(0, edge) + 34, HIGH);
            }
            canvas.scale(1, -1);
            canvas.translate(0, -2 * HIGH);
            drawName(canvas, panels[i].name, name * 0.13f);
            canvas.restore();
        }
    }

    /** How much of a panel is above the floor, from 0 to 1. The first one moves first. */
    private float up(float away, boolean old) {
        float time = change - LATER * Math.max(0, Math.min(5, away));
        float part = Math.max(0, Math.min(1, old ? 1 - time / SINK : (time - SINK) / (1 - SINK - 5 * LATER)));
        return part * part * (3 - 2 * part);
    }

    private static float middle(float size) {
        return FAR_X + (FRONT_X - FAR_X) * size;
    }

    /** Everything on a panel but its name. Its top left corner is at 0, 0. */
    private void drawPanel(Canvas canvas, Panel panel, int index, float alpha) {
        fill(fade(Color.WHITE, alpha));
        if (panel.icon != null) {
            drawInto(canvas, faces[index % faces.length], 0, 0, WIDE, HIGH);
            float k = ICON / 180;
            drawInto(canvas, panel.icon, WIDE / 2 - 110 * k, 203 - 110 * k, WIDE / 2 + 110 * k, 203 + 190 * k);
            return;
        }
        box.set(0, 0, WIDE, HIGH);
        // Something white behind pictures with holes, but while it fades that would only be seen as a fog
        if (alpha == 1) canvas.drawRoundRect(box, ROUND, ROUND, paint);
        if (panel.picture != null) drawShader(canvas, panel.picture);
        drawShader(canvas, panel.colours);
        if (panel.picture == null) {
            drawInto(canvas, panel.item.picture.bitmap, WIDE / 2 - 135, 200 - 135, WIDE / 2 + 135, 200 + 135);
        }
        drawInto(canvas, gloss, 0, 0, WIDE, HIGH);
    }

    private void drawShader(Canvas canvas, Shader shader) {
        paint.setShader(shader);
        box.set(0, 0, WIDE, HIGH);
        canvas.drawRoundRect(box, ROUND, ROUND, paint);
        paint.setShader(null);
    }

    private void drawName(Canvas canvas, String name, float alpha) {
        if (alpha <= 0) return;
        text.setTypeface(normal);
        text.setTextSize(NAME_SIZE);
        text.setTextAlign(Paint.Align.LEFT);
        shadowText(canvas, name, NAME_X, HIGH - NAME_Y, NAME, alpha);
    }

    /** Letters with a thin dark edge at the lower right. */
    private void shadowText(Canvas canvas, String words, float x, float y, int colour, float alpha) {
        text.setColor(fade(Color.BLACK, alpha * alpha * 0.45f));
        canvas.drawText(words, x + 2, y + 2, text);
        text.setColor(fade(colour, alpha));
        canvas.drawText(words, x, y, text);
    }

    /** The names of the channels: the chosen one is at the bottom, the ones above it are smaller and paler. */
    private void drawList(Canvas canvas) {
        int count = names.size(), last = LIST_Y.length - 1;
        text.setTextAlign(Paint.Align.LEFT);
        for (int i = (int) Math.ceil(turnPosition); turnPosition - i < Math.min(count, last); i--) {
            drawChannel(canvas, i, turnPosition - i, count);
        }
        // The one that leaves downwards, or comes from there
        int below = (int) Math.ceil(turnPosition);
        if (below != turnPosition) drawChannel(canvas, below, turnPosition - below, count);
    }

    /** @param up how many places above the chosen one, can be a bit below 0 */
    private void drawChannel(Canvas canvas, int index, float up, int count) {
        int at = Math.max(0, Math.min(LIST_Y.length - 2, (int) Math.floor(up)));
        float part = up - at;
        // With few channels the same name leaves at the top and comes in at the bottom, but it is never seen twice
        float alpha = up < 0 ? 1 + 2.2f * up : mix(LIST_SEEN[at], LIST_SEEN[at + 1], part) * Math.min(1, 2 * (count - up) - 1);
        if (alpha <= 0) return;
        float near = Math.max(0, 1 - Math.abs(up));
        text.setTypeface(bold);
        text.setTextSize(mix(LIST_SIZE[at], LIST_SIZE[at + 1], part));
        float y = mix(LIST_Y[at], LIST_Y[at + 1], part);
        shadowText(canvas, names.get(Math.floorMod(index, count)), LIST_X, y, Color.WHITE, alpha);
        fill(fade(0xFFE2E8DA, near * near * near * Math.min(1, alpha)));
        box.set(LIST_X - 22, y - 30, LIST_X - 6, y - 14);
        canvas.drawRoundRect(box, 3, 3, paint);
    }

    /** The time and a blank user at the top right, and what the middle button does at the bottom left. */
    private void drawStatus(Canvas canvas, float width) {
        drawInto(canvas, user, width - 243, 96, width - 145, 194);
        text.setTypeface(normal);
        text.setTextSize(37);
        text.setTextAlign(Paint.Align.RIGHT);
        shadowText(canvas, clock(), width - 256, 157, NAME, 1);

        fill(Color.WHITE);
        drawInto(canvas, ball, 146, 955, 190, 999);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(bold);
        text.setTextSize(25);
        text.setColor(0xFF1C2E04);
        canvas.drawText("A", 168, 985, text);
        text.setTypeface(normal);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(30);
        shadowText(canvas, getContext().getString(R.string.select), 198, 988, HINT, 1);
    }

    // ---- Soft pictures, made once because they are the same in every frame ----

    /** The green wall, the grey floor and the rings of light on it. Measured on a screen that is 1280 wide. */
    private static Bitmap drawRoom() {
        Bitmap bitmap = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.scale(0.75f, 0.75f);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        cover(canvas, 1280, 720, new LinearGradient(0, 0, 0, 420, new int[]{0xFF446C08, 0xFF5E8712, 0xFF78A030, 0xFF8CB05C,
                0xFF9EBA92, 0xFFA8C0B4, 0xFFB6CDC8, 0xFFD2E3E5}, new float[]{0, 0.14f, 0.28f, 0.43f, 0.57f, 0.69f, 0.84f, 1},
                Shader.TileMode.CLAMP), null);
        // Dark corners, grey on the right, and a yellow light behind the last panels
        light(canvas, paint, 0, -40, 390, 390, 0xC8082000);
        light(canvas, paint, -20, 235, 330, 170, 0xB0588800);
        light(canvas, paint, 1100, 170, 620, 210, 0x90788CA0);
        light(canvas, paint, 790, -20, 240, 110, 0x48A8C890);
        light(canvas, paint, 1330, 0, 760, 300, 0xE0202A28);
        light(canvas, paint, 1330, 325, 230, 150, 0xE8CCDC38);

        Random random = new Random(11);
        for (int i = 0; i < 26; i++) {
            float x = 520 + 760 * random.nextFloat(), y = 20 + 270 * random.nextFloat(), size = 4 + 10 * random.nextFloat();
            rings(canvas, paint, x, y, size, i % 3, 0x0DE8FFD8);
        }
        rings(canvas, paint, 890, 235, 105, 4, 0x07E8FFE0);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x16304030);
        canvas.drawCircle(1262, 268, 78, paint);

        paint.setShader(new LinearGradient(0, 402, 0, 720, new int[]{0xFF6A747C, 0xFF525C65, 0xFF4B555F, 0xFF4E5860, 0xFF424549},
                new float[]{0, 0.07f, 0.16f, 0.5f, 1}, Shader.TileMode.CLAMP));
        paint.setColor(Color.WHITE);
        // The horizon is a very flat arc
        canvas.drawCircle(640, 402 + 14000, 14000, paint);
        paint.setShader(null);
        light(canvas, paint, 230, 592, 1080, 132, 0xFFB2BBCA);
        light(canvas, paint, 230, 665, 1000, 120, 0x80A0A4AC);

        for (int size : new int[]{34, 62, 85, 140, 158, 178, 206, 218, 276, 294}) {
            ellipse(canvas, paint, size, size % 4 == 2 ? 0x1ED8E0E8 : 0x12D8E0E8);
        }
        return bitmap;
    }

    private static void ellipse(Canvas canvas, Paint paint, float size, int colour) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.6f);
        paint.setColor(colour);
        canvas.drawOval(1158 - size, 672 - size * 0.345f, 1158 + size, 672 + size * 0.345f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** A soft light, or a soft shade when it is dark. */
    private static void light(Canvas canvas, Paint paint, float x, float y, float wide, float high, int colour) {
        int alpha = colour >>> 24;
        int[] colours = new int[6];
        for (int i = 0; i < 6; i++) {
            float far = i / 5f;
            colours[i] = fade(colour, alpha / 255f * (1 - far * far * (3 - 2 * far)));
        }
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(wide, high);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setShader(new RadialGradient(0, 0, 1, colours, null, Shader.TileMode.CLAMP));
        canvas.drawCircle(0, 0, 1, paint);
        paint.setShader(null);
        canvas.restore();
    }

    /** Thin circles in each other, or a pale disc when count is 0. */
    private static void rings(Canvas canvas, Paint paint, float x, float y, float size, int count, int colour) {
        paint.setColor(colour);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(x, y, count == 0 ? size : size * 0.3f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1 + size / 8);
        for (int i = 0; i < count; i++) canvas.drawCircle(x, y, size * (1 - 0.27f * i), paint);
        paint.setStyle(Paint.Style.FILL);
    }

    /** A green panel. The light is somewhere else on every one: 0 is left, 1 is right. */
    private static Bitmap drawFace(float lightX, int seed) {
        int wide = (int) WIDE, high = (int) HIGH;
        Bitmap bitmap = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        cover(canvas, wide, high, new LinearGradient(0, 0, 0, high, PANEL_COLOURS, PANEL_PLACES, Shader.TileMode.CLAMP), null);
        light(canvas, paint, wide, 150, 280, 420, 0x7892C420);
        light(canvas, paint, wide * lightX, 90, 260, 230, 0x90F0EC20);
        light(canvas, paint, wide * lightX, 24, 280, 120, 0xD0FFFBB8);
        cover(canvas, wide, 8, new LinearGradient(0, 0, 0, 8, new int[]{0xE0CCD81C, 0xE0CCD81C, 0x00CCD81C}, null,
                Shader.TileMode.CLAMP), null);

        Random random = new Random(seed);
        for (int i = 0; i < 60; i++) {
            // Most of them are in a bunch on the right, some are at the left
            boolean right = i % 3 > 0;
            float x = right ? wide * (0.99f - 0.21f * random.nextFloat()) : wide * 0.24f * random.nextFloat();
            float y = high * (0.2f + 0.68f * random.nextFloat());
            float size = 5 + 40 * (float) Math.pow(random.nextFloat(), 4);
            rings(canvas, paint, x, y, size, i % 4 == 0 ? 0 : 1 + i % 2, 0x26E6F87A);
        }
        shape(bitmap, canvas, paint, wide, high);
        return bitmap;
    }

    /** Light and shade over the picture of an app, so that it is the same kind of glass. */
    private static Bitmap drawGloss() {
        int wide = (int) WIDE, high = (int) HIGH;
        Bitmap bitmap = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        light(canvas, paint, wide * 0.42f, 0, 420, 190, 0x70FFFFFF);
        cover(canvas, wide, high, new LinearGradient(0, 0, 0, high, new int[]{0, 0, 0x38000000, 0xA0000000, 0xD8000000},
                new float[]{0, 0.52f, 0.68f, 0.84f, 1}, Shader.TileMode.CLAMP), null);
        shape(bitmap, canvas, paint, wide, high);
        return bitmap;
    }

    /** Gives a panel a thin light at its upper edge, and its round corners. */
    private static void shape(Bitmap bitmap, Canvas canvas, Paint paint, int wide, int high) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3);
        paint.setColor(Color.WHITE);
        paint.setShader(new LinearGradient(0, 0, 0, 60, 0x70FFFFC0, 0x00FFFFC0, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(1, 1, wide - 1, high - 1, ROUND, ROUND, paint);
        paint.setShader(null);

        Bitmap mask = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        paint.setStyle(Paint.Style.FILL);
        new Canvas(mask).drawRoundRect(0, 0, wide, high, ROUND, ROUND, paint);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        canvas.drawBitmap(mask, 0, 0, paint);
        bitmap.setHasMipMap(true); // The panels far away are much smaller
    }

    /** An icon like polished silver, its lower part like green glass, with a shadow and a mirror image. */
    private Bitmap drawSilver(int icon) {
        Bitmap shape = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(shape);
        drawIcon(canvas, icon, 90, 90, 180, Color.WHITE);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        paint.setShader(new LinearGradient(0, 0, 0, 120, 0xFFFFFFFF, 0xFFC8CBC0, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, 180, 180, paint);
        paint.setShader(new LinearGradient(0, 85, 0, 170, 0xFFB6C184, 0xFFB8D60E, Shader.TileMode.CLAMP));
        canvas.drawCircle(150, 88 + 420, 420, paint);

        // Where the icon ends, because not every one fills its square
        int[] dots = new int[180 * 180];
        shape.getPixels(dots, 0, 180, 0, 0, 180, 180);
        int last = dots.length - 1;
        while (last > 0 && Color.alpha(dots[last]) < 128) last--;
        int bottom = last / 180 + 1;
        Paint soft = new Paint();
        soft.setMaskFilter(new BlurMaskFilter(9, BlurMaskFilter.Blur.NORMAL));
        int[] offset = new int[2];
        Bitmap dark = shape.extractAlpha(soft, offset);
        Bitmap bitmap = Bitmap.createBitmap(220, 300, Bitmap.Config.ARGB_8888);
        canvas = new Canvas(bitmap);
        paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        // The mirror image first: upside down and soon gone
        canvas.save();
        canvas.translate(20, 20 + 2 * bottom + 8);
        canvas.scale(1, -1);
        paint.setColor(Color.WHITE);
        canvas.drawBitmap(shape.extractAlpha(), 0, 0, paint);
        canvas.restore();
        cover(canvas, 220, 300, new LinearGradient(0, 28 + bottom, 0, 92 + bottom, 0x48000000, 0, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN);
        paint.setColor(0x70203000);
        box.set(0, 0, dark.getWidth(), dark.getHeight());
        box.offset(20 + offset[0], 23 + offset[1]);
        canvas.drawBitmap(dark, null, box, paint);
        paint.setColor(Color.WHITE);
        canvas.drawBitmap(shape, 20, 20, paint);
        return bitmap;
    }

    /** What the floor shows of a panel: its lower part, upside down, pale and soon gone. */
    private Bitmap drawMirror(Panel panel, int index) {
        float k = 0.25f;
        int wide = (int) (WIDE * k), high = (int) Math.ceil(MIRROR * k);
        Bitmap bitmap = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.save();
        canvas.scale(k, -k);
        canvas.translate(0, -HIGH);
        drawPanel(canvas, panel, index, 1);
        // Dark where the panel stands, then brighter
        cover(canvas, (int) WIDE, (int) HIGH, new LinearGradient(0, HIGH, 0, HIGH - 40, 0x80D8E4E2, 0xD0E2ECEE, Shader.TileMode.CLAMP), null);
        canvas.restore();
        cover(canvas, wide, high, new LinearGradient(0, 0, 0, high, new int[]{0x90000000, 0x58000000, 0x24000000, 0},
                null, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN);
        return bitmap;
    }

    /** The shadow of a panel on the one behind it. */
    private static Bitmap drawShadow() {
        Bitmap bitmap = Bitmap.createBitmap(32, 2, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 32, 2, new LinearGradient(0, 0, 32, 0, new int[]{0x70101800, 0x30101800, 0}, null,
                Shader.TileMode.CLAMP), null);
        return bitmap;
    }

    /** The green button beside the hint. */
    private static Bitmap drawBall() {
        Bitmap bitmap = Bitmap.createBitmap(66, 66, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        light(canvas, paint, 33, 35, 33, 31, 0xA0203008);
        paint.setColor(0xFF5A8812);
        canvas.drawCircle(33, 33, 26, paint);
        light(canvas, paint, 33, 46, 26, 22, 0xFFB8DC3C);
        light(canvas, paint, 33, 18, 22, 13, 0xE0F4FFC8);
        return bitmap;
    }

    /** A blank picture for the user. */
    private Bitmap drawUser() {
        Bitmap bitmap = Bitmap.createBitmap(98, 98, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        cover(canvas, 98, 98, new LinearGradient(0, 0, 0, 98, 0xFFC4D924, 0xFF5C8E06, Shader.TileMode.CLAMP), null);
        light(canvas, new Paint(Paint.ANTI_ALIAS_FLAG), 40, 0, 70, 46, 0xC0FFFBB8);
        drawIcon(canvas, R.drawable.line_user, 49, 52, 76, 0xFFF4F6F0);
        stroke(0x60FFFFFF, 3);
        canvas.drawRect(1, 1, 97, 97, paint);
        return bitmap;
    }
}
