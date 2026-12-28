package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.text.TextUtils;
import android.text.format.DateFormat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The first style: the columns form a bar from left to right, and the apps of the chosen
 * column run up and down through it.
 * The moving background is behind it, see Wave.
 */
final class CrossMenu extends Menu {

    // Looks: change these freely
    private static final float COLUMN_X = 566, COLUMN_GAP = 205;
    private static final float ICON_SIZE = 86, CHOSEN_ICON_SIZE = 128;
    private static final float PICTURE_HEIGHT = 60, CHOSEN_PICTURE_HEIGHT = 120;
    private static final float TEXT_X = 130, TEXT_SIZE = 36.6f, ABOUT_SIZE = 21.7f;

    private final Picture[] icons = new Picture[Icons.COLUMNS.length];
    private List<Apps.Column> columns = Collections.emptyList();

    private String clock = "";
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** Gives the glass of the icons the colour of the background. */
    private final ColorFilter tint;

    /** @param colour one of those in Sky */
    CrossMenu(Context context, Consumer<Apps.Item> open, Runnable moved, int colour) {
        super(context, open, moved);
        tint = colour == 0 ? null : new ColorMatrixColorFilter(Sky.glass(colour));
        pen.setStrokeCap(Paint.Cap.ROUND);
        for (int kind = 0; kind < icons.length; kind++) icons[kind] = Icons.column(context, kind);
    }

    @Override
    void setColumns(List<Apps.Column> loaded, String stayOn) {
        columns = loaded;
        List<List<Apps.Item>> lines = new ArrayList<>();
        int start = loaded.size() - 1;
        for (int i = 0; i < loaded.size(); i++) {
            lines.add(loaded.get(i).items);
            if (loaded.get(i).kind == Apps.VIDEO) start = i;
        }
        setLines(lines, start, stayOn);
    }

    @Override
    String lineName() {
        return columns.get(line).name;
    }

    @Override
    void go(int x, int y) {
        move(x, y);
    }

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        float breath = 0.5f + 0.5f * (float) Math.sin(now / 600.0);
        for (int i = 0; i < columns.size(); i++) drawColumn(canvas, width, i, breath);
        drawClock(canvas, width);
    }

    private void drawColumn(Canvas canvas, float width, int index, float breath) {
        Apps.Column current = columns.get(index);
        float x = COLUMN_X + (index - linePosition) * COLUMN_GAP;
        float close = close(index, linePosition);
        float visible = close * close; // so two columns are hardly seen at the same time

        if (close > 0) {
            for (int i = 0; i < current.items.size(); i++) {
                float distance = i - placePosition[index];
                float y = Motion.rowY(distance);
                if (y < -60 || y > 1140) continue;
                drawItem(canvas, width, current.items.get(i), x, y,
                        Math.max(0, 1 - Math.abs(distance)), visible, breath);
            }
        }

        icons[current.kind].draw(canvas, x, Motion.BAR_Y,
                mix(ICON_SIZE, CHOSEN_ICON_SIZE, close), mix(0.68f, 1, close), 0, tint);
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
                visible * mix(0.9f, 1, chosen), page ? 0 : chosen * mix(0.45f, 0.8f, breath), page ? tint : null);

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
        if (isNewMinute()) {
            Date date = new Date();
            String day = DateFormat.getBestDateTimePattern(Locale.getDefault(), "Md");
            clock = DateFormat.format(day, date) + "   " + DateFormat.getTimeFormat(getContext()).format(date);
        }
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(32);
        float left = width - 200 - text.measureText(clock);
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(white(0.07f));
        canvas.drawRoundRect(left, 75, width + 20, 131, 9, 9, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(2.5f);
        pen.setColor(white(0.45f));
        canvas.drawRoundRect(left, 75, width + 20, 131, 9, 9, pen);
        drawText(canvas, clock, width - 150, 113.5f, 1, 0);

        float x = width - 112, y = 103;
        Calendar time = Calendar.getInstance();
        float minutes = time.get(Calendar.MINUTE) / 60f;
        pen.setColor(Color.WHITE);
        canvas.drawCircle(x, y, 15, pen);
        drawHand(canvas, x, y, 10, minutes);
        drawHand(canvas, x, y, 6.5f, (time.get(Calendar.HOUR) + minutes) / 12);
    }

    private void drawHand(Canvas canvas, float x, float y, float length, float turn) {
        double angle = turn * 2 * Math.PI;
        canvas.drawLine(x, y, x + length * (float) Math.sin(angle), y - length * (float) Math.cos(angle), pen);
    }

    private static int white(float alpha) {
        return Color.argb((int) (255 * Math.max(0, Math.min(1, alpha))), 255, 255, 255);
    }
}
