package io.github.fish0969.consolelarp;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.os.SystemClock;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLDisplay;
import javax.microedition.khronos.opengles.GL10;

/** The moving background, drawn by the graphics chip. The looks are in the files in assets. */
final class Wave extends GLSurfaceView implements GLSurfaceView.Renderer {

    private static final int ALONG = 160, ACROSS = 128;

    /** After this many seconds every movement is back where it started: 100 times 2 pi. */
    private static final double LOOP = 628.3185;

    private int sky, wave, bands, folds;
    // Set by the main thread, read by the one that draws
    private volatile int look;
    private volatile float[] colours = Sky.of(Sky.ON_SILK, 0);
    private int grid, triangles;
    /** The glass machine, made when it is seen for the first time. */
    private int orb, orbPoints, orbCorners, orbSize;
    private int width = 1920, height = 1080;
    /** How often the silk is drawn, each time a bit higher, to get smooth edges. */
    private int layers = 1;

    Wave(Context context) {
        super(context);
        setEGLContextClientVersion(2);
        setEGLConfigChooser(this::chooseSmoothEdges);
        setPreserveEGLContextOnPause(true);
        setRenderer(this);
    }

    /** @param look what lies on the sky, and @param colour its colour, both as in Sky */
    void setLook(int look, int colour) {
        this.look = look;
        colours = Sky.of(look, colour);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        // shortcut: never more than 1080 lines, go down to 720 if a weak TV turns out to be slow
        if (height > 1080) getHolder().setFixedSize(width * 1080 / height, 1080);
    }

    /** With smooth edges (4 samples) if the device can do it, without them if not. */
    private EGLConfig chooseSmoothEdges(EGL10 egl, EGLDisplay display) {
        for (int samples : new int[]{4, 0}) {
            int[] wanted = {EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_RENDERABLE_TYPE, 4, // OpenGL ES 2
                    EGL10.EGL_SAMPLE_BUFFERS, samples > 0 ? 1 : 0, EGL10.EGL_SAMPLES, samples, EGL10.EGL_NONE};
            EGLConfig[] found = new EGLConfig[1];
            int[] count = new int[1];
            if (egl.eglChooseConfig(display, wanted, found, 1, count) && count[0] > 0) {
                // shortcut: four times the work, lower it if a device without smooth edges is too slow
                layers = samples > 0 ? 1 : 4;
                return found[0];
            }
        }
        throw new IllegalStateException("No usable OpenGL ES 2 screen");
    }

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        sky = program("sky");
        wave = program("wave");
        bands = program("bands");
        folds = program("folds");
        orbSize = 0;

        ByteBuffer points = buffer((ALONG + 1) * (ACROSS + 1) * 2 * 4);
        for (int y = 0; y <= ACROSS; y++) {
            for (int x = 0; x <= ALONG; x++) {
                points.putFloat(x / (float) ALONG).putFloat(y / (float) ACROSS);
            }
        }
        ByteBuffer corners = buffer(ALONG * ACROSS * 6 * 2);
        for (int y = 0; y < ACROSS; y++) {
            for (int x = 0; x < ALONG; x++) {
                int a = y * (ALONG + 1) + x, b = a + ALONG + 1;
                for (int corner : new int[]{a, a + 1, b, b, a + 1, b + 1}) corners.putShort((short) corner);
            }
        }
        int[] ids = new int[2];
        GLES20.glGenBuffers(2, ids, 0);
        grid = upload(GLES20.GL_ARRAY_BUFFER, ids[0], points);
        triangles = upload(GLES20.GL_ELEMENT_ARRAY_BUFFER, ids[1], corners);
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        this.width = width;
        this.height = height;
    }

    @Override
    public void onDrawFrame(GL10 unused) {
        float time = (float) (SystemClock.uptimeMillis() / 1000.0 % LOOP);
        GLES20.glDisable(GLES20.GL_BLEND);
        draw(sky, time, 0, 1);
        GLES20.glEnable(GLES20.GL_BLEND);
        if (look == Sky.ON_ORB) {
            if (orbSize == 0) makeOrb();
            // The glass adds light too, but it can also cover something
            GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
            for (int i = 0; i < layers; i++) drawOrb(time, i * 2f / layers / height, 1f / layers);
            return;
        }
        if (look == Sky.ON_FOLDS) {
            // They cover each other, and their edges are soft without help
            GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
            draw(folds, time, 0, 1);
            return;
        }
        // The silk and the bands only add light
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE);
        for (int i = 0; i < layers; i++) draw(look == Sky.ON_BANDS ? bands : wave, time, i * 2f / layers / height, 1f / layers);
    }

    private void makeOrb() {
        orb = program("orb");
        Orb body = new Orb();
        ByteBuffer points = buffer(body.points.length * 4), corners = buffer(body.corners.length * 2);
        points.asFloatBuffer().put(body.points);
        corners.asShortBuffer().put(body.corners);
        int[] ids = new int[2];
        GLES20.glGenBuffers(2, ids, 0);
        orbPoints = upload(GLES20.GL_ARRAY_BUFFER, ids[0], points);
        orbCorners = upload(GLES20.GL_ELEMENT_ARRAY_BUFFER, ids[1], corners);
        orbSize = body.corners.length;
    }

    private void drawOrb(float time, float up, float light) {
        if (orb == 0) return;
        use(orb, time, up, light);
        float half = 540f * width / height;
        GLES20.glUniform4f(GLES20.glGetUniformLocation(orb, "uOrb"), Orb.depth, Orb.start, half, Orb.fit(half));
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(orb, "uBall"), 1, Orb.ball(Orb.depth), 0);
        GLES20.glUniform4f(GLES20.glGetUniformLocation(orb, "uList"), Orb.count, Orb.position, Orb.gap(Orb.count), Orb.RING);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, orbPoints);
        int from = 0;
        for (String name : new String[]{"aPlace", "aSide", "aKind"}) {
            int place = GLES20.glGetAttribLocation(orb, name), size = name.equals("aKind") ? 2 : 3;
            GLES20.glEnableVertexAttribArray(place);
            GLES20.glVertexAttribPointer(place, size, GLES20.GL_FLOAT, false, Orb.NUMBERS * 4, from * 4);
            from += size;
        }
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, orbCorners);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, orbSize, GLES20.GL_UNSIGNED_SHORT, 0);
    }

    /** @param up how much higher, @param light how much of the light */
    private static void use(int program, float time, float up, float light) {
        GLES20.glUseProgram(program);
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTime"), time);
        GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uLayer"), up, light);
    }

    private void draw(int program, float time, float up, float light) {
        if (program == 0) return; // this chip cannot do it, the rest still looks fine
        use(program, time, up, light);
        float[] now = colours; // The main thread can change it at any time
        if (program == sky) GLES20.glUniform3fv(GLES20.glGetUniformLocation(program, "uSky"), 12, now, 0);
        if (program == folds && now.length > 36) GLES20.glUniform3fv(GLES20.glGetUniformLocation(program, "uFold"), 3, now, 36);
        int place = GLES20.glGetAttribLocation(program, "aGrid");
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, grid);
        GLES20.glEnableVertexAttribArray(place);
        GLES20.glVertexAttribPointer(place, 2, GLES20.GL_FLOAT, false, 0, 0);
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, triangles);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, ALONG * ACROSS * 6, GLES20.GL_UNSIGNED_SHORT, 0);
    }

    private static ByteBuffer buffer(int bytes) {
        return ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder());
    }

    private static int upload(int kind, int id, ByteBuffer data) {
        data.position(0);
        GLES20.glBindBuffer(kind, id);
        GLES20.glBufferData(kind, data.capacity(), data, GLES20.GL_STATIC_DRAW);
        return id;
    }

    private int program(String name) {
        int program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, shader(GLES20.GL_VERTEX_SHADER, name + ".vert"));
        GLES20.glAttachShader(program, shader(GLES20.GL_FRAGMENT_SHADER, name + ".frag"));
        GLES20.glLinkProgram(program);
        int[] ok = new int[1];
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) Log.e("ConsoleLarp", name + ": " + GLES20.glGetProgramInfoLog(program));
        return ok[0] == 0 ? 0 : program;
    }

    private int shader(int kind, String file) {
        int shader = GLES20.glCreateShader(kind);
        GLES20.glShaderSource(shader, read(file));
        GLES20.glCompileShader(shader);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) Log.e("ConsoleLarp", file + ": " + GLES20.glGetShaderInfoLog(shader));
        return shader;
    }

    private String read(String file) {
        try (InputStream in = getContext().getAssets().open(file)) {
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            byte[] part = new byte[4096];
            for (int n; (n = in.read(part)) > 0; ) all.write(part, 0, n);
            return all.toString("UTF-8");
        } catch (IOException e) {
            throw new IllegalStateException(file, e);
        }
    }
}
