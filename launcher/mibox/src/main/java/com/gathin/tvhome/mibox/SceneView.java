package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.TextureView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * An animated wallpaper: one fragment shader drawn on its own thread into a small texture that the screen stretches,
 * so the box shades a ninth to a quarter of the screen's pixels. Nothing is computed while the view is paused, hidden or
 * set to stand still: it then keeps its last picture. When OpenGL refuses, the view stays empty and says so through
 * {@link Listener#failed}, and the home screen keeps the background it has without it.
 */
final class SceneView extends TextureView implements TextureView.SurfaceTextureListener {
    interface Listener {
        /** The first picture is on screen. */
        void ready();

        void failed();
    }

    /** What to draw. Handed over whole to the drawing thread, never changed after. */
    static final class Look {
        final String scene;
        final int[] colors;
        final int effect;
        /** 0 stands still; 1 is the scene's own pace. */
        final float speed;
        final float light;
        final int fps;

        Look(String scene, int[] colors, int effect, float speed, float light, int fps) {
            this.scene = scene;
            this.colors = colors;
            this.effect = effect;
            this.speed = speed;
            this.light = light;
            this.fps = fps;
        }
    }

    private static final String VERTEX = "attribute vec2 v;void main(){gl_Position=vec4(v,0.,1.);}";
    /** The scenes' clock starts away from zero, where several of them line up, and wraps before it loses precision. */
    private static final float T0 = 40f, WRAP = 3600f;

    private final int texW, texH;
    private Listener listener;
    private volatile Look look;
    private volatile boolean running;
    private HandlerThread thread;
    private Handler gl;

    // Drawing thread only.
    private EGLDisplay display;
    private EGLContext context;
    private EGLSurface surface;
    private SurfaceTexture target;
    private final int[] size = new int[2];
    private String[] source;
    private final Map<String, Integer> programs = new HashMap<>();
    private final float[] shown = new float[12];
    private boolean hasShown, broken, told;
    private float clock = T0;
    private long last;
    private final Runnable frame = this::frame;

    SceneView(Context c, int texW, int texH) {
        super(c);
        this.texW = texW;
        this.texH = texH;
        setOpaque(true);
        setSurfaceTextureListener(this);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setListener(Listener l) {
        listener = l;
    }

    /** Shows this look; the colours glide to it when the scene is moving. */
    void show(Look l) {
        look = l;
        kick();
    }

    void resume() {
        running = true;
        kick();
    }

    void pause() {
        running = false;
        Handler h = gl;
        if (h != null) h.removeCallbacks(frame);
    }

    private void kick() {
        Handler h = gl;
        if (h == null) return;
        h.removeCallbacks(frame);
        h.post(frame);
    }

    // ---- the texture ----

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
        st.setDefaultBufferSize(texW, texH);
        thread = new HandlerThread("scene");
        thread.start();
        gl = new Handler(thread.getLooper());
        gl.post(() -> {
            if (!open(st)) fail();
        });
        kick();
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {
        st.setDefaultBufferSize(texW, texH);
        kick();
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        Handler h = gl;
        HandlerThread t = thread;
        gl = null;
        thread = null;
        if (h == null) return true;
        h.removeCallbacks(frame);
        // The texture is let go of only once the drawing thread has left it.
        h.post(() -> {
            close();
            st.release();
        });
        t.quitSafely();
        return false;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture st) {
        if (told) return;
        told = true;
        if (listener != null) listener.ready();
    }

    private void fail() {
        broken = true;
        post(() -> {
            if (listener != null) listener.failed();
        });
    }

    // ---- the drawing thread ----

    private boolean open(SurfaceTexture st) {
        target = st;
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] v = new int[2];
        if (!EGL14.eglInitialize(display, v, 0, v, 1)) return false;
        EGLConfig[] configs = new EGLConfig[1];
        int[] n = new int[1];
        EGL14.eglChooseConfig(display, new int[]{EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE}, 0, configs, 0, 1, n, 0);
        if (n[0] == 0) return false;
        context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT,
                new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        try {
            surface = EGL14.eglCreateWindowSurface(display, configs[0], st, new int[]{EGL14.EGL_NONE}, 0);
        } catch (IllegalArgumentException e) {
            return false;   // the texture went away in between
        }
        if (surface == null || surface == EGL14.EGL_NO_SURFACE || !EGL14.eglMakeCurrent(display, surface, surface, context)) return false;
        FloatBuffer quad = ByteBuffer.allocateDirect(24).order(ByteOrder.nativeOrder()).asFloatBuffer();
        quad.put(new float[]{-1, -1, 3, -1, -1, 3}).position(0);
        // Copied into OpenGL's own memory: it would only borrow a Java buffer, which is freed while still being drawn.
        int[] vbo = new int[1];
        GLES20.glGenBuffers(1, vbo, 0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo[0]);
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, 24, quad, GLES20.GL_STATIC_DRAW);
        GLES20.glEnableVertexAttribArray(0);
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, 0);
        broken = false;
        return true;
    }

    private void close() {
        if (display == null) return;
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
        if (surface != null) EGL14.eglDestroySurface(display, surface);
        if (context != null) EGL14.eglDestroyContext(display, context);
        EGL14.eglReleaseThread();
        programs.clear();
        surface = null;
        context = null;
        display = null;
    }

    private void frame() {
        Look l = look;
        if (l == null || broken || surface == null) return;
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 0 : Math.min(0.25f, (now - last) / 1000f);
        last = now;
        clock += dt * l.speed;
        if (clock > WRAP) clock = T0;
        boolean gliding = glide(l.colors, l.speed > 0 ? dt : 1f);
        // The view puts its own size back on the texture whenever it is laid out; the pictures stay small, and a buffer
        // that was already on its way at the other size is filled whole.
        target.setDefaultBufferSize(texW, texH);
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_WIDTH, size, 0);
        EGL14.eglQuerySurface(display, surface, EGL14.EGL_HEIGHT, size, 1);
        boolean settled = size[0] == texW && size[1] == texH;
        if (!draw(l, size[0], size[1])) {
            fail();
            return;
        }
        EGL14.eglSwapBuffers(display, surface);
        if (!running || (l.speed == 0 && !gliding && settled)) {
            last = 0;
            return;
        }
        Handler h = gl;
        if (h != null) h.postDelayed(frame, Math.max(1, 1000 / l.fps - (SystemClock.uptimeMillis() - now)));
    }

    /** Moves the colours on screen towards the look's; true while they are still on their way. */
    private boolean glide(int[] colors, float dt) {
        float k = hasShown ? Math.min(1f, dt * 2.6f) : 1f, far = 0;
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 3; j++) {
                float to = ((colors[i] >> (16 - 8 * j)) & 0xFF) / 255f;
                float d = to - shown[i * 3 + j];
                shown[i * 3 + j] += d * k;
                far = Math.max(far, Math.abs(d * (1 - k)));
            }
        }
        hasShown = true;
        return far > 0.004f;
    }

    private boolean draw(Look l, int w, int h) {
        int p = program(l.scene);
        if (p == 0) return false;
        GLES20.glUseProgram(p);
        GLES20.glViewport(0, 0, w, h);
        GLES20.glUniform2f(at(p, "r"), w, h);
        GLES20.glUniform1f(at(p, "t"), clock);
        GLES20.glUniform1f(at(p, "light"), l.light);
        GLES20.glUniform1f(at(p, "fx"), l.effect);
        for (int i = 0; i < 4; i++) GLES20.glUniform3f(at(p, "abcd".substring(i, i + 1)), shown[i * 3], shown[i * 3 + 1], shown[i * 3 + 2]);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3);
        return true;
    }

    private static int at(int program, String name) {
        return GLES20.glGetUniformLocation(program, name);
    }

    /** The scene's program, built the first time it is shown; 0 when the box cannot build it. */
    private int program(String scene) {
        Integer known = programs.get(scene);
        if (known != null) return known;
        if (source == null) source = read(getContext()).split("(?m)^#");
        String body = block(source, scene);
        int p = 0;
        if (body != null) {
            int vs = shader(GLES20.GL_VERTEX_SHADER, VERTEX);
            int fs = shader(GLES20.GL_FRAGMENT_SHADER, source[0] + body + source[source.length - 1]);
            if (vs != 0 && fs != 0) {
                p = GLES20.glCreateProgram();
                GLES20.glAttachShader(p, vs);
                GLES20.glAttachShader(p, fs);
                GLES20.glBindAttribLocation(p, 0, "v");
                GLES20.glLinkProgram(p);
                int[] ok = new int[1];
                GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
                if (ok[0] == 0) p = 0;
            }
        }
        programs.put(scene, p);
        return p;
    }

    /** The shader text of a scene: the block that opens with its name in capitals. */
    static String block(String[] source, String scene) {
        String head = scene.toUpperCase(java.util.Locale.ROOT) + "\n";
        for (String s : source) if (s.startsWith(head)) return s.substring(head.length());
        return null;
    }

    private static int shader(int type, String text) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, text);
        GLES20.glCompileShader(s);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] != 0) return s;
        Logs.failed("SceneView.shader", new IllegalStateException(GLES20.glGetShaderInfoLog(s)));
        return 0;
    }

    private static String read(Context c) {
        try (InputStream in = c.getResources().openRawResource(R.raw.vision_scenes)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Logs.failed("SceneView.read", e);
            return "";
        }
    }

    // ---- small pictures for the gallery ----

    interface Pictures {
        void picture(int index, Bitmap bitmap);
    }

    /** Draws each look once into a small bitmap, in turn, on the drawing thread; the answers come on the main thread. */
    void pictures(Look[] looks, int w, int h, Pictures out) {
        Handler handler = gl;
        if (handler == null) return;
        for (int i = 0; i < looks.length; i++) {
            int index = i;
            handler.post(() -> {
                Bitmap b = broken || surface == null ? null : picture(looks[index], w, h);
                if (b != null) post(() -> out.picture(index, b));
            });
        }
    }

    private Bitmap picture(Look l, int w, int h) {
        float[] keep = shown.clone();
        boolean had = hasShown;
        hasShown = false;
        glide(l.colors, 1f);
        boolean ok = draw(l, w, h);
        System.arraycopy(keep, 0, shown, 0, keep.length);
        hasShown = had;
        if (!ok) return null;
        ByteBuffer px = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder());
        GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, px);
        Bitmap up = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        up.copyPixelsFromBuffer(px);
        // OpenGL reads from the bottom row up.
        android.graphics.Matrix flip = new android.graphics.Matrix();
        flip.setScale(1, -1);
        return Bitmap.createBitmap(up, 0, 0, w, h, flip, false);
    }
}
