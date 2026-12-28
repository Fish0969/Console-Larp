#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform mediump vec2 uLayer;
varying float vAcross;
varying float vLight;

void main() {
    // One edge is sharp and bright, from there the light gets less and less
    float away = 1.0 - vAcross;
    float light = vLight * smoothstep(0.0, 0.03, vAcross) * away * away * (0.55 + 0.9 * exp(-vAcross * 16.0));
    // A little noise hides the steps between the colours
    float noise = fract(sin(dot(mod(gl_FragCoord.xy, 64.0) + uLayer.x * 9999.0, vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    gl_FragColor = vec4(vec3(0.42, 0.78, 1.0) * light * uLayer.y + noise / 255.0 * step(0.001, light), 1.0);
}
