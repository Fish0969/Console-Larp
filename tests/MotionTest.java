package io.github.fish0969.consolelarp;

import java.util.Arrays;
import java.util.List;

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

        check(Motion.firstSeen(0, 3, 4) == 0, "the tiles stay while the chosen one is seen");
        check(Motion.firstSeen(0, 4, 4) == 1, "they move when it would leave on the right");
        check(Motion.firstSeen(3, 4, 4) == 3 && Motion.firstSeen(3, 2, 4) == 2, "and on the left");
        check(Motion.firstSeen(0, 2, 0) == 2, "a very narrow screen shows the chosen one");

        // Two small tiles on top of each other, a big one, and one more at the top right
        List<float[]> tiles = Arrays.asList(new float[]{0, 0, 200, 200}, new float[]{0, 206, 200, 406},
                new float[]{206, 0, 800, 406}, new float[]{806, 0, 1000, 200});
        int[][] steps = {{0, 1, 0, 2}, {1, 1, 0, 2}, {2, 1, 0, 3}, {3, 1, 0, -1}, {3, -1, 0, 2}, {2, -1, 0, 0},
                {0, -1, 0, -1}, {0, 0, 1, 1}, {1, 0, -1, 0}, {1, 0, 1, -1}, {2, 0, 1, -1}};
        for (int[] step : steps) {
            check(Motion.next(tiles, tiles.get(step[0]), step[1], step[2]) == step[3], "step " + Arrays.toString(step));
        }
        check(Motion.next(tiles, new float[]{0, 206, 0, 406}, 1, 0) == 1, "a new page starts at the same height");

        // A wallpaper of any shape leaves no gap, wherever it is moved
        for (float[] picture : new float[][]{{1920, 1080}, {3840, 2160}, {1000, 1000}, {1080, 1920}, {3440, 1440}}) {
            for (int height = -100; height <= 100; height += 5) {
                float[] place = Motion.cover(picture[0], picture[1], 1920, 1080, height);
                check(place[0] < 0.01f && place[1] < 0.01f && place[0] + place[2] > 1919.9f && place[1] + place[3] > 1079.9f, "no gap at " + height);
                check(Math.abs(place[2] / place[3] - picture[0] / picture[1]) < 0.001f, "it keeps its shape");
            }
        }
        check(Motion.cover(1920, 1080, 1920, 1080, 0)[2] == 1920, "in the middle it is not made bigger");
        check(Math.abs(Motion.cover(1920, 1080, 1920, 1080, 100)[1]) < 0.01f, "100 shows its upper end");

        System.out.println("Motion: OK");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
