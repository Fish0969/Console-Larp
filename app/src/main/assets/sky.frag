#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec3 vColour;

void main() {
    // A little noise, or the soft colours would show stripes on a TV. In squares of 64, because weak chips cannot
    // count much further
    float noise = fract(sin(dot(mod(gl_FragCoord.xy, 64.0), vec2(12.9898, 78.233))) * 43758.5453);
    gl_FragColor = vec4(vColour + (noise - 0.5) / 128.0, 1.0);
}
