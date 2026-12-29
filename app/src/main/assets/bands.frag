#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform mediump vec2 uLayer;
varying float vAcross;
varying float vSoft;
varying vec3 vLight;

void main() {
    float away = 1.0 - vAcross, far = vAcross * vAcross;
    // The bright side has two sharp edges, with a thin line where the ribbon is folded
    float light = 0.80 + 0.28 * far + 0.32 * exp(-vAcross * 26.0);
    // The blue side ends softly, and a veil gets less and less light
    light = mix(light, 1.0 - far * far, min(1.0, vSoft));
    light = mix(light, away * away, max(0.0, vSoft - 1.0));
    // A little noise hides the steps between the colours
    float noise = fract(sin(dot(mod(gl_FragCoord.xy, 64.0) + uLayer.x * 9999.0, vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    gl_FragColor = vec4(vLight * light * uLayer.y + noise / 255.0 * step(0.001, vLight.b), 1.0);
}
