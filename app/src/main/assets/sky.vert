// The plain background. The grid goes from 0 to 1 and is stretched over the screen.
// The colours are mixed here and not in sky.frag: there are far fewer corners than pixels.
attribute vec2 aGrid;
varying vec3 vColour;

// Three colours from left to right
vec3 row(float x, vec3 left, vec3 middle, vec3 right) {
    return left * (1.0 - x) * (1.0 - x) + middle * 2.0 * x * (1.0 - x) + right * x * x;
}

void main() {
    float x = aGrid.x, y = aGrid.y, z = 1.0 - y;
    // Four rows from the bottom to the top. Change the colours freely, 0 is dark and 1 is bright
    vColour = z * z * z * row(x, vec3(0.055, 0.040, 0.169), vec3(0.249, 0.269, 0.470), vec3(0.171, 0.315, 0.552))
            + 3.0 * y * z * z * row(x, vec3(0.009, -0.027, 0.244), vec3(0.033, 0.024, 0.286), vec3(0.091, 0.412, 0.456))
            + 3.0 * y * y * z * row(x, vec3(0.142, 0.272, 0.464), vec3(0.088, 0.409, 0.513), vec3(0.078, 0.372, 0.459))
            + y * y * y * row(x, vec3(0.180, 0.375, 0.463), vec3(0.508, 0.779, 0.828), vec3(0.099, 0.450, 0.500));
    gl_Position = vec4(aGrid * 2.0 - 1.0, 0.0, 1.0);
}
