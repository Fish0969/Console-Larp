package io.github.fish0969.consolelarp;

import java.util.Arrays;
import java.util.Random;

/**
 * The glass machine behind OrbMenu as a body in space: a ball with shells and blades around it, small balls on cables,
 * and the housing of the list. Everything is calculated here once, Wave draws it, and orb.vert moves it and says what it
 * is made of. Plain numbers without Android, so that the preview can draw it too.
 */
final class Orb {

    /** What the menu tells the one that draws, in another thread. */
    static volatile float depth, start = 1, position;
    static volatile int count;

    // Everything is measured from the middle of the screen, 1080 is its height. Down and to the viewer is more
    /** The big ball on the first page and beside the list: where it is and how big. */
    static final float[] BALL = {-385, 500, 218}, BALL_INSIDE = {-470, 385, 285};
    /** How far the small balls are from the middle of the big one, the most from one to the next, and all together. */
    static final float RING = 432, MOST_GAP = 132, ALL_HIGH = 730;
    /** How far away the viewer is. The same number is in orb.vert. */
    static final float AWAY = 2600;
    /** The small screen beside the list: its middle, half of its width and height, and how far it is turned. */
    static final float SCREEN_X = 690, SCREEN_Y = 372, SCREEN_WIDE = 208, SCREEN_HIGH = 118, SCREEN_TURN = 0.42f;
    static final int MOST_BALLS = 7;

    /** What a body is, orb.vert knows the same numbers. */
    private static final int WEB = 0, BALL_GLASS = 1, CORE = 2, SHELL = 3, BLADE = 4, TUNNEL = 5, HOOP = 6, SMALL = 7, HOSE = 8,
            PLATE = 9, BOX = 10, HALO = 11, CORD = 12;

    /** Eight numbers for every point: where it is, where its surface looks, what it is, and which one of them. */
    static final int NUMBERS = 8;
    float[] points = new float[NUMBERS * 24000];
    short[] corners = new short[3 * 40000];
    private int pointCount, cornerCount;

    /** A surface: u and v go from 0 to 1, and to gets the three numbers of the place. */
    private interface Surface {
        void at(double u, double v, double[] to);
    }

    Orb() {
        addWeb();
        add(HALO, 0, 40, 6, (u, v, to) -> round(to, u, 0.6 + 1.6 * v, 0));
        for (double[] ring : new double[][]{{RING / BALL[2], 0.006}, {1.74, 0.010}, {1.44, 0.012}}) {
            add(HOOP, ring[0] > 1.8 ? 1 : 0, 90, 5, (u, v, to) -> ring(to, u, v, ring[0], ring[1]));
        }
        add(HOOP, 0, 90, 5, (u, v, to) -> ring(to, u, v, 1.59, 0.11, 0.02));
        for (double angle : new double[]{-1.42, -3.02, 1.50}) addBlade(angle);
        addTunnel();
        add(CORE, 0, 32, 20, (u, v, to) -> ball(to, u, v, 0.88));
        add(BALL_GLASS, 0, 56, 34, (u, v, to) -> ball(to, u, v, 1));
        addShell(-2.55, -1.18, 0.98, 0.20);
        addShell(1.05, 2.62, 0.92, -0.16);
        for (int side = -1; side <= 1; side += 2) addClaw(side * 0.56);
        for (int i = 0; i < MOST_BALLS; i++) addSmall(i);
        addBox();
        addHousing();
        points = Arrays.copyOf(points, pointCount * NUMBERS);
        corners = Arrays.copyOf(corners, cornerCount);
    }

    // ---- For the menu ----

    /** Where the big ball is and how big, on the way from the first page to the list. */
    static float[] ball(float depth) {
        float soft = depth * depth * (3 - 2 * depth);
        float[] now = new float[3];
        for (int i = 0; i < 3; i++) now[i] = BALL[i] + (BALL_INSIDE[i] - BALL[i]) * soft;
        return now;
    }

    /** Everything gets smaller when the screen is not wide enough. @param half half of its width */
    static float fit(float half) {
        return Math.min(1, half / 925);
    }

    static float gap(int count) {
        return Math.min(MOST_GAP, ALL_HIGH / Math.max(1, count));
    }

    /** Where a small ball is, from the middle of the big one. */
    static float smallY(int index, int count) {
        return (index - (count - 1) / 2f) * gap(count);
    }

    static float smallX(float y) {
        return (float) Math.sqrt(RING * RING - y * y);
    }

    /** A corner of the picture on the small screen as it is seen, x and y are from -1 to 1. */
    static float[] corner(float x, float y) {
        double[] at = {x * SCREEN_WIDE, y * SCREEN_HIGH, 0};
        inBox(at);
        double near = 1 - at[2] / AWAY;
        return new float[]{(float) (at[0] / near), (float) (540 + (at[1] - 540) / near)};
    }

    // ---- The bodies ----

    /** Cells like in a honeycomb, but crooked, on the wall of a deep tunnel. */
    private void addWeb() {
        int around = 84, rows = 23;
        Random random = new Random(4);
        double[][][] at = new double[rows][around][];
        for (int row = 0; row < rows; row++) {
            for (int i = 0; i < around; i++) {
                double angle = 2 * Math.PI * (i + 0.60 * (random.nextDouble() - 0.5)) / around;
                // Up where a line goes up, down where it goes down: then the cells have six corners and not four
                double far = 70 * Math.pow(1.145, row + ((i + row) % 2 == 0 ? 0.17 : -0.17) + 0.42 * (random.nextDouble() - 0.5));
                at[row][i] = new double[]{far * Math.cos(angle), far * Math.sin(angle), far};
            }
        }
        for (int row = 0; row < rows; row++) {
            for (int i = 0; i < around; i++) {
                addLine(at[row][i], at[row][(i + 1) % around]);
                if (row + 1 < rows && (i + row) % 2 == 0) addLine(at[row][i], at[row + 1][i]);
            }
        }
    }

    private void addLine(double[] from, double[] to) {
        double x = to[0] - from[0], y = to[1] - from[1], long_ = Math.hypot(x, y), thick = 1.1 + from[2] * 0.0022;
        double sideX = -y / long_ * thick, sideY = x / long_ * thick;
        int first = pointCount;
        for (int i = 0; i < 4; i++) {
            double[] end = i < 2 ? from : to;
            int side = i % 2 * 2 - 1;
            // So far away that it is seen in this place
            double away = 1300 / end[2];
            point(new double[]{(end[0] + side * sideX) * away, (end[1] + side * sideY) * away, AWAY * (1 - away)}, 0, 0, 1, WEB, i % 2);
        }
        triangle(first, first + 1, first + 2);
        triangle(first + 1, first + 3, first + 2);
    }

    /** A long leaf of glass that stands out from the ball. */
    private void addBlade(double angle) {
        Surface leaf = (u, v, to) -> {
            double far = 1.06 + 1.08 * u, bend = 0.30 * u * u;
            // Wide in its first half, and round at the end
            double wide = 0.24 * Math.pow(Math.sin(Math.PI * Math.pow(0.16 + 0.84 * u, 0.72)), 0.62);
            double across = Math.cos(2 * Math.PI * v) * wide, thick = Math.sin(2 * Math.PI * v) * 0.055 * (1.1 - u);
            place(to, far, across + bend - 0.08, thick + 0.35 * u * u + across * 0.5, angle);
        };
        add(BLADE, 0, 26, 14, leaf);
        // A slot in it
        add(BLADE, 1, 28, 5, (u, v, to) -> {
            double turn = 2 * Math.PI * u, small = 2 * Math.PI * v, far = 0.66 + 0.17 * Math.cos(turn);
            double across = 0.062 * Math.sin(turn);
            place(to, 1.06 + 1.08 * far + 0.012 * Math.cos(small), across + 0.30 * far * far - 0.08, 0.35 * far * far + across * 0.5 + 0.012 * Math.sin(small), angle);
        });
    }

    /** Rings that lead into the ball, and three struts that hold them. */
    private void addTunnel() {
        for (int i = 0; i < 6; i++) {
            double size = 0.17 + 0.055 * i + (i % 2) * 0.03, deep = 0.80 - 0.23 * i, thick = i % 2 == 0 ? 0.030 : 0.014;
            add(TUNNEL, 0, 40, 6, (u, v, to) -> {
                ring(to, u, v, size, thick);
                to[2] += deep;
                lean(to);
            });
        }
        for (int i = 0; i < 3; i++) {
            double angle = 0.5 + i * 2 * Math.PI / 3;
            add(TUNNEL, 1, 14, 10, (u, v, to) -> {
                double far = 0.24 + 0.62 * u, wide = 0.10 + 0.05 * Math.cos(4 * Math.PI * u);
                place(to, far, Math.cos(2 * Math.PI * v) * wide, 0.52 - 0.95 * u + Math.sin(2 * Math.PI * v) * 0.05, angle);
                lean(to);
            });
        }
    }

    /** A thick piece of glass that lies around the ball, between two angles. */
    private void addShell(double from, double until, double high, double tilt) {
        add(SHELL, tilt > 0 ? 0 : 1, 34, 24, (u, v, to) -> {
            double angle = from + (until - from) * u;
            // Around the edge: over the outer side and back on the inner one
            double turn = 2 * Math.PI * v, across = Math.cos(turn), out = Math.sin(turn);
            double ends = Math.pow(Math.sin(Math.PI * Math.min(1, Math.max(0, 0.04 + 0.92 * u))), 0.28);
            double up = tilt + high * 0.62 * ends * Math.signum(across) * Math.pow(Math.abs(across), 0.7) + 0.10 * Math.sin(5 * u);
            double far = 1.12 + 0.055 * Math.signum(out) * Math.pow(Math.abs(out), 0.5) + 0.05 * Math.cos(Math.PI * (u - 0.5));
            to[0] = far * Math.cos(up) * Math.cos(angle);
            to[1] = far * Math.cos(up) * Math.sin(angle);
            to[2] = far * Math.sin(up);
        });
    }

    /** A round bulge with a ring at the right side of the ball. */
    private void addClaw(double angle) {
        add(SHELL, 2, 28, 14, (u, v, to) -> {
            ball(to, u, v, 1);
            place(to, 0.97 + 0.17 * to[2], 0.33 * to[0], 0.42 + 0.33 * to[1], angle);
        });
        add(SHELL, 2, 30, 6, (u, v, to) -> {
            ring(to, u, v, 0.20, 0.022);
            place(to, 1.11 + to[2], to[0], 0.42 + to[1], angle);
        });
    }

    /** A small ball in its clamp, with an eye inside and its cord. Its middle is 0, orb.vert knows where it belongs. */
    private void addSmall(int index) {
        add(SMALL, index, 24, 16, (u, v, to) -> ball(to, u, v, 1));
        for (double[] eye : new double[][]{{0.30, 0.045, 0.35}, {0.55, 0.02, -0.2}}) {
            add(SMALL, index, 22, 6, (u, v, to) -> {
                ring(to, u, v, eye[0], eye[1]);
                to[0] -= 0.10;
                to[1] += 0.18;
                to[2] += eye[2];
            });
        }
        for (int i = 0; i < 3; i++) {
            double from = -2.5 + i * 2.1, wide = i == 1 ? 1.0 : 0.62;
            add(SMALL, index, 12, 8, (u, v, to) -> {
                double angle = from + wide * u, turn = 2 * Math.PI * v;
                round(to, angle / (2 * Math.PI), 1.15 + 0.11 * Math.cos(turn), 0.30 * Math.sin(turn));
            });
        }
        // Only how far along it is, and where around it
        add(CORD, index, 40, 4, (u, v, to) -> {
            to[0] = u;
            to[1] = Math.cos(2 * Math.PI * v);
            to[2] = Math.sin(2 * Math.PI * v);
        });
    }

    /** The frame of the small screen: thick glass, one box inside the other. */
    private void addBox() {
        double[][] boxes = {{1.30, 1.42, 60, -190}, {1.20, 1.28, 90, -150}, {1.07, 1.10, 30, -90}};
        for (double[] box : boxes) {
            add(BOX, 0, 60, 6, (u, v, to) -> {
                frame(to, u, SCREEN_WIDE * box[0], SCREEN_HIGH * box[1]);
                to[2] = box[2] + (box[3] - box[2]) * v;
                double narrow = 1 - 0.10 * v;
                to[0] *= narrow;
                to[1] *= narrow;
                inBox(to);
            });
        }
        add(BOX, 1, 60, 3, (u, v, to) -> {
            double out = 1.04 + 0.16 * v;
            frame(to, u, SCREEN_WIDE * out, SCREEN_HIGH * (out + 0.06 * v));
            to[2] = 28 + 58 * v;
            inBox(to);
        });
        for (int i = 0; i < 2; i++) {
            double y = SCREEN_Y - 52 + i * 104;
            add(BOX, 0, 16, 10, (u, v, to) -> {
                to[0] = 405 + 110 * u;
                to[1] = y + (26 - 8 * Math.sin(Math.PI * u)) * Math.cos(2 * Math.PI * v);
                to[2] = -70 - 60 * u + 26 * Math.sin(2 * Math.PI * v);
            });
        }
    }

    /** The housing of the list, and the plate with the facts. The front lies where the menu writes. */
    private void addHousing() {
        addPlate(-30, 8, -372, 208, -344, 168, -170, 168, -150, 190, -150, 262, -172, 284, -344, 284, -372, 256);
        addPlate(-22, 8, 418, 250, 462, 206, 508, 206, 524, 224, 524, 440, 506, 462, 462, 462, 418, 418);
        addPlate(-14, 8, 6, 770, 226, 770, 226, 822, 194, 856, 40, 856, 6, 822);
        addPlate(0, 11, -206, 238, -206, 190, -142, 120, -112, 74, 168, 74, 204, 104, 352, 104, 440, 192, 440, 236, 462, 262,
                462, 770, 430, 810, -170, 810, -206, 774);
        addPlate(6, 9, -668, 592, -636, 562, -580, 562, -560, 582, -400, 582, -380, 562, -262, 562, -206, 618, -206, 838,
                -234, 866, -640, 866, -668, 838);
        // Cables above and below
        hose(4.5, 60, 84, -30, 170, 10, -120, 372, -46, -100, 432, 176, -30);
        hose(3.5, 120, 84, -30, 240, 30, -90, 372, 10, -80, 412, 160, -30);
        hose(4.5, 84, 850, -30, 84, 960, -60, -90, 950, -100, -150, 800, -40);
        hose(3.5, 130, 850, -30, 120, 1000, -80, -120, 990, -110, -190, 800, -40);
        hose(4, -330, 176, -40, -360, 90, -60, -190, 60, -80, -130, 130, -30);
        for (int i = 0; i < 2; i++) {
            double x = 92 + 44 * i;
            add(HOSE, 1, 14, 10, (u, v, to) -> {
                ball(to, u, v, 11);
                to[0] += x;
                to[1] += 832;
                to[2] += 6;
            });
        }
    }

    /** A cable along a curve with four points. */
    private void hose(double thick, double... at) {
        add(HOSE, 0, 34, 6, (u, v, to) -> {
            double r = 1 - u;
            for (int i = 0; i < 3; i++) to[i] = r * r * r * at[i] + 3 * r * r * u * at[i + 3] + 3 * r * u * u * at[i + 6] + u * u * u * at[i + 9];
            to[1] += thick * Math.cos(2 * Math.PI * v);
            to[0] += 0.7 * thick * Math.cos(2 * Math.PI * v);
            to[2] += thick * Math.sin(2 * Math.PI * v);
        });
    }

    /** A thick metal plate with sloping edges. The corners go around it like the hand of a clock. */
    private void addPlate(double front, double slope, double... shape) {
        int many = shape.length / 2;
        double[][][] rings = new double[3][many][];
        double middleX = 0, middleY = 0;
        for (int i = 0; i < many; i++) {
            double x = shape[2 * i], y = shape[2 * i + 1];
            int before = (i + many - 1) % many, after = (i + 1) % many;
            double[] a = unit(x - shape[2 * before], y - shape[2 * before + 1]), b = unit(shape[2 * after] - x, shape[2 * after + 1] - y);
            // The direction between both edges, longer in sharp corners
            double inX = -(a[1] + b[1]), inY = a[0] + b[0], longer = slope * 2 / Math.max(0.6, inX * inX + inY * inY);
            rings[0][i] = new double[]{x + inX * longer, y + inY * longer, front};
            rings[1][i] = new double[]{x, y, front - slope};
            rings[2][i] = new double[]{x, y, front - slope - 60};
            middleX += rings[0][i][0] / many;
            middleY += rings[0][i][1] / many;
        }
        for (int ring = 2; ring > 0; ring--) {
            for (int i = 0; i < many; i++) {
                double[] a = rings[ring][i], b = rings[ring][(i + 1) % many], c = rings[ring - 1][i], d = rings[ring - 1][(i + 1) % many];
                double[] along = unit(b[0] - a[0], b[1] - a[1]);
                // Out over the edge, and half to the viewer on the slope
                double flat = ring == 2 ? 1 : 0.707, forward = ring == 2 ? 0 : 0.707;
                int first = pointCount;
                for (double[] at : new double[][]{a, b, c, d}) point(at, along[1] * flat, -along[0] * flat, forward, PLATE, 1);
                triangle(first, first + 1, first + 2);
                triangle(first + 1, first + 3, first + 2);
            }
        }
        int first = pointCount;
        point(new double[]{middleX, middleY, front}, 0, 0, 1, PLATE, 0);
        for (double[] at : rings[0]) point(at, 0, 0, 1, PLATE, 0);
        for (int i = 0; i < many; i++) triangle(first, first + 1 + i, first + 1 + (i + 1) % many);
    }

    // ---- Shapes ----

    private static void ball(double[] to, double u, double v, double size) {
        double around = 2 * Math.PI * u, down = Math.PI * v;
        to[0] = size * Math.sin(down) * Math.cos(around);
        to[1] = size * Math.sin(down) * Math.sin(around);
        to[2] = size * Math.cos(down);
    }

    private static void ring(double[] to, double u, double v, double size, double thick) {
        ring(to, u, v, size, thick, thick);
    }

    private static void ring(double[] to, double u, double v, double size, double wide, double thick) {
        round(to, u, size + wide * Math.cos(2 * Math.PI * v), thick * Math.sin(2 * Math.PI * v));
    }

    private static void round(double[] to, double u, double far, double near) {
        to[0] = far * Math.cos(2 * Math.PI * u);
        to[1] = far * Math.sin(2 * Math.PI * u);
        to[2] = near;
    }

    /** Beside the ball in the direction of an angle: how far out, how far to its side, and how near. */
    private static void place(double[] to, double out, double side, double near, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        to[0] = out * c - side * s;
        to[1] = out * s + side * c;
        to[2] = near;
    }

    /** The tunnel looks a bit to the right. */
    private static void lean(double[] to) {
        double c = Math.cos(0.62), s = Math.sin(0.62), x = to[0] * c + to[2] * s;
        to[2] = to[2] * c - to[0] * s;
        to[0] = x;
    }

    /** Between a round shape and one with corners. */
    private static void frame(double[] to, double u, double wide, double high) {
        double c = Math.cos(2 * Math.PI * u), s = Math.sin(2 * Math.PI * u);
        double out = Math.pow(Math.pow(Math.abs(c), 7) + Math.pow(Math.abs(s), 7), -1 / 7.0);
        to[0] = wide * out * c;
        to[1] = high * out * s;
    }

    /** From the small screen into the room. */
    private static void inBox(double[] to) {
        double c = Math.cos(SCREEN_TURN), s = Math.sin(SCREEN_TURN), x = to[0] * c + to[2] * s;
        to[2] = to[2] * c - to[0] * s - 60;
        to[0] = x + SCREEN_X;
        to[1] += SCREEN_Y;
    }

    // ---- Points and corners ----

    private void add(int kind, double which, int along, int across, Surface surface) {
        double[] at = new double[3], a = new double[3], b = new double[3], c = new double[3], d = new double[3];
        double step = 1e-3;
        int first = pointCount;
        for (int j = 0; j <= across; j++) {
            for (int i = 0; i <= along; i++) {
                double u = i / (double) along, v = j / (double) across;
                surface.at(u, v, at);
                // Where the surface looks: across both of its directions. At the ends of a ball a bit beside them
                double inU = Math.min(1 - step, Math.max(step, u)), inV = Math.min(1 - 2 * step, Math.max(2 * step, v));
                surface.at(inU - step, inV, a);
                surface.at(inU + step, inV, b);
                surface.at(inU, inV - step, c);
                surface.at(inU, inV + step, d);
                for (int n = 0; n < 3; n++) {
                    b[n] -= a[n];
                    d[n] -= c[n];
                }
                double x = b[1] * d[2] - b[2] * d[1], y = b[2] * d[0] - b[0] * d[2], z = b[0] * d[1] - b[1] * d[0];
                double size = Math.max(1e-12, Math.sqrt(x * x + y * y + z * z));
                // What fades out needs to know how far it is
                point(at, x / size, y / size, z / size, kind, kind == HALO ? v : which);
            }
        }
        for (int j = 0; j < across; j++) {
            for (int i = 0; i < along; i++) {
                int corner = first + j * (along + 1) + i, below = corner + along + 1;
                triangle(corner, corner + 1, below);
                triangle(corner + 1, below + 1, below);
            }
        }
    }

    private void point(double[] at, double x, double y, double z, int kind, double which) {
        int i = NUMBERS * pointCount++;
        if (i + NUMBERS > points.length) points = Arrays.copyOf(points, points.length * 2);
        double[] all = {at[0], at[1], at[2], x, y, z, kind, which};
        for (int n = 0; n < NUMBERS; n++) points[i + n] = (float) all[n];
    }

    private void triangle(int a, int b, int c) {
        if (cornerCount + 3 > corners.length) corners = Arrays.copyOf(corners, corners.length * 2);
        corners[cornerCount++] = (short) a;
        corners[cornerCount++] = (short) b;
        corners[cornerCount++] = (short) c;
    }

    private static double[] unit(double x, double y) {
        double size = Math.hypot(x, y);
        return new double[]{x / size, y / size};
    }
}
