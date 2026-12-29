// Eight wide folds like cut paper, in one grid: x runs along a fold, y runs across all of them, one after the other.
// A fold is bright at its first edge, gets darker to the other one, and covers the ones before it.
// Every speed has two decimals, so the movement repeats without a jump, see Wave.java.
attribute vec2 aGrid;
uniform float uTime;
// The precision has to be the same in both files, or weak graphics chips refuse them
uniform mediump vec2 uLayer;
varying float vAcross;
varying float vLight;
varying float vThere;

float sway(float speed, float shift) {
    return sin(uTime * speed + shift);
}

void main() {
    float part = min(7.0, floor(aGrid.y * 8.0));
    float edge = min(1.0, (aGrid.y * 8.0 - part) * 16.0 / 15.0);
    // Four points of a soft curve on a screen that is 1280 wide and 720 high, how wide the fold is, and how bright
    vec2 a, b, c, d;
    float wide, light;
    if (part < 0.5) {
        a = vec2(-60.0, 300.0); b = vec2(300.0, 60.0); c = vec2(760.0, 330.0); d = vec2(1360.0, 470.0);
        wide = 330.0; light = 0.13;
    } else if (part < 1.5) {
        a = vec2(520.0, 90.0); b = vec2(740.0, -50.0); c = vec2(1040.0, 60.0); d = vec2(1360.0, 290.0);
        wide = 190.0; light = 0.34;
    } else if (part < 2.5) {
        a = vec2(700.0, 190.0); b = vec2(900.0, 90.0); c = vec2(1130.0, 180.0); d = vec2(1360.0, 440.0);
        wide = 170.0; light = 0.24;
    } else if (part < 3.5) {
        a = vec2(230.0, 560.0); b = vec2(560.0, 300.0); c = vec2(960.0, 420.0); d = vec2(1010.0, 800.0);
        wide = 170.0; light = 0.95;
    } else if (part < 4.5) {
        a = vec2(330.0, 690.0); b = vec2(620.0, 430.0); c = vec2(840.0, 540.0); d = vec2(850.0, 810.0);
        wide = 150.0; light = 0.72;
    } else if (part < 5.5) {
        a = vec2(-30.0, 130.0); b = vec2(-30.0, 420.0); c = vec2(60.0, 650.0); d = vec2(400.0, 830.0);
        wide = -170.0; light = 1.0;
    } else if (part < 6.5) {
        a = vec2(-50.0, 400.0); b = vec2(-20.0, 570.0); c = vec2(60.0, 700.0); d = vec2(240.0, 820.0);
        wide = -130.0; light = 0.70;
    } else {
        a = vec2(980.0, 820.0); b = vec2(1080.0, 610.0); c = vec2(1210.0, 560.0); d = vec2(1350.0, 600.0);
        wide = 170.0; light = 0.50;
    }
    // Slowly, and every fold in its own time. The numbers before sway say how far
    float own = part * 1.9;
    a += vec2(18.0 * sway(0.17, own), 22.0 * sway(0.13, own + 1.0));
    b += vec2(34.0 * sway(0.14, own + 2.0), 38.0 * sway(0.19, own));
    c += vec2(38.0 * sway(0.16, own + 3.0), 36.0 * sway(0.12, own + 4.0));
    d += vec2(22.0 * sway(0.11, own + 1.0), 26.0 * sway(0.18, own + 5.0));

    float s = aGrid.x, r = 1.0 - s;
    vec2 place = r * r * r * a + 3.0 * r * r * s * b + 3.0 * r * s * s * c + s * s * s * d;
    vec2 along = r * r * (b - a) + 2.0 * r * s * (c - b) + s * s * (d - c);
    vec2 across = normalize(vec2(-along.y, along.x));
    vAcross = smoothstep(0.0, 1.0, edge);
    place += across * vAcross * wide * (0.62 + 0.38 * sin(s * 3.1416));
    // A light wanders along it, and both ends are darker
    vLight = light * smoothstep(-0.05, 0.4, s) * smoothstep(1.1, 0.7, s) * (0.86 + 0.14 * sway(0.41, own - s * 5.0));
    // Nothing between one fold and the next, and no cut where a fold begins
    vThere = step(0.01, edge) * step(edge, 0.99) * smoothstep(0.0, 0.3, s);
    gl_Position = vec4(place.x / 640.0 - 1.0, 1.0 - place.y / 360.0 + uLayer.x, 0.0, 1.0);
}
