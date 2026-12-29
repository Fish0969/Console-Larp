package io.github.fish0969.consolelarp;

/** The colours of the moving background as plain numbers. Change them freely. */
final class Sky {

    // Three colours from left to right, in four rows from the bottom to the top. 0 is dark and 1 is bright
    private static final float[] SILK = {
            0.055f, 0.040f, 0.169f, 0.249f, 0.269f, 0.470f, 0.171f, 0.315f, 0.552f,
            0.009f, -0.027f, 0.244f, 0.033f, 0.024f, 0.286f, 0.091f, 0.412f, 0.456f,
            0.142f, 0.272f, 0.464f, 0.088f, 0.409f, 0.513f, 0.078f, 0.372f, 0.459f,
            0.180f, 0.375f, 0.463f, 0.508f, 0.779f, 0.828f, 0.099f, 0.450f, 0.500f};
    private static final float[] BANDS = {
            0.008f, 0.176f, 0.592f, 0.006f, 0.142f, 0.500f, 0.006f, 0.128f, 0.488f,
            0.010f, 0.196f, 0.612f, 0.008f, 0.160f, 0.530f, 0.008f, 0.140f, 0.504f,
            0.016f, 0.226f, 0.640f, 0.014f, 0.198f, 0.586f, 0.014f, 0.166f, 0.540f,
            0.036f, 0.266f, 0.690f, 0.036f, 0.252f, 0.650f, 0.036f, 0.214f, 0.590f};

    /** The green cave, dark around the ball. */
    private static final float[] CAVE = {
            0.050f, 0.185f, 0.012f, -0.030f, -0.060f, -0.010f, 0.050f, 0.185f, 0.012f,
            0.040f, 0.150f, 0.008f, -0.046f, -0.130f, -0.012f, 0.040f, 0.150f, 0.008f,
            0.034f, 0.130f, 0.006f, -0.046f, -0.130f, -0.012f, 0.034f, 0.130f, 0.006f,
            0.040f, 0.155f, 0.008f, -0.020f, -0.040f, -0.006f, 0.040f, 0.155f, 0.008f};

    /** The folds, black or white: one colour for the whole sky, then the bright edge of a fold, its middle, and what it ends in. */
    private static final float[][] FOLDS = {
            {0.002f, 0.030f, 0.004f, 0.400f, 0.660f, 0.080f, 0.050f, 0.360f, 0.050f, 0.000f, 0.045f, 0.006f},
            {0.955f, 0.968f, 0.962f, 0.500f, 0.840f, 0.500f, 0.830f, 0.940f, 0.830f, 0.965f, 0.980f, 0.970f}};

    /** What lies on the sky: the silk, the wide ribbon of light, the glass machine in its cave, or the folds. */
    static final int ON_SILK = 0, ON_BANDS = 1, ON_ORB = 2, ON_FOLDS = 3;

    /** What there is to choose from: how far the first colour is turned in degrees, how strong it is, and how bright. */
    private static final float[][] COLOURS = {
            {0, 1, 1}, // as measured
            {0, 0.05f, 1.30f}, // silver
            {-151, 1.30f, 1.25f}, // gold
            {-121, 1.25f, 1.20f}, // lime
            {126, 0.90f, 1.35f}, // pink
            {-95, 1.25f, 1.00f}, // green
            {64, 1.00f, 1.15f}, // lavender
            {-37, 1.10f, 1.25f}, // turquoise
            {12, 1.35f, 1.05f}, // blue
            {81, 1.15f, 1.10f}, // violet
            {-172, 1.35f, 1.30f}, // orange
            {-172, 0.75f, 0.80f}, // brown
            {154, 1.35f, 1.05f}, // red
    };

    static final int COUNT = COLOURS.length;

    /** @param look what lies on it, @param colour only the silk and the folds have more than one. Those of the folds are at the end */
    static float[] of(int look, int colour) {
        if (look == ON_BANDS) return BANDS;
        if (look == ON_ORB) return CAVE;
        if (look == ON_FOLDS) {
            float[] all = new float[SILK.length + 9];
            for (int i = 0; i < all.length; i++) all[i] = FOLDS[colour][i < SILK.length ? i % 3 : i - SILK.length + 3];
            return all;
        }
        float[] turn = turn(colour, COLOURS[colour][2]);
        float[] sky = new float[SILK.length];
        for (int i = 0; i < sky.length; i++) {
            int first = i - i % 3, row = i % 3 * 3;
            sky[i] = turn[row] * SILK[first] + turn[row + 1] * SILK[first + 1] + turn[row + 2] * SILK[first + 2];
        }
        return sky;
    }

    /** The same change for the glass of the icons, in the order of a ColorMatrix. */
    static float[] glass(int colour) {
        float[] turn = turn(colour, 1);
        return new float[]{turn[0], turn[1], turn[2], 0, 0, turn[3], turn[4], turn[5], 0, 0, turn[6], turn[7], turn[8], 0, 0, 0, 0, 0, 1, 0};
    }

    /** Turns a colour around grey, so that it stays about as bright: three rows for red, green and blue. */
    private static float[] turn(int colour, float light) {
        double angle = Math.toRadians(COLOURS[colour][0]);
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle), strong = COLOURS[colour][1];
        float[] grey = {0.213f, 0.715f, 0.072f};
        float[] turn = {
                0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f,
                0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f,
                0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f};
        for (int i = 0; i < 9; i++) turn[i] = light * (grey[i % 3] * (1 - strong) + turn[i] * strong);
        return turn;
    }

    private Sky() {
    }
}
