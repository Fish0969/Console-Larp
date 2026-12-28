// The silk, in one grid: x runs along the wave, y runs across it.
// The first three quarters of y are a bundle of threads, which is one sheet with many folds.
// The rest is a wide veil that hangs from the bundle.
// Every speed has two decimals, so the movement repeats without a jump, see Wave.java.
attribute vec2 aGrid;
uniform float uTime;
// The precision has to be the same in both files, or weak graphics chips refuse them
uniform mediump vec2 uLayer;
varying float vSlope;
varying float vSoft;
varying float vFold;
varying float vVeil;

// Slow swells, the bundle and the veil move a bit differently
float swell(float u, float shift) {
    return 0.028 * sin(u * 3.7 + shift - uTime * 0.21) + 0.014 * sin(u * 5.9 - shift + uTime * 0.16);
}

void main() {
    float u = aGrid.x, y;
    float middle = -0.403 + u * (-0.165 + u * (0.902 + u * (-0.110 - u * 0.225))) + swell(u, 0.0);
    // The bundle is wide at both ends and turns over where this is zero
    float turn = 0.50 + 0.05 * sin(uTime * 0.11);
    float wide = (turn - u) * mix(0.382, 0.219, smoothstep(0.2, 0.8, u));

    if (aGrid.y <= 0.75) {
        float v = aGrid.y / 0.75;
        float a = 11.75 * v + 3.51 * u + 1.09 + uTime * 0.13;
        float b = 13.49 * v - 3.60 * u + 3.17 - uTime * 0.17;
        float c = 41.0 * v + 9.0 * u - 0.18 + uTime * 0.23;
        // The parts after the bracket keep the threads apart where the bundle turns over
        y = middle + wide * (sin(a) + 0.296 * sin(b) + 0.17 * sin(c)) + 0.012 * sin(b) + 0.005 * sin(c);
        // How fast the height changes across the sheet. Zero is a fold.
        vSlope = wide * (11.75 * cos(a) + 3.99 * cos(b) + 6.97 * cos(c)) + 0.162 * cos(b) + 0.205 * cos(c);
        // Some parts of a thread are sharp and bright, others are soft
        vSoft = 0.24 + 0.17 * sin(u * 9.0 + v * 7.0 - uTime * 0.12);
        float near = u - turn;
        vFold = 0.026 * (1.0 + 0.9 / (1.0 + 60.0 * near * near));
        vFold *= smoothstep(0.0, 0.12, v) * (1.0 - smoothstep(0.88, 1.0, v));
        vVeil = 0.0;
    } else {
        // More rows near the lower edge, because the light changes fast there
        float s = 5.0 - aGrid.y * 4.0 - 1.0;
        s = 1.0 - s * s;
        float top = middle + 0.338 * wide;
        float bottom = -0.467 + u * (-2.455 + u * (8.045 + u * (-10.352 + u * (6.683 - u * 1.752)))) + swell(u, 0.6);
        y = mix(top, bottom, s);
        float far = u - 0.765;
        vVeil = 0.065 * (0.476 + 2.096 * far * far) + 0.041 * pow(s, 2.7) + 0.062 * smoothstep(0.94, 1.0, s);
        // It starts softly, and even softer in the middle of the screen
        vVeil *= smoothstep(0.0, max(0.25, 0.85 - 5.0 * (u - 0.6) * (u - 0.6)), s);
        vSlope = 1.0;
        vSoft = 1.0;
        vFold = 0.0;
    }
    gl_Position = vec4(u * 2.0 - 1.0, y + uLayer.x, 0.0, 1.0);
}
