package io.github.fish0969.consolelarp;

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

    private Motion() {
    }
}
