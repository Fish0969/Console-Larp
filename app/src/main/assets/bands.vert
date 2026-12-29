// One big ribbon of light, in one grid: x runs along it, y runs across its four parts, one after the other:
// the bright side, the deep blue side, and a wide soft veil next to each of them.
// Every speed has two decimals, so the movement repeats without a jump, see Wave.java.
attribute vec2 aGrid;
uniform float uTime;
// The precision has to be the same in both files, or weak graphics chips refuse them
uniform mediump vec2 uLayer;
varying float vAcross;
// How soft the end is: 0 for the bright side, 1 for the blue one, 2 for a veil
varying float vSoft;
varying vec3 vLight;

float sway(float speed, float shift) {
    return sin(uTime * speed + shift);
}

void main() {
    // It wanders between two places, in less than a minute: below at the right, and above in the middle
    float way = smoothstep(0.1, 0.9, 0.5 - 0.5 * sway(0.06, 5.7));
    // On its way it sways like a cloth under water. These are the numbers for how lively it is
    vec2 a = mix(vec2(270.0, 712.0), vec2(290.0, 745.0), way) + vec2(26.0 * sway(0.31, 0.0), 14.0 * sway(0.24, 2.0));
    vec2 b = mix(vec2(690.0, 672.0), vec2(455.0, 260.0), way) + vec2(46.0 * sway(0.26, 1.0), 40.0 * sway(0.35, 0.0));
    vec2 c = mix(vec2(1090.0, 500.0), vec2(800.0, -20.0), way) + vec2(44.0 * sway(0.29, 3.0), 52.0 * sway(0.22, 1.5));
    vec2 d = mix(vec2(1400.0, 150.0), vec2(1340.0, 200.0), way) + vec2(0.0, 60.0 * sway(0.27, 0.5));
    // A soft curve through these four points of a screen that is 1280 wide and 720 high, and its direction
    float s = aGrid.x, r = 1.0 - s;
    vec2 place = r * r * r * a + 3.0 * r * r * s * b + 3.0 * r * s * s * c + s * s * s * d;
    vec2 along = r * r * (b - a) + 2.0 * r * s * (c - b) + s * s * (d - c);
    vec2 across = normalize(vec2(-along.y, along.x));
    // A low wave runs along it
    place += across * 15.0 * sway(0.62, -s * 7.0);

    // Somewhere the ribbon turns over, and there it is thin. From below to above this place runs along all of it
    float over = (s - mix(-0.35, 0.93, way)) * 4.0;
    float turn = over / sqrt(1.0 + over * over);
    float wide = turn * smoothstep(-0.12, 0.62, s) * (1.0 + 0.22 * sway(0.53, -s * 5.0));

    float all = aGrid.y * 4.0;
    float part = min(3.0, floor(all));
    // From one edge to the other in 31 steps, small ones at both edges because they are sharp
    float edge = (all - part) * 32.0 / 31.0;
    vAcross = smoothstep(0.0, 1.0, edge);
    vSoft = 2.0;
    if (part < 0.5) {
        place += across * vAcross * wide * 92.0;
        vLight = vec3(0.010, 0.155, 0.180);
        vSoft = 0.0;
    } else if (part < 1.5) {
        place -= across * vAcross * wide * 78.0;
        vLight = vec3(0.0, 0.006, 0.120);
        vSoft = 1.0;
    } else if (part < 2.5) {
        place -= across * vAcross * wide * 260.0;
        vLight = vec3(0.0, 0.010, 0.040);
    } else {
        place += across * (92.0 + vAcross * 200.0) * wide;
        vLight = vec3(0.0, 0.014, 0.034);
    }
    // It comes out of the dark, and there is no light between one part and the next
    vLight *= smoothstep(0.0, 0.34, s) * (0.88 + 0.20 * sway(0.71, -s * 6.0));
    if (edge < 0.01 || edge > 0.99) vLight *= 0.0;
    gl_Position = vec4(place.x / 640.0 - 1.0, 1.0 - place.y / 360.0 + uLayer.x, 0.0, 1.0);
}
