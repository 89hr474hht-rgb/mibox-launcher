package com.gathin.tvhome.mibox;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.TextureView;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * The start-up screen's background: rings of light leaving the centre, played once. The fragment shader is the
 * owner's own website animation (the "Shader Animation" component of 21st.dev, rewritten there in plain WebGL), here
 * in OpenGL ES 2.0 on a thread of its own, drawn into a TextureView so that it fades with the window around it.
 *
 * <p>Like the website: the wave runs once and stops drawing when the rings have left the screen, the last frame
 * staying on screen; with Android's animations off a single still frame is drawn, rings in the middle. To spare the
 * box's GPU, which works out 15 loop turns per pixel, the picture is drawn at a fraction of the screen's size and
 * stretched (the motif is soft, it does not show): half on the Mi Box S 2nd gen, a third on the older Mi Box S. When
 * OpenGL cannot start or the shader does not compile, it says done at once and the screen stays black behind the name.
 * Main thread for the public calls; the drawing has its own thread.
 */
final class WaveView extends TextureView implements TextureView.SurfaceTextureListener {
    /** t moves this much per second: the website's 0.05 × 0.05 per frame at 60 frames a second. */
    static final float SPEED = 0.15f;
    /** The still frame, with Android's animations off: rings half way out. */
    static final float STILL_T = 0.16f;

    private static final String VS = "attribute vec2 p; void main() { gl_Position = vec4(p, 0.0, 1.0); }";

    private static final String FS = ""
            // highp where the GPU has it in fragment shaders; the older Mi Box's Mali-450 only has mediump.
            + "#ifdef GL_FRAGMENT_PRECISION_HIGH\n"
            + "precision highp float;\n"
            + "#else\n"
            + "precision mediump float;\n"
            + "#endif\n"
            + "uniform vec2 resolution;\n"
            + "uniform float t;\n"
            + "void main(void) {\n"
            + "  vec2 uv = (gl_FragCoord.xy * 2.0 - resolution.xy) / min(resolution.x, resolution.y);\n"
            + "  float lineWidth = 0.002;\n"
            + "  vec3 color = vec3(0.0);\n"
            + "  for (int j = 0; j < 3; j++) {\n"
            + "    for (int i = 0; i < 5; i++) {\n"
            + "      color[j] += lineWidth * float(i * i) / abs(fract(t - 0.01 * float(j) + float(i) * 0.01) * 5.0"
            + " - length(uv) + mod(uv.x + uv.y, 0.2));\n"
            + "    }\n"
            + "  }\n"
            + "  gl_FragColor = vec4(color, 1.0);\n"
            + "}\n";

    /** Told on the main thread when the wave is over: played to the end, drawn still, or not drawn at all. */
    interface Listener {
        void done();
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final boolean still;
    private Listener listener;
    private SurfaceTexture surface;
    private int viewW, viewH;
    private boolean started, finished;
    private Renderer renderer;

    WaveView(Context c) {
        this(c, false);
    }

    WaveView(Context c, boolean still) {
        super(c);
        this.still = still;
        setOpaque(true);
        setSurfaceTextureListener(this);
    }

    void setListener(Listener l) {
        listener = l;
    }

    /** Starts the wave now, or as soon as the view has its surface. */
    void start() {
        if (started) return;
        started = true;
        maybeRun();
    }

    /** Stops drawing at once and lets OpenGL go; the done listener is not called. */
    void stop() {
        listener = null;
        Renderer r = renderer;
        renderer = null;
        if (r != null) r.quit();
    }

    /** The share of the screen's size the wave is drawn at, by box: less on the older GPU. */
    static float scaleFor(String device) {
        return "oneday".equals(device) ? 1f / 3f : 0.5f;
    }

    /**
     * The t at which the smallest ring has gone past the screen's corner, for a picture of that shape: the website's
     * end of the wave. A 16:9 screen gives about 0.48, so about 3.2 s at {@link #SPEED}.
     */
    static float endFor(int w, int h) {
        float r = Math.max(w, h) / (float) Math.max(1, Math.min(w, h));
        return Math.min(0.95f, 0.02f + ((float) Math.sqrt(1 + r * r) + 0.25f) / 5f);
    }

    private void maybeRun() {
        if (!started || surface == null || renderer != null || finished) return;
        float scale = scaleFor(Build.DEVICE);
        int w = Math.max(1, Math.round(viewW * scale)), h = Math.max(1, Math.round(viewH * scale));
        // The TextureView stretches the smaller picture to its own size.
        surface.setDefaultBufferSize(w, h);
        renderer = new Renderer(surface, w, h, still);
        renderer.start();
    }

    private void finish() {
        if (finished) return;
        finished = true;
        Listener l = listener;
        if (l != null) l.done();
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture st, int width, int height) {
        surface = st;
        viewW = width;
        viewH = height;
        maybeRun();
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture st, int width, int height) {
        // The start-up screen is full screen from the start and never resized.
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        Renderer r = renderer;
        renderer = null;
        if (r != null) r.quitAndWait();
        surface = null;
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture st) {
    }

    /** The drawing thread: its own EGL context and window surface, gone when it ends. */
    private final class Renderer extends Thread {
        private final SurfaceTexture target;
        private final int w, h;
        private final boolean stillFrame;
        private volatile boolean quit;

        Renderer(SurfaceTexture target, int w, int h, boolean stillFrame) {
            super("launchos-wave");
            this.target = target;
            this.w = w;
            this.h = h;
            this.stillFrame = stillFrame;
        }

        void quit() {
            quit = true;
        }

        void quitAndWait() {
            quit = true;
            try {
                join(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        @Override
        public void run() {
            EGLDisplay display = EGL14.EGL_NO_DISPLAY;
            EGLContext context = EGL14.EGL_NO_CONTEXT;
            EGLSurface window = EGL14.EGL_NO_SURFACE;
            try {
                display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
                int[] version = new int[2];
                if (display == EGL14.EGL_NO_DISPLAY || !EGL14.eglInitialize(display, version, 0, version, 1)) return;
                int[] attrs = {EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE};
                EGLConfig[] configs = new EGLConfig[1];
                int[] count = new int[1];
                if (!EGL14.eglChooseConfig(display, attrs, 0, configs, 0, 1, count, 0) || count[0] < 1) return;
                context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT,
                        new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
                if (context == EGL14.EGL_NO_CONTEXT) return;
                window = EGL14.eglCreateWindowSurface(display, configs[0], target, new int[]{EGL14.EGL_NONE}, 0);
                if (window == EGL14.EGL_NO_SURFACE || !EGL14.eglMakeCurrent(display, window, window, context)) return;

                int program = program();
                if (program == 0) return;
                GLES20.glUseProgram(program);
                // One rectangle over the whole picture.
                FloatBuffer quad = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
                quad.put(new float[]{-1, -1, 1, -1, -1, 1, 1, 1}).position(0);
                int p = GLES20.glGetAttribLocation(program, "p");
                GLES20.glEnableVertexAttribArray(p);
                GLES20.glVertexAttribPointer(p, 2, GLES20.GL_FLOAT, false, 0, quad);
                GLES20.glViewport(0, 0, w, h);
                GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "resolution"), w, h);
                int uT = GLES20.glGetUniformLocation(program, "t");

                float end = endFor(w, h);
                if (stillFrame) {
                    draw(display, window, uT, STILL_T);
                    return;
                }
                long begin = SystemClock.uptimeMillis();
                while (!quit) {
                    float t = (SystemClock.uptimeMillis() - begin) / 1000f * SPEED;
                    if (t >= end) {
                        draw(display, window, uT, end);   // the last frame stays on screen
                        return;
                    }
                    // The swap waits for a free buffer: the screen sets the pace.
                    draw(display, window, uT, t);
                }
            } catch (RuntimeException e) {
                Logs.failed("WaveView.run", e);
            } finally {
                if (display != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                    if (window != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, window);
                    if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context);
                    EGL14.eglReleaseThread();
                    EGL14.eglTerminate(display);
                }
                if (!quit) main.post(WaveView.this::finish);
            }
        }

        private void draw(EGLDisplay display, EGLSurface window, int uT, float t) {
            GLES20.glUniform1f(uT, t);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
            EGL14.eglSwapBuffers(display, window);
        }

        /** The compiled and linked program, or 0 when this GPU refuses the shader. */
        private int program() {
            int vs = shader(GLES20.GL_VERTEX_SHADER, VS), fs = shader(GLES20.GL_FRAGMENT_SHADER, FS);
            if (vs == 0 || fs == 0) return 0;
            int prog = GLES20.glCreateProgram();
            GLES20.glAttachShader(prog, vs);
            GLES20.glAttachShader(prog, fs);
            GLES20.glLinkProgram(prog);
            int[] ok = new int[1];
            GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, ok, 0);
            if (ok[0] == 0) {
                Logs.failed("WaveView.link", new IllegalStateException(GLES20.glGetProgramInfoLog(prog)));
                return 0;
            }
            return prog;
        }

        private int shader(int type, String src) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, src);
            GLES20.glCompileShader(s);
            int[] ok = new int[1];
            GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) {
                Logs.failed("WaveView.compile", new IllegalStateException(GLES20.glGetShaderInfoLog(s)));
                return 0;
            }
            return s;
        }
    }
}
