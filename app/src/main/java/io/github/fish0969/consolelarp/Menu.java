package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * What all styles share: choosing with the remote control or by touch, and moving softly.
 * A style puts everything into lines, which it can draw as columns or as rows.
 */
abstract class Menu extends View {

    private final Consumer<Apps.Item> open;
    private final Runnable moved;

    List<List<Apps.Item>> lines = Collections.emptyList();
    // What is chosen, and where the drawing is on its way there
    int line;
    int[] place = {};
    float linePosition;
    float[] placePosition = {};

    private boolean running;
    private long lastFrame, minute;
    private String clock = "";
    /** The line that the screen reader named last. */
    private int said;

    final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final RectF box = new RectF();
    private final Map<Integer, Bitmap> icons = new HashMap<>();

    /** @param moved runs when something else is chosen with the remote control */
    Menu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context);
        this.open = open;
        this.moved = moved;
        setFocusable(true);
        setFocusableInTouchMode(true);
        // Letters that are not in this font come from the font of the device
        text.setTypeface(Typeface.createFromAsset(context.getAssets(), "menu.ttf"));
    }

    /** @param stayOn the id of what is chosen at the start, or null */
    abstract void setColumns(List<Apps.Column> columns, String stayOn);

    /** Goes one step to the right or down, or back when it is negative. */
    abstract void go(int x, int y);

    /** Draws everything on a screen that is 1080 high. */
    abstract void drawMenu(Canvas canvas, float width, long now);

    /** @param start the line that is chosen when stayOn is not there */
    final void setLines(List<List<Apps.Item>> loaded, int start, String stayOn) {
        lines = loaded;
        place = new int[loaded.size()];
        placePosition = new float[loaded.size()];
        int before = line;
        boolean found = false;
        line = loaded.get(start).isEmpty() ? loaded.size() - 1 : start;
        for (int i = 0; i < loaded.size(); i++) {
            for (int j = 0; j < loaded.get(i).size(); j++) {
                if (!loaded.get(i).get(j).id.equals(stayOn)) continue;
                // An app can be in two lines, then it stays in the one where it was
                if (found && line == before) continue;
                found = true;
                line = i;
                place[i] = j;
                placePosition[i] = j;
            }
        }
        linePosition = line;
        said = line;
        invalidate();
    }

    final void setRunning(boolean running) {
        this.running = running;
        lastFrame = SystemClock.uptimeMillis();
        minute = 0;
        invalidate();
    }

    final String chosenId() {
        return lines.isEmpty() ? null : chosen().id;
    }

    final Apps.Item chosen() {
        return lines.get(line).get(place[line]);
    }

    // ---- Remote control and touch ----

    @Override
    public boolean onKeyDown(int key, KeyEvent event) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT: go(-1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: go(1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_UP: go(0, -1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: go(0, 1); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                // A held button repeats, but the app should start only once
                if (event.getRepeatCount() == 0) press();
                return true;
            default: return super.onKeyDown(key, event);
        }
    }

    final void move(int lineStep, int placeStep) {
        if (lines.isEmpty()) return;
        int newLine = line + lineStep;
        while (newLine >= 0 && newLine < lines.size() && lines.get(newLine).isEmpty()) newLine += lineStep;
        if (newLine < 0 || newLine >= lines.size()) newLine = line;
        int last = lines.get(newLine).size() - 1;
        int newPlace = Math.max(0, Math.min(last, place[newLine] + placeStep));
        if (newLine == line && newPlace == place[line]) return;
        line = newLine;
        place[line] = newPlace;
        changed();
    }

    /** Has to run when something else is chosen. */
    final void changed() {
        moved.run();
        announceForAccessibility(spoken()); // Everything is only drawn, so the screen reader has to be told
        invalidate();
    }

    /** What the screen reader says. The name of the line only when it is another one than before. */
    String spoken() {
        String name = line == said ? null : lineName();
        said = line;
        return name == null ? chosen().name : name + ", " + chosen().name;
    }

    /** The name that is shown for the chosen line, or null if this style shows none. */
    String lineName() {
        return null;
    }

    /** The OK button. In a style with two steps it can open a list first. */
    void press() {
        if (!lines.isEmpty()) open.accept(chosen());
    }

    /** The Back button. False when the menu has nothing to go back to. */
    boolean back() {
        return false;
    }

    private float touchX, touchY;
    private boolean swiped;

    /** For phones: swipe to move, tap to open what is chosen. */
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX() - touchX, y = event.getY() - touchY;
        float step = getHeight() / 8f;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchX = event.getX();
                touchY = event.getY();
                swiped = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (Math.max(Math.abs(x), Math.abs(y)) < step) break;
                if (Math.abs(x) > Math.abs(y)) go(x < 0 ? 1 : -1, 0);
                else go(0, y < 0 ? 1 : -1);
                touchX = event.getX();
                touchY = event.getY();
                swiped = true;
                break;
            case MotionEvent.ACTION_UP:
                if (!swiped) performClick();
                break;
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        press();
        return true;
    }

    // ---- Drawing ----

    @Override
    protected final void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        boolean moving = animate(Math.min(0.1f, (now - lastFrame) / 1000f));
        lastFrame = now;

        float scale = getHeight() / 1080f;
        canvas.scale(scale, scale);
        drawMenu(canvas, width(), now);

        if (!running) return;
        // What only glows does not need every frame, which saves work for weak TVs
        if (moving) postInvalidateOnAnimation();
        else postInvalidateDelayed(33);
    }

    /** How wide the screen is when it is 1080 high. */
    final float width() {
        return getWidth() * 1080f / getHeight();
    }

    /** Moves everything a bit closer to what is chosen. Says whether something still moves. */
    boolean animate(float seconds) {
        linePosition = Motion.approach(linePosition, line, seconds);
        boolean moving = linePosition != line;
        for (int i = 0; i < place.length; i++) {
            placePosition[i] = Motion.approach(placePosition[i], place[i], seconds);
            moving |= placePosition[i] != place[i];
        }
        return moving;
    }

    /** True once a minute, when the clock has to change, and after coming back. */
    final boolean isNewMinute() {
        long now = System.currentTimeMillis() / 60000;
        if (now == minute) return false;
        minute = now;
        return true;
    }

    /** The time, written the way this TV does it. */
    final String clock() {
        if (isNewMinute()) clock = DateFormat.getTimeFormat(getContext()).format(new Date());
        return clock;
    }

    /** 1 for what is chosen, 0 for its neighbours, in between while moving. */
    static float close(int index, float position) {
        return Math.max(0, 1 - Math.abs(index - position));
    }

    static float mix(float from, float to, float amount) {
        return from + (to - from) * amount;
    }

    /** Only the shape, the colour comes when it is drawn. */
    final void loadIcon(int icon) {
        Bitmap picture = BitmapFactory.decodeResource(getResources(), icon);
        // The wide ones are settings pages, here without their small wrench
        if (picture.getWidth() > picture.getHeight()) picture = Bitmap.createBitmap(picture, 119, 52, 180, 180);
        Bitmap shape = picture.extractAlpha();
        shape.setHasMipMap(true);
        icons.put(icon, shape);
    }

    /** The settings pages and the store as flat icons, by the id from Apps. */
    final Map<String, Integer> loadPageIcons() {
        Map<String, Integer> pages = new HashMap<>();
        for (Object[] page : Apps.PAGES) pages.put((String) page[4], (Integer) page[1]);
        pages.put(Apps.STORE, R.drawable.line_store);
        for (int icon : pages.values()) loadIcon(icon);
        return pages;
    }

    /** The name of the column where an app is from, for a line under its name. */
    static String kindOf(List<Apps.Column> columns, Apps.Item item) {
        for (Apps.Column column : columns) {
            if (column.items.contains(item)) return column.name;
        }
        return "";
    }

    /** Cuts a name to the width, with the font and the size that text has now. */
    final String shorten(String name, float wide) {
        return TextUtils.ellipsize(name, text, wide, TextUtils.TruncateAt.END).toString();
    }

    final void drawInto(Canvas canvas, Bitmap picture, float left, float top, float right, float bottom) {
        box.set(left, top, right, bottom);
        canvas.drawBitmap(picture, null, box, paint);
    }

    /**
     * Fills a tile: a wide picture reaches from edge to edge, an icon is alone in the middle.
     *
     * @param back   its softColours for the shape of this tile
     * @param size   how big an icon is, compared to the height of the tile
     * @param middle how far down the middle of an icon is, from 0 to 1
     */
    final void drawPicture(Canvas canvas, Bitmap picture, Bitmap back, float left, float top, float right, float bottom,
                           float size, float middle) {
        float wide = right - left, high = bottom - top;
        boolean banner = isBanner(picture);
        float pictureWide = banner ? wide : high * size;
        float pictureHigh = pictureWide * picture.getHeight() / picture.getWidth();
        float x = (left + right) / 2, y = top + high * (banner ? 0.5f : middle) - pictureHigh / 2;
        fill(Color.WHITE);
        // A bit smaller, or else a light line is seen around it while it moves
        canvas.drawRect(left + 1, top + 1, right - 1, bottom - 1, paint);
        if (!banner) drawInto(canvas, back, left, top, right, bottom);
        drawInto(canvas, picture, x - pictureWide / 2, y, x + pictureWide / 2, y + pictureHigh);
        if (banner) drawInto(canvas, back, left, top, right, bottom);
    }

    /** x and y are the middle. */
    final void drawIcon(Canvas canvas, int icon, float x, float y, float size, int colour) {
        fill(colour);
        box.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2);
        canvas.drawBitmap(icons.get(icon), null, box, paint);
    }

    /**
     * The upper and the lower edge of a picture, so small that only soft colours are left.
     * They fill the tile above and below a wide picture, and all around an icon.
     */
    static Bitmap coloursOf(Bitmap picture) {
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

    static boolean isBanner(Bitmap picture) {
        return picture.getWidth() * 3 >= picture.getHeight() * 4;
    }

    /**
     * A wide picture is not as high as its tile. The colours of its edges fill the rest, and lie a bit over the picture,
     * so that nobody sees where it ends.
     *
     * @param shape how many times wider than high the tile is
     */
    static Bitmap softColours(Bitmap picture, float shape) {
        Bitmap colours = coloursOf(picture);
        if (!isBanner(picture)) return colours;
        Bitmap bitmap = Bitmap.createBitmap(32, 64, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        RectF half = new RectF();
        for (int i = 0; i < 2; i++) {
            Bitmap edge = Bitmap.createBitmap(colours, 0, i * (colours.getHeight() - 1), colours.getWidth(), 1);
            half.set(0, i * 32, 32, i * 32 + 32);
            canvas.drawBitmap(Bitmap.createScaledBitmap(edge, 32, 1, true), null, half, null);
        }
        float high = shape * picture.getHeight() / picture.getWidth(), end = (1 - high) / 2 + 0.02f, soft = end + high * 0.12f;
        cover(canvas, 32, 64, new LinearGradient(0, 0, 0, 64, new int[]{Color.BLACK, Color.BLACK, 0, 0, Color.BLACK, Color.BLACK},
                new float[]{0, end, soft, 1 - soft, 1 - end, 1}, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN);
        return bitmap;
    }

    static void cover(Canvas canvas, int width, int height, Shader colours, PorterDuff.Mode mode) {
        Paint paint = new Paint();
        paint.setShader(colours);
        if (mode != null) paint.setXfermode(new PorterDuffXfermode(mode));
        canvas.drawRect(0, 0, width, height, paint);
    }

    final void fill(int colour) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colour);
    }

    final void stroke(int colour, float thick) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(thick);
        paint.setColor(colour);
    }

    static int fade(int colour, float alpha) {
        return colour & 0xFFFFFF | (int) (255 * alpha) << 24;
    }
}
