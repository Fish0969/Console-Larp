package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextPaint;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import java.util.Collections;
import java.util.List;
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

    final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);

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
        line = loaded.get(start).isEmpty() ? loaded.size() - 1 : start;
        for (int i = 0; i < loaded.size(); i++) {
            for (int j = 0; j < loaded.get(i).size(); j++) {
                if (!loaded.get(i).get(j).id.equals(stayOn)) continue;
                line = i;
                place[i] = j;
                placePosition[i] = j;
            }
        }
        linePosition = line;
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

    private Apps.Item chosen() {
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
                if (event.getRepeatCount() == 0) openChosen();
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
        moved.run();
        invalidate();
    }

    private void openChosen() {
        if (!lines.isEmpty()) open.accept(chosen());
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
        openChosen();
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

    /** 1 for what is chosen, 0 for its neighbours, in between while moving. */
    static float close(int index, float position) {
        return Math.max(0, 1 - Math.abs(index - position));
    }

    static float mix(float from, float to, float amount) {
        return from + (to - from) * amount;
    }
}
