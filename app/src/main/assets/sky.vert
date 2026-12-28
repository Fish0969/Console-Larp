// The plain background. The grid goes from 0 to 1 and is stretched over the screen.
// The colours are mixed here and not in sky.frag: there are far fewer corners than pixels.
attribute vec2 aGrid;
// From Sky.java: three colours from left to right, in four rows from the bottom to the top
uniform vec3 uSky[12];
varying vec3 vColour;

vec3 row(float x, vec3 left, vec3 middle, vec3 right) {
    return left * (1.0 - x) * (1.0 - x) + middle * 2.0 * x * (1.0 - x) + right * x * x;
}

void main() {
    float x = aGrid.x, y = aGrid.y, z = 1.0 - y;
    vColour = z * z * z * row(x, uSky[0], uSky[1], uSky[2])
            + 3.0 * y * z * z * row(x, uSky[3], uSky[4], uSky[5])
            + 3.0 * y * y * z * row(x, uSky[6], uSky[7], uSky[8])
            + y * y * y * row(x, uSky[9], uSky[10], uSky[11]);
    gl_Position = vec4(aGrid * 2.0 - 1.0, 0.0, 1.0);
}
