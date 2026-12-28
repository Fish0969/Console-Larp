#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform mediump vec2 uLayer;
varying float vSlope;
varying float vSoft;
varying float vFold;
varying float vVeil;

void main() {
    // Where the silk folds, more of it lies behind one point, so it shines
    float light = vFold / (abs(vSlope) + vSoft) + vVeil;
    // A little noise hides the steps between the colours
    float noise = fract(sin(dot(mod(gl_FragCoord.xy, 64.0) + uLayer.x * 9999.0, vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    gl_FragColor = vec4(vec3(1.01, 1.03, 0.96) * light * uLayer.y + noise / 255.0, 1.0);
}
