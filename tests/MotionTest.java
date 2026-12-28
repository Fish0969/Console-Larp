package io.github.fish0969.consolelarp;

/** Run it with: bash tests/run.sh */
public final class MotionTest {
    public static void main(String[] args) {
        check(Motion.rowY(0) == Motion.SELECTED_Y, "the chosen row is under the bar");
        check(Motion.rowY(-1) == Motion.ABOVE_Y, "the row before it is above the bar");
        check(Motion.ABOVE_Y < Motion.BAR_Y && Motion.BAR_Y < Motion.SELECTED_Y, "the bar is between them");

        // Nothing may jump while scrolling
        for (float d = -4; d < 4; d += 0.01f) {
            float step = Motion.rowY(d + 0.01f) - Motion.rowY(d);
            check(step > 0 && step < 6, "smooth at " + d);
        }

        float slow = Motion.approach(0, 1, 0.1f);
        float fast = 0;
        for (int i = 0; i < 10; i++) fast = Motion.approach(fast, 1, 0.01f);
        check(Math.abs(slow - fast) < 0.01f, "same speed at every frame rate");
        for (int i = 0; i < 100; i++) fast = Motion.approach(fast, 1, 0.016f);
        check(fast == 1, "it arrives");

        System.out.println("Motion: OK");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
