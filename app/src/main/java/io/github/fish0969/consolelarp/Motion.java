package io.github.fish0969.consolelarp;

import java.util.List;

/** The movement of the menu as plain numbers, so it can be tested without a device. */
final class Motion {

    // Heights on a screen that is 1080 high
    static final float BAR_Y = 296, SELECTED_Y = 514, BELOW_Y = 687, ABOVE_Y = 127, ROW_GAP = 80;

    /**
     * Where a row is drawn. The chosen one is under the bar of columns, the ones before it
     * are above the bar, and a row that is just changing slides across.
     *
     * @param distance row minus chosen row, in between while moving
     */
    static float rowY(float distance) {
        if (distance >= 1) return BELOW_Y + (distance - 1) * ROW_GAP;
        if (distance >= 0) return SELECTED_Y + distance * (BELOW_Y - SELECTED_Y);
        if (distance <= -1) return ABOVE_Y + (distance + 1) * ROW_GAP;
        return SELECTED_Y + distance * (SELECTED_Y - ABOVE_Y);
    }

    /** Moves a value towards its target, equally fast at every frame rate. */
    static float approach(float value, float target, float seconds) {
        float next = target + (value - target) * (float) Math.exp(-14 * seconds);
        return Math.abs(next - target) < 0.002f ? target : next;
    }

    /** Which tile is the first on the screen, so that the chosen one is seen. It moves only when it has to. */
    static int firstSeen(int first, int chosen, int seen) {
        return Math.max(chosen - Math.max(1, seen) + 1, Math.min(first, chosen));
    }

    /**
     * The tile to the left or right of another one, or above or below it. -1 when there is none.
     *
     * @param boxes left, top, right and bottom of every tile
     */
    static int next(List<float[]> boxes, float[] from, int x, int y) {
        int start = x != 0 ? 0 : 1, other = 1 - start;
        int next = -1;
        float least = Float.MAX_VALUE;
        for (int i = 0; i < boxes.size(); i++) {
            float[] to = boxes.get(i);
            float gap = x + y > 0 ? to[start] - from[start + 2] : from[start] - to[start + 2];
            float aside = Math.abs(to[other] + to[other + 2] - from[other] - from[other + 2]);
            // Up and down stay in the same stack
            if (gap < 0 || y != 0 && aside > 1) continue;
            // The nearest stack counts most, then the nearest height
            if (gap * 10 + aside < least) {
                least = gap * 10 + aside;
                next = i;
            }
        }
        return next;
    }

    /**
     * Where a wallpaper lies so that it always covers the whole screen. The program on the computer does the same.
     *
     * @param height from -100 to 100: which part of it is seen, 100 is its upper end. Then it is a bit bigger, or else there is nothing to move
     * @return left, top, width and height
     */
    static float[] cover(float pictureWide, float pictureHigh, float wide, float high, int height) {
        float move = Math.max(-1, Math.min(1, height / 100f));
        float size = Math.max(wide / pictureWide, high / pictureHigh) * (1 + 0.4f * Math.abs(move));
        float w = pictureWide * size, h = pictureHigh * size;
        return new float[]{(wide - w) / 2, (high - h) * (1 - move) / 2, w, h};
    }

    private Motion() {
    }
}
