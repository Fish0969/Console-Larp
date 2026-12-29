// The glass machine from Orb.java. Here it moves, and every part gets its material.
// Everything is measured from the middle of a screen that is 1080 high, down and to the viewer is more.
// Every speed has two decimals, so the movement repeats without a jump, see Wave.java.
attribute vec3 aPlace;
attribute vec3 aSide;
// What it is, with the numbers from Orb.java, and which one of them
attribute vec2 aKind;
uniform float uTime;
// The precision has to be the same in both files, or weak graphics chips refuse them
uniform mediump vec2 uLayer;
// How far somebody has gone to the list, how far the start is, half of the width of the screen, and its scale
uniform vec4 uOrb;
// The big ball: its middle and its size
uniform vec3 uBall;
// The small balls: how many, the chosen one, from one to the next, and how far from the middle of the big one
uniform vec4 uList;
varying vec3 vSide;
varying vec3 vEye;
// The light at the edges of the glass, and how thin it is there
varying vec4 vRim;
// The light everywhere, and how much it covers what is behind it
varying vec4 vFace;
// How strong the mirrored lamp is
varying float vShine;

const float AWAY = 2600.0;

float sway(float speed, float shift) {
    return sin(uTime * speed + shift);
}

vec2 turn(vec2 p, float angle) {
    float s = sin(angle), c = cos(angle);
    return vec2(c * p.x - s * p.y, s * p.x + c * p.y);
}

void main() {
    float kind = aKind.x, which = aKind.y;
    float inside = smoothstep(0.0, 1.0, uOrb.x), first = 1.0 - smoothstep(0.0, 0.55, uOrb.x), start = uOrb.y;
    vec3 p = aPlace, n = aSide;
    vRim = vec4(0.0, 0.0, 0.0, 1.0);
    vFace = vec4(0.0);
    vShine = 0.0;
    float seen = 1.0;

    if (kind < 0.5) {
        // The web: a dark line, and a bright one beside it. The tunnel bends slowly
        p.xy = turn(p.xy, 0.05 * sway(0.07, 0.0) + 0.10 * inside);
        p.xy += p.z * vec2(0.006 * sway(0.13, 1.0) + 0.008 * inside, 0.005 * sway(0.11, 0.0));
        p.z += 500.0 * inside;
        vFace = mix(vec4(0.0, 0.0, 0.0, 0.62), vec4(0.050, 0.135, 0.020, 0.0), which);
    } else if (kind < 6.5 || kind > 10.5 && kind < 11.5) {
        // Everything of the big ball turns a bit, so that its depth is seen
        if (kind > 2.5 && kind < 3.5) {
            float far = 1.0 + 1.5 * (1.0 - start) * (1.0 - start);
            p *= far;
            if (which < 1.5) {
                float angle = (0.20 - 0.40 * which) * sway(0.31, which) + 2.6 * (1.0 - start) - 0.5 * inside;
                p.xy = turn(p.xy, angle);
                n.xy = turn(n.xy, angle);
                angle = 0.30 * sway(0.23, which * 2.0);
                p.yz = turn(p.yz, angle);
                n.yz = turn(n.yz, angle);
            }
            vRim = vec4(vec3(0.40, 0.56, 0.19) * mix(0.80, 0.62, step(1.5, which)), 1.9);
            vFace = vec4(0.048, 0.092, 0.020, 0.24);
            vShine = 0.62;
        } else if (kind > 3.5 && kind < 4.5) {
            float angle = 0.11 * sway(0.27, 0.0) - 1.4 * (1.0 - start);
            p.xy = turn(p.xy, angle) * (1.0 + 0.9 * (1.0 - start));
            n.xy = turn(n.xy, angle);
            angle = 0.22 * sway(0.19, 1.0);
            p.yz = turn(p.yz, angle);
            n.yz = turn(n.yz, angle);
            vRim = vec4(vec3(0.200, 0.310, 0.105) * (1.0 + 1.2 * which), 1.5);
            vFace = vec4(0.026, 0.052, 0.012, 0.12);
            vShine = 0.16;
            seen = first;
        } else if (kind > 4.5 && kind < 5.5) {
            vRim = vec4(0.27, 0.42, 0.11, 1.5);
            vFace = vec4(0.018, 0.044, 0.008, 0.08);
            vShine = 0.22;
        } else if (kind > 5.5 && kind < 6.5) {
            vRim = vec4(0.165, 0.290, 0.085, 1.3);
            vFace = vec4(0.020, 0.044, 0.010, 0.04);
            seen = first * start;
        } else if (kind > 10.5) {
            // Light in the fog around the ball
            float soft = 1.0 - which;
            vFace = vec4(vec3(0.20, 0.34, 0.03) * soft * soft * (0.85 + 0.15 * sway(1.17, 0.0)) * start, 0.0);
        } else if (kind > 1.5) {
            // The light in the middle beats slowly. A negative number is bright in the middle instead of at the edge
            vRim = vec4(vec3(0.72, 0.72, 0.075) * (0.90 + 0.10 * sway(1.17, 0.0)) * start * (1.0 - 0.72 * inside), -1.7);
            p *= 0.98 + 0.02 * sway(1.17, 0.0);
        } else {
            // Brighter below, darker above, as if it stood in the light of the floor
            vRim = vec4(vec3(0.52, 0.68, 0.17) * (0.86 + 0.28 * n.y), 2.6);
            vFace = vec4(0.004, 0.024, 0.0, 0.30);
            vShine = 0.42;
        }
        // The ring where the small balls are stays, or they would lose it
        if (!(kind > 5.5 && kind < 6.5 && which > 0.5)) {
            float yaw = 0.17 * sway(0.23, 0.0) + 0.55 * inside, pitch = 0.10 * sway(0.17, 1.0);
            p.xz = turn(p.xz, -yaw);
            n.xz = turn(n.xz, -yaw);
            p.yz = turn(p.yz, pitch);
            n.yz = turn(n.yz, pitch);
        }
        p = p * uBall.z + vec3(uBall.xy - vec2(0.0, 540.0), 0.0);
    } else if (kind < 7.5 || kind > 11.5) {
        // A small ball, or its cord
        float y = (which - (uList.x - 1.0) * 0.5) * uList.z, x = sqrt(max(0.0, uList.w * uList.w - y * y));
        float near = max(0.0, 1.0 - abs(which - uList.y)), there = step(which, uList.x - 0.5);
        float come = smoothstep(0.45 + 0.04 * which, 0.72 + 0.04 * which, start);
        vec3 middle = vec3(uBall.xy - vec2(0.0, 540.0) + vec2(x, y), 0.0);
        if (kind < 7.5) {
            float angle = 0.35 * sway(0.41, which * 1.7) + 0.9 * near;
            p.xz = turn(p.xz, angle);
            n.xz = turn(n.xz, angle);
            p = middle + p * (43.0 + 5.0 * near) * come;
            vRim = vec4(mix(vec3(0.40, 0.58, 0.16), vec3(0.62, 0.74, 0.26), near), 1.9);
            vFace = mix(vec4(0.006, 0.030, 0.0, 0.50), vec4(0.105, 0.125, 0.080, 0.45), near);
            vShine = 0.66;
        } else {
            // It grows out of the ball
            float s = min(p.x, come), r = 1.0 - s, down = y < 0.0 ? -1.0 : 1.0;
            vec3 a = vec3(uBall.xy - vec2(0.0, 540.0) + vec2(x, y) * (uBall.z * 0.97 / uList.w), 40.0);
            vec3 b = a + vec3(70.0 + 10.0 * sway(0.33, which), down * 60.0, 90.0);
            vec3 c = middle + vec3(-150.0, down * -34.0 + 14.0 * sway(0.29, which * 2.0), 60.0);
            p = r * r * r * a + 3.0 * r * r * s * b + 3.0 * r * s * s * c + s * s * s * (middle - vec3(38.0, 0.0, 0.0))
                    + vec3(0.6 * aPlace.y, aPlace.y, aPlace.z) * 2.0;
            n = vec3(0.0, aPlace.yz);
            vRim = vec4(0.20, 0.36, 0.08, 1.0);
            vFace = vec4(mix(vec3(0.16, 0.32, 0.05), vec3(0.42, 0.56, 0.10), near), 0.5);        }
        seen *= first * there;
    } else {
        // The housing of the list swings in like a door. Then it is exactly where the menu writes
        float open = smoothstep(0.12, 0.72, uOrb.x), angle = 1.25 * (1.0 - open) * (1.0 - open);
        p.x += 420.0;
        p.xz = turn(p.xz, -angle);
        n.xz = turn(n.xz, -angle);
        p.x += -420.0 + 760.0 * (1.0 - open) * (1.0 - open);
        float light = max(0.0, dot(n, vec3(-0.38, -0.72, 0.58)));
        if (kind > 9.5) {
            vRim = vec4(0.175, 0.330, 0.095, 1.8);
            vFace = vec4(vec3(0.016, 0.044, 0.008) * (1.0 + 1.8 * which), 0.16);
            vShine = 0.32;
        } else if (kind > 8.5) {
            // Dark metal: the front from above to below, and the slopes with the lamp on them
            vec3 front = mix(vec3(0.066, 0.185, 0.030), vec3(0.018, 0.068, 0.008), smoothstep(60.0, 860.0, p.y));
            vFace = vec4(mix(front, vec3(0.022, 0.072, 0.010) + vec3(0.42, 0.62, 0.15) * pow(light, 1.4), which), 1.0);
        } else {
            vRim = vec4(0.05, 0.10, 0.02, 1.0);
            vFace = vec4(vec3(0.06, 0.13, 0.02) + vec3(0.36, 0.52, 0.13) * light, 0.95);
            vShine = which;
        }
        p.y -= 540.0;
        seen = smoothstep(0.10, 0.40, uOrb.x);
    }

    vRim.rgb *= seen;
    vFace *= seen;
    vShine *= seen;
    vSide = n;
    vEye = normalize(vec3(-p.xy, AWAY - p.z));
    float near = 1.0 - p.z / AWAY;
    gl_Position = vec4(p.x * uOrb.w / uOrb.z, -p.y * uOrb.w / 540.0 + uLayer.x * near, 0.0, near);
    // Nothing that is not seen costs anything
    if (seen == 0.0) gl_Position = vec4(2.0, 2.0, 0.0, 1.0);
}
