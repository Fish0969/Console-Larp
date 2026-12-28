package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The first style: the columns form a bar from left to right, and the apps of the chosen
 * column run up and down through it. Everything is drawn on a screen that is 1080 high.
 * The moving background is behind it, see Wave.
 */
final class CrossMenu extends View {

    // Looks: change these freely
    private static final float COLUMN_X = 566, COLUMN_GAP = 205;
    private static final float ICON_SIZE = 86, CHOSEN_ICON_SIZE = 128;
    private static final float PICTURE_HEIGHT = 60, CHOSEN_PICTURE_HEIGHT = 120;
    private static final float TEXT_X = 130, TEXT_SIZE = 36.6f, ABOUT_SIZE = 21.7f;

    private final Consumer<Apps.Item> open;
    private final Runnable moved;
    private final Picture[] icons = new Picture[Icons.COLUMNS.length];
    private List<Apps.Column> columns = Collections.emptyList();

    // What is chosen, and where the drawing is on its way there
    private int column;
    private int[] row = {};
    private float columnPosition;
    private float[] rowPosition = {};

    private boolean running;
    private long lastFrame;
    private String clock = "";
    private long clockMinute = -1;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    /** @param moved runs when something else is chosen with the remote control */
    CrossMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context);
        this.open = open;
        setFocusable(true);
        setFocusableInTouchMode(true);
        this.moved = moved;
        // Letters that are not in this font come from the font of the device
        text.setTypeface(Typeface.createFromAsset(context.getAssets(), "menu.ttf"));
        line.setStrokeCap(Paint.Cap.ROUND);
        for (int kind = 0; kind < icons.length; kind++) icons[kind] = Icons.column(context, kind);
    }

    void setColumns(List<Apps.Column> loaded) {
        int oldKind = columns.isEmpty() ? Apps.VIDEO : columns.get(column).kind;
        String oldItem = columns.isEmpty() ? null : chosen().name;

        columns = loaded;
        row = new int[loaded.size()];
        rowPosition = new float[loaded.size()];
        column = loaded.size() - 1;
        for (int i = 0; i < loaded.size(); i++) {
            if (loaded.get(i).kind == oldKind) column = i;
        }
        // Stay on the same app after coming back
        List<Apps.Item> items = loaded.get(column).items;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).name.equals(oldItem)) row[column] = i;
        }
        rowPosition[column] = row[column];
        columnPosition = column;
        invalidate();
    }

    void setRunning(boolean running) {
        this.running = running;
        lastFrame = SystemClock.uptimeMillis();
        invalidate();
    }

    private Apps.Item chosen() {
        return columns.get(column).items.get(row[column]);
    }

    // ---- Remote control and touch ----

    @Override
    public boolean onKeyDown(int key, KeyEvent event) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT: return move(-1, 0);
            case KeyEvent.KEYCODE_DPAD_RIGHT: return move(1, 0);
            case KeyEvent.KEYCODE_DPAD_UP: return move(0, -1);
            case KeyEvent.KEYCODE_DPAD_DOWN: return move(0, 1);
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                // A held button repeats, but the app should start only once
                if (event.getRepeatCount() == 0) openChosen();
                return true;
            default: return super.onKeyDown(key, event);
        }
    }

    private boolean move(int x, int y) {
        if (columns.isEmpty()) return true;
        int newColumn = clamp(column + x, columns.size());
        int newRow = clamp(row[newColumn] + y, columns.get(newColumn).items.size());
        if (newColumn != column || newRow != row[newColumn]) {
            column = newColumn;
            row[newColumn] = newRow;
            moved.run();
            invalidate();
        }
        return true;
    }

    private static int clamp(int value, int size) {
        return Math.max(0, Math.min(size - 1, value));
    }

    private void openChosen() {
        if (columns.isEmpty()) return;
        open.accept(chosen());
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
                if (Math.abs(x) > Math.abs(y)) move(x < 0 ? 1 : -1, 0);
                else move(0, y < 0 ? 1 : -1);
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
        openChosen();
        return true;
    }

    // ---- Drawing ----

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        boolean moving = animate(Math.min(0.1f, (now - lastFrame) / 1000f));
        lastFrame = now;

        float scale = getHeight() / 1080f;
        float width = getWidth() / scale;
        canvas.scale(scale, scale);

        float breath = 0.5f + 0.5f * (float) Math.sin(now / 600.0);
        for (int i = 0; i < columns.size(); i++) drawColumn(canvas, width, i, breath);
        drawClock(canvas, width);

        if (!running) return;
        // The slow breathing does not need every frame, which saves work for weak TVs
        if (moving) postInvalidateOnAnimation();
        else postInvalidateDelayed(33);
    }

    /** Moves everything a bit closer to what is chosen. Says whether something still moves. */
    private boolean animate(float seconds) {
        columnPosition = Motion.approach(columnPosition, column, seconds);
        boolean moving = columnPosition != column;
        for (int i = 0; i < row.length; i++) {
            rowPosition[i] = Motion.approach(rowPosition[i], row[i], seconds);
            moving |= rowPosition[i] != row[i];
        }
        return moving;
    }

    private void drawColumn(Canvas canvas, float width, int index, float breath) {
        Apps.Column current = columns.get(index);
        float x = COLUMN_X + (index - columnPosition) * COLUMN_GAP;
        // 1 for the chosen column, 0 for its neighbours, in between while moving
        float close = Math.max(0, 1 - Math.abs(index - columnPosition));
        float visible = close * close; // so two columns are hardly seen at the same time

        if (close > 0) {
            for (int i = 0; i < current.items.size(); i++) {
                float distance = i - rowPosition[index];
                float y = Motion.rowY(distance);
                if (y < -60 || y > 1140) continue;
                drawItem(canvas, width, current.items.get(i), x, y,
                        Math.max(0, 1 - Math.abs(distance)), visible, breath);
            }
        }

        icons[current.kind].draw(canvas, x, Motion.BAR_Y,
                mix(ICON_SIZE, CHOSEN_ICON_SIZE, close), mix(0.68f, 1, close), 0);
        if (close > 0) {
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(24.6f);
            drawText(canvas, current.name, x, Motion.BAR_Y + 82, visible, 0);
        }
    }

    private void drawItem(Canvas canvas, float width, Apps.Item item,
                          float x, float y, float chosen, float visible, float breath) {
        // Settings pages have a line under the name, and their glass does not shine
        boolean page = item.about != null;
        item.picture.draw(canvas, x, y, mix(PICTURE_HEIGHT, CHOSEN_PICTURE_HEIGHT, chosen),
                visible * mix(0.9f, 1, chosen), page ? 0 : chosen * mix(0.45f, 0.8f, breath));

        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(TEXT_SIZE);
        float textX = x + TEXT_X;
        CharSequence name = TextUtils.ellipsize(item.name, text, width - textX - 90, TextUtils.TruncateAt.END);
        // Makes room for the line under it
        float up = page ? 5 * chosen : 0;
        drawText(canvas, name.toString(), textX, y + TEXT_SIZE * 0.35f - up,
                visible * mix(0.48f, 1, chosen), chosen * mix(0.6f, 1, breath));
        if (!page || chosen == 0) return;
        text.setTextSize(ABOUT_SIZE);
        drawText(canvas, item.about, textX, y + 38, visible * chosen * chosen, 0);
    }

    /** White text with a soft shadow, and with light around it when glow is more than 0. */
    private void drawText(Canvas canvas, String what, float x, float y, float alpha, float glow) {
        text.setColor(white(alpha));
        text.setShadowLayer(5, 0, 2, 0xA0100828);
        canvas.drawText(what, x, y, text);
        if (glow == 0) return;
        text.setShadowLayer(10, 0, 0, white(glow));
        canvas.drawText(what, x, y, text);
    }

    /** A thin glass bar that comes in from the right edge, with the date, the time and a small clock. */
    private void drawClock(Canvas canvas, float width) {
        long minute = System.currentTimeMillis() / 60000;
        if (minute != clockMinute) {
            clockMinute = minute;
            Date date = new Date();
            String day = DateFormat.getBestDateTimePattern(Locale.getDefault(), "Md");
            clock = DateFormat.format(day, date) + "   " + DateFormat.getTimeFormat(getContext()).format(date);
        }
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(32);
        float left = width - 200 - text.measureText(clock);
        line.setStyle(Paint.Style.FILL);
        line.setColor(white(0.07f));
        canvas.drawRoundRect(left, 75, width + 20, 131, 9, 9, line);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f);
        line.setColor(white(0.45f));
        canvas.drawRoundRect(left, 75, width + 20, 131, 9, 9, line);
        drawText(canvas, clock, width - 150, 113.5f, 1, 0);

        float x = width - 112, y = 103;
        Calendar time = Calendar.getInstance();
        float minutes = time.get(Calendar.MINUTE) / 60f;
        line.setColor(Color.WHITE);
        canvas.drawCircle(x, y, 15, line);
        drawHand(canvas, x, y, 10, minutes);
        drawHand(canvas, x, y, 6.5f, (time.get(Calendar.HOUR) + minutes) / 12);
    }

    private void drawHand(Canvas canvas, float x, float y, float length, float turn) {
        double angle = turn * 2 * Math.PI;
        canvas.drawLine(x, y, x + length * (float) Math.sin(angle), y - length * (float) Math.cos(angle), line);
    }

    private static int white(float alpha) {
        return Color.argb((int) (255 * Math.max(0, Math.min(1, alpha))), 255, 255, 255);
    }

    private static float mix(float from, float to, float amount) {
        return from + (to - from) * amount;
    }
}
