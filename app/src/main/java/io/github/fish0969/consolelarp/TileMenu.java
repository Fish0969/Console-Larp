package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.provider.Settings;
import android.text.TextUtils;
import android.text.format.DateFormat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The second style: a light screen with a row of square apps, and round buttons for the settings under it. */
final class TileMenu extends Menu {

    // Looks: change these freely
    private static final int BACKGROUND = 0xFFECEDEF, EMPTY = 0xFFEFF0F2, EMPTY_EDGE = 0xFFF8F9F9;
    private static final int DARK = 0xFF2D2D2D, GREY = 0xFF6E7171, DIVIDER = 0xFF8E8F91;
    private static final int NAME = 0xFF27B6C0, RING = 0xFF2FBAC2, RING_LIGHT = 0xFF6CEDEB;
    private static final float TILE_X = 161, TILE_Y = 291, TILE_SIZE = 384, TILE_GAP = 405;
    private static final float BUTTON_Y = 816, BUTTON_GAP = 135, BUTTON_SIZE = 53, CHOSEN_BUTTON_SIZE = 60;
    private static final float USER_X = 136, USER_Y = 98, USER_SIZE = 43;

    /** The round ones: the id from Apps, icon, colour of the circle and of the icon. The first is at the top left. */
    private static final Object[][] BUTTONS = {
            {Settings.ACTION_SYNC_SETTINGS, R.drawable.line_user, 0xFF4F8FD0, Color.WHITE},
            {Settings.ACTION_WIFI_SETTINGS, R.drawable.line_network, 0xFFE71A26, Color.WHITE},
            {Settings.ACTION_DEVICE_INFO_SETTINGS, R.drawable.line_about, Color.WHITE, 0xFF55AF3C},
            {"com.android.vending", R.drawable.line_store, Color.WHITE, 0xFFE34A3C},
            {Settings.ACTION_SOUND_SETTINGS, R.drawable.line_sound, Color.WHITE, 0xFFF09A1A},
            {Settings.ACTION_DREAM_SETTINGS, R.drawable.line_dream, Color.WHITE, 0xFF3C69B0},
            {Settings.ACTION_CAST_SETTINGS, R.drawable.line_cast, Color.WHITE, 0xFF2CB0BC},
            {Settings.ACTION_BLUETOOTH_SETTINGS, R.drawable.line_controller, Color.WHITE, GREY},
            {Settings.ACTION_INTERNAL_STORAGE_SETTINGS, R.drawable.line_storage, Color.WHITE, GREY},
            {Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS, R.drawable.line_apps, Color.WHITE, GREY},
            {Settings.ACTION_DATE_SETTINGS, R.drawable.line_date, Color.WHITE, GREY},
            {Settings.ACTION_SETTINGS, R.drawable.line_settings, Color.WHITE, GREY},
            {Apps.STYLE, R.drawable.line_style, Color.WHITE, GREY},
    };

    /** The rows from top to bottom. */
    private static final int USER = 0, TILES = 1, ROUND = 2;

    private final Map<Integer, Bitmap> icons = new HashMap<>();
    private final Map<String, Object[]> looks = new HashMap<>();
    private final Map<Apps.Item, Bitmap> backs = new HashMap<>();

    /** The first tile on the screen, and where the drawing is on its way there. */
    private int first;
    private float scroll;

    private String[] clock = {};
    private int network = R.drawable.line_offline;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();

    TileMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        for (Object[] button : BUTTONS) {
            looks.put((String) button[0], button);
            loadIcon((int) button[1]);
        }
        loadIcon(R.drawable.line_wired);
        loadIcon(R.drawable.line_offline);
    }

    /** Only the shape, the colour comes when it is drawn. */
    private void loadIcon(int icon) {
        Bitmap shape = BitmapFactory.decodeResource(getResources(), icon).extractAlpha();
        shape.setHasMipMap(true);
        icons.put(icon, shape);
    }

    @Override
    void setColumns(List<Apps.Column> columns, String stayOn) {
        // Videos first, because this is a TV
        List<Apps.Column> order = new ArrayList<>(columns);
        order.sort(Comparator.comparing(column -> column.kind != Apps.VIDEO));
        Map<String, Apps.Item> all = new LinkedHashMap<>();
        for (Apps.Column column : order) {
            for (Apps.Item item : column.items) all.put(item.id, item);
        }

        List<Apps.Item> user = new ArrayList<>(), tiles = new ArrayList<>(), round = new ArrayList<>();
        for (Object[] button : BUTTONS) {
            Apps.Item item = all.remove((String) button[0]);
            if (item != null) (button == BUTTONS[0] ? user : round).add(item);
        }
        // The other settings pages are all behind the button of the TV settings
        backs.clear();
        for (Apps.Item item : all.values()) {
            if (item.about != null) continue;
            tiles.add(item);
            backs.put(item, coloursOf(item.picture.bitmap));
        }
        setLines(Arrays.asList(user, tiles, round), TILES, stayOn);
        first = firstTile();
        scroll = first;
    }

    /**
     * The upper and the lower edge of a picture, so small that only soft colours are left.
     * They fill the tile above and below a wide picture, and all around an icon.
     */
    private static Bitmap coloursOf(Bitmap picture) {
        int width = picture.getWidth(), height = picture.getHeight(), strip = height / 12;
        // The corners of icons are often empty, so look further inside
        int inside = width > height ? 0 : height / 6;
        Bitmap small = Bitmap.createBitmap(192, 64, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(small);
        canvas.drawColor(Color.WHITE);
        RectF half = new RectF();
        for (int i = 0; i < 2; i++) {
            half.set(0, i * 32, 192, i * 32 + 32);
            int top = i == 0 ? inside : height - inside - strip;
            canvas.drawBitmap(Bitmap.createBitmap(picture, inside, top, width - 2 * inside, strip), null, half, null);
        }
        for (int i = 0; i < 5; i++) {
            small = Bitmap.createScaledBitmap(small, small.getWidth() / 2, small.getHeight() / 2, true);
        }
        return small;
    }

    @Override
    void go(int x, int y) {
        move(y, x);
    }

    private int firstTile() {
        int seen = (int) ((width() - TILE_X - TILE_SIZE) / TILE_GAP) + 1;
        return Motion.firstSeen(first, place[TILES], seen);
    }

    // ---- Drawing ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        if (lines.isEmpty()) return moving;
        first = firstTile();
        scroll = Motion.approach(scroll, first, seconds);
        return moving || scroll != first;
    }

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        canvas.drawColor(BACKGROUND);
        drawStatus(canvas, width);
        if (lines.isEmpty()) return;
        float light = 0.5f + 0.5f * (float) Math.sin(now / 250.0);
        drawTiles(canvas, width, light);
        drawFooter(canvas, width);

        for (Apps.Item item : lines.get(USER)) {
            float chosen = close(USER, linePosition);
            fill(Color.WHITE);
            canvas.drawCircle(USER_X, USER_Y, USER_SIZE + 4, paint);
            drawRound(canvas, item, USER_X, USER_Y, USER_SIZE, chosen, light);
            drawName(canvas, item.name, USER_X, 196, 34, chosen, width);
        }

        List<Apps.Item> round = lines.get(ROUND);
        float left = width / 2 - (round.size() - 1) * BUTTON_GAP / 2;
        for (int i = 0; i < round.size(); i++) {
            float x = left + i * BUTTON_GAP;
            float chosen = close(i, placePosition[ROUND]) * close(ROUND, linePosition);
            fill(0x0C000000);
            canvas.drawCircle(x, BUTTON_Y + 2, BUTTON_SIZE + 2, paint);
            drawRound(canvas, round.get(i), x, BUTTON_Y, mix(BUTTON_SIZE, CHOSEN_BUTTON_SIZE, chosen), chosen, light);
            drawName(canvas, round.get(i).name, x, 928, 38.5f, chosen, width);
        }
    }

    private void drawTiles(Canvas canvas, float width, float light) {
        List<Apps.Item> tiles = lines.get(TILES);
        // Empty places fill the row up to the right edge
        for (int i = Math.max(0, (int) scroll - 1); TILE_X + (i - scroll) * TILE_GAP < width; i++) {
            float x = TILE_X + (i - scroll) * TILE_GAP;
            if (i < tiles.size()) {
                drawTile(canvas, tiles.get(i), x);
            } else {
                fill(EMPTY);
                canvas.drawRect(x, TILE_Y, x + TILE_SIZE, TILE_Y + TILE_SIZE, paint);
                stroke(EMPTY_EDGE, 4);
                canvas.drawRect(x + 2, TILE_Y + 2, x + TILE_SIZE - 2, TILE_Y + TILE_SIZE - 2, paint);
            }
        }

        float row = close(TILES, linePosition);
        if (row == 0) return;
        float x = TILE_X + (placePosition[TILES] - scroll) * TILE_GAP;
        drawFrame(canvas, x, 1.5f, 3, fade(Color.WHITE, row));
        drawFrame(canvas, x, 6.5f, 7, fade(RING, row));
        drawFrame(canvas, x, 6.5f, 7, fade(RING_LIGHT, row * light));
        for (int i = 0; i < tiles.size(); i++) {
            drawName(canvas, tiles.get(i).name, TILE_X + (i - scroll) * TILE_GAP + TILE_SIZE / 2, 257, 46.4f,
                    row * close(i, placePosition[TILES]), width);
        }
    }

    /** Wide pictures reach from edge to edge, icons are in the middle. */
    private void drawTile(Canvas canvas, Apps.Item item, float x) {
        fill(Color.WHITE);
        box.set(x, TILE_Y, x + TILE_SIZE, TILE_Y + TILE_SIZE);
        canvas.drawBitmap(backs.get(item), null, box, paint);
        Bitmap picture = item.picture.bitmap;
        float halfWidth = picture.getWidth() > picture.getHeight() ? TILE_SIZE / 2 : TILE_SIZE * 0.31f;
        float halfHeight = halfWidth * picture.getHeight() / picture.getWidth();
        box.set(x + TILE_SIZE / 2 - halfWidth, TILE_Y + TILE_SIZE / 2 - halfHeight,
                x + TILE_SIZE / 2 + halfWidth, TILE_Y + TILE_SIZE / 2 + halfHeight);
        canvas.drawBitmap(picture, null, box, paint);
    }

    /** @param away how far the middle of the line is from the tile */
    private void drawFrame(Canvas canvas, float x, float away, float thick, int colour) {
        stroke(colour, thick);
        canvas.drawRoundRect(x - away, TILE_Y - away, x + TILE_SIZE + away, TILE_Y + TILE_SIZE + away,
                away, away, paint);
    }

    private void drawRound(Canvas canvas, Apps.Item item, float x, float y, float size, float chosen, float light) {
        Object[] look = looks.get(item.id);
        fill((int) look[2]);
        canvas.drawCircle(x, y, size, paint);
        drawIcon(canvas, (int) look[1], x, y, 56, (int) look[3]);
        if (chosen == 0) return;
        stroke(fade(RING, chosen), 7);
        canvas.drawCircle(x, y, size + 3, paint);
        stroke(fade(RING_LIGHT, chosen * light), 7);
        canvas.drawCircle(x, y, size + 3, paint);
    }

    private void drawIcon(Canvas canvas, int icon, float x, float y, float size, int colour) {
        fill(colour);
        box.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2);
        canvas.drawBitmap(icons.get(icon), null, box, paint);
    }

    /** The name of what is chosen. It stays on the screen even when it is wider than its picture. */
    private void drawName(Canvas canvas, String name, float x, float y, float size, float alpha, float width) {
        if (alpha == 0) return;
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(size);
        text.setColor(fade(NAME, alpha * alpha)); // so two names are hardly seen at the same time
        String shown = TextUtils.ellipsize(name, text, 800, TextUtils.TruncateAt.END).toString();
        float half = text.measureText(shown) / 2;
        canvas.drawText(shown, Math.max(64 + half, Math.min(width - 64 - half, x)), y, text);
    }

    /** The time and how the TV is connected, at the top right. */
    private void drawStatus(Canvas canvas, float width) {
        if (isNewMinute()) {
            // AM and PM are smaller than the numbers
            clock = DateFormat.getTimeFormat(getContext()).format(new Date()).split("\\p{Z}+");
            network = networkIcon();
        }
        text.setTextAlign(Paint.Align.RIGHT);
        text.setColor(DARK);
        float x = width - 152;
        for (int i = clock.length - 1; i >= 0; i--) {
            text.setTextSize(i == 0 ? 43 : 28);
            text.setLetterSpacing(i == 0 ? 0.1f : 0.04f);
            canvas.drawText(clock[i], x, 113, text);
            x -= text.measureText(clock[i]) + 2;
        }
        text.setLetterSpacing(0);
        drawIcon(canvas, network, width - 97, 98, 42, DARK);
    }

    private int networkIcon() {
        ConnectivityManager manager = getContext().getSystemService(ConnectivityManager.class);
        NetworkCapabilities current = manager.getNetworkCapabilities(manager.getActiveNetwork());
        if (current == null) return R.drawable.line_offline;
        return current.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                ? R.drawable.line_wired : R.drawable.line_network;
    }

    /** The line at the bottom, a controller, and what the middle button does. */
    private void drawFooter(Canvas canvas, float width) {
        fill(DIVIDER);
        canvas.drawRect(45, 969, width - 45, 971, paint);
        for (int i = 0; i < 4; i++) {
            fill(i == 0 ? 0xFF7DC832 : 0xFFB9BABB);
            canvas.drawRect(80, 996 + i * 15, 90, 1006 + i * 15, paint);
        }
        drawIcon(canvas, R.drawable.line_controller, 138, 1025, 68, DARK);

        String hint = getContext().getString(line == TILES ? R.string.start : R.string.ok);
        text.setColor(DARK);
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(37);
        canvas.drawText(hint, width - 94, 1038, text);
        float x = width - 131 - text.measureText(hint);
        fill(DARK);
        canvas.drawCircle(x, 1025, 19, paint);
        text.setColor(BACKGROUND);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(27);
        canvas.drawText("A", x, 1034.5f, text);
    }

    private void fill(int colour) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colour);
    }

    private void stroke(int colour, float thick) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(thick);
        paint.setColor(colour);
    }

    private static int fade(int colour, float alpha) {
        return colour & 0xFFFFFF | (int) (255 * alpha) << 24;
    }
}
