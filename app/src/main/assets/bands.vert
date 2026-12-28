// Four wide bands of light, in one grid: x runs along a band, y runs across them, one after the other.
// Every speed has two decimals, so the movement repeats without a jump, see Wave.java.
attribute vec2 aGrid;
uniform float uTime;
// The precision has to be the same in both files, or weak graphics chips refuse them
uniform mediump vec2 uLayer;
varying float vAcross;
varying float vLight;

// A soft curve through four points of a screen that is 1280 wide and 720 high
vec2 curve(float s, vec2 a, vec2 b, vec2 c, vec2 d) {
    float r = 1.0 - s;
    return r * r * r * a + 3.0 * r * r * s * b + 3.0 * r * s * s * c + s * s * s * d;
}

float sway(float speed, float shift) {
    return sin(uTime * speed + shift);
}

void main() {
    float s = aGrid.x, all = aGrid.y * 4.0;
    float band = min(3.0, floor(all));
    // From one edge to the other in 31 steps, the first ones are small because that edge is sharp
    float step = (all - band) * 32.0 / 31.0;
    vAcross = step * step;
    vec2 place, across;
    if (band < 0.5) {
        place = curve(s, vec2(1170.0 + 30.0 * sway(0.11, 0.0), -30.0), vec2(1130.0, 260.0 + 40.0 * sway(0.17, 1.0)),
                vec2(820.0 + 50.0 * sway(0.13, 2.0), 380.0), vec2(560.0 + 60.0 * sway(0.09, 0.5), 760.0));
        across = vec2(-1.0, -0.25) * mix(190.0, 120.0, s) * (1.0 + 0.25 * sway(0.15, s * 5.0));
        vLight = 0.42;
    } else if (band < 1.5) {
        place = curve(s, vec2(1010.0 + 50.0 * sway(0.08, 3.0), -30.0), vec2(960.0, 330.0 + 50.0 * sway(0.12, 0.0)),
                vec2(1010.0 + 40.0 * sway(0.10, 4.0), 430.0), vec2(780.0 + 50.0 * sway(0.14, 1.5), 760.0));
        across = vec2(1.0, 0.30) * mix(90.0, 260.0, s) * (1.0 + 0.20 * sway(0.13, s * 4.0));
        vLight = 0.32;
    } else if (band < 2.5) {
        place = curve(s, vec2(-30.0, 330.0 + 14.0 * sway(0.16, 0.0)), vec2(160.0, 352.0 + 16.0 * sway(0.12, 2.0)),
                vec2(420.0, 300.0), vec2(1010.0, 40.0 + 40.0 * sway(0.09, 1.0)));
        across = vec2(0.1, -1.0) * mix(150.0, 60.0, s);
        vLight = 0.26 * (1.0 - s * s);
    } else {
        place = curve(s, vec2(1310.0, 470.0 + 30.0 * sway(0.11, 2.0)), vec2(1240.0, 600.0),
                vec2(1180.0 + 20.0 * sway(0.15, 0.0), 700.0), vec2(1130.0, 780.0));
        across = vec2(1.0, 0.4) * 60.0;
        vLight = 0.28;
    }
    // Dark at both edges, or else there would be light between one band and the next
    if (step < 0.01 || step > 0.99) vLight = 0.0;
    place += across * vAcross;
    gl_Position = vec4(place.x / 640.0 - 1.0, 1.0 - place.y / 360.0 + uLayer.x, 0.0, 1.0);
}
