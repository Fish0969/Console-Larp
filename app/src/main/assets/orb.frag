#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform mediump vec2 uLayer;
varying vec3 vSide;
varying vec3 vEye;
varying vec4 vRim;
varying vec4 vFace;
varying float vShine;

void main() {
    vec3 side = normalize(vSide), eye = normalize(vEye);
    float straight = dot(side, eye);
    // Glass is seen from both sides
    if (straight < 0.0) {
        side = -side;
        straight = -straight;
    }
    // Weak chips round so roughly that it can be a bit more than 1, and then pow gives no number at all
    straight = min(1.0, straight);
    // Bright where it is seen from the side, like every bottle. The light in the ball is the other way round
    float rim = vRim.w > 0.0 ? pow(1.0 - straight, vRim.w) : pow(straight, -vRim.w);
    vec3 light = vFace.rgb + vRim.rgb * rim;
    // A lamp above at the left is mirrored in it, and a weak one below at the right
    float lamp = max(0.0, dot(side, normalize(vec3(-0.42, -0.62, 0.66) + eye)));
    float floor_ = max(0.0, dot(side, normalize(vec3(0.55, 0.70, 0.30) + eye)));
    lamp *= lamp; lamp *= lamp; lamp *= lamp; lamp *= lamp;
    floor_ *= floor_; floor_ *= floor_; floor_ *= floor_;
    light += vShine * (vec3(0.80, 0.92, 0.62) * lamp * lamp * lamp + vec3(0.16, 0.30, 0.05) * floor_);
    // When it is drawn several times, all of them together have to be as bright as one
    float cover = min(1.0, vFace.a), part = cover > 0.01 ? (1.0 - pow(1.0 - cover, uLayer.y)) / cover : uLayer.y;
    gl_FragColor = vec4(light, cover) * part;
}
