#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform mediump vec2 uLayer;
// The bright edge, the middle of a fold, and what it ends in
uniform vec3 uFold[3];
varying float vAcross;
varying float vLight;
varying float vThere;

void main() {
    vec3 colour = mix(uFold[0], uFold[1], smoothstep(0.0, 0.5, vAcross));
    colour = mix(uFold[2], colour, vLight * (1.0 - smoothstep(0.3, 0.95, vAcross)));
    // A little noise hides the steps between the colours
    float noise = fract(sin(dot(mod(gl_FragCoord.xy, 64.0), vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    float cover = vThere * (1.0 - smoothstep(0.6, 1.0, vAcross)) * uLayer.y;
    gl_FragColor = vec4((colour + noise / 170.0) * cover, cover);
}
