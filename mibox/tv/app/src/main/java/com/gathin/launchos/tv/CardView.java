package com.gathin.launchos.tv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

import com.gathin.launchos.design.Motion;

/**
 * One card of a shelf, drawn by a single view: its picture with rounded corners, a tag, how far it was watched, its
 * name and a line under it, and the ivory ring when it has the focus. Each {@link Shape} is a module's own look, so the
 * shelves can be told apart at a glance.
 *
 * <p>Built of eight stacked views, as it was, a card cost the box a clipped layer and three coats of paint, times
 * seven per shelf. Here every pixel of it is painted about once, nothing is inflated and nothing is laid out again
 * when its texts change. Taking the focus only draws this view again. Main thread only.
 */
final class CardView extends View implements Images.Target {
    /** Picture's width and height, room at its left, lines of text under it; in dp. */
    enum Shape {
        /** A film or a series. */
        POSTER(128, 192, 0, 1),
        /** The same behind its place in a top 10. */
        RANK(128, 192, 72, 1),
        /** Something to go on with: wide, how far it was watched, the time left. */
        WIDE(208, 117, 0, 2),
        /** A channel (search). */
        LOGO(176, 104, 0, 1),
        /** A channel with what is on it now. */
        NOW(262, 84, 0, 0),
        /** A genre or a decade: a colour, its name and how many titles. */
        TILE(164, 76, 0, 0);

        final int width, height, left, lines;

        Shape(int width, int height, int left, int lines) {
            this.width = width;
            this.height = height;
            this.left = left;
            this.lines = lines;
        }

        /** The whole card's height in dp, ring and texts included. */
        int full() {
            return height + 2 * RING + (lines == 0 ? 0 : 4 + lines * LINE);
        }
    }

    static final int RING = 5, LINE = 20;
    /** A focused card grows by a twentieth, a tall one by less: it stays clear of its shelf's title. */
    private static final float GROW = 0.05f, GROW_DP = 6;
    private static final float RADIUS = 14;

    /** What every card of the app draws with, made once. */
    private static final class Tools {
        final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final TextPaint name = new TextPaint(Paint.ANTI_ALIAS_FLAG), sub = new TextPaint(Paint.ANTI_ALIAS_FLAG),
                strong = new TextPaint(Paint.ANTI_ALIAS_FLAG), badge = new TextPaint(Paint.ANTI_ALIAS_FLAG),
                rank = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        final int surface, surface3, text, text2, accent, focus, scrim, track, trackOnPicture;

        Tools(Context c) {
            Typeface medium = c.getResources().getFont(R.font.launchos_medium);
            Typeface bold = c.getResources().getFont(R.font.launchos_bold);
            float sp = c.getResources().getDisplayMetrics().scaledDensity;
            surface = c.getColor(R.color.lo_surface_2);
            surface3 = c.getColor(R.color.lo_surface_3);
            text = c.getColor(R.color.lo_text);
            text2 = c.getColor(R.color.lo_text_2);
            accent = c.getColor(R.color.lo_accent);
            focus = c.getColor(R.color.lo_focus);
            scrim = c.getColor(R.color.lo_scrim);
            track = 0x59FFFFFF;
            trackOnPicture = 0xB3080A10;   // seen on any picture
            name.setTypeface(medium);
            name.setTextSize(14 * sp);
            sub.setTypeface(medium);
            sub.setTextSize(12 * sp);
            sub.setColor(text2);
            strong.setTypeface(bold);
            strong.setTextSize(16 * sp);
            strong.setColor(text);
            badge.setTypeface(bold);
            badge.setTextSize(12 * sp);
            badge.setColor(text);
            rank.setTypeface(c.getResources().getFont(R.font.launchos_extrabold));
            rank.setTextSize(128 * sp);
            rank.setLetterSpacing(-0.09f);
            rank.setStrokeJoin(Paint.Join.ROUND);
            line.setStyle(Paint.Style.STROKE);
        }
    }

    private static Tools tools;

    final Shape shape;
    private final Tools t;
    private final float dp;
    /** Where the picture is, and where a bitmap or a line goes for a moment. */
    private final RectF box = new RectF(), at = new RectF(), logo = new RectF();
    /** The Top 10 figure, made when first drawn. */
    private Path outline;
    private final Matrix matrix = new Matrix();
    private BitmapShader shader;
    private LinearGradient tint;
    private Bitmap picture;
    private volatile String wanted = "";
    private boolean loading;
    /** The picture's fade when it came late. */
    private float appeared = 1f;
    private ValueAnimator appearing, moving;
    private float lift;

    private String title = "", under = "", note = "", tag = "", number = "";
    private int[] colours = {0, 0};
    private CharSequence titleCut = "", underCut = "";
    private StaticLayout inside;
    private float progress;
    private Drawable icon;

    CardView(Context c, Shape shape) {
        super(c);
        if (tools == null) tools = new Tools(c.getApplicationContext());
        t = tools;
        this.shape = shape;
        dp = c.getResources().getDisplayMetrics().density;
        float x = (shape.left + RING) * dp, y = RING * dp;
        box.set(x, y, x + shape.width * dp, y + shape.height * dp);
        setFocusable(true);
        setDefaultFocusHighlightEnabled(false);
        forceHasOverlappingRendering(false);
    }

    /** The view's width in dp. */
    static int width(Shape s) {
        return s.left + s.width + 2 * RING;
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(Math.round(width(shape) * dp), Math.round(shape.full() * dp));
    }

    // ---- what it shows ----

    /** Its texts: the name, the line under it, a tag at the right of the picture, a note at its left. */
    void texts(String title, String under, String tag, String note) {
        this.title = title;
        this.under = under;
        this.tag = tag;
        this.note = note;
        inside = null;
        icon = null;
        tint = null;
        colours = Tint.pair(title);
        float room = box.width() - (shape == Shape.NOW ? 96 : shape == Shape.TILE ? 28 : 4) * dp;
        TextPaint first = shape == Shape.NOW ? t.sub : shape == Shape.TILE ? t.strong : t.name;
        titleCut = TextUtils.ellipsize(title, first, room, TextUtils.TruncateAt.END);
        underCut = TextUtils.ellipsize(under, shape == Shape.NOW ? t.name : t.sub, room, TextUtils.TruncateAt.END);
        setContentDescription(under.isEmpty() ? title : title + ", " + under);
        invalidate();
    }

    /** Its own two colours, instead of those its title gives it. */
    void colours(int[] pair) {
        colours = pair;
        tint = null;
        invalidate();
    }

    /** From 0 (nothing drawn) to 1. */
    void progress(float p) {
        if (p == progress) return;
        progress = p;
        invalidate();
    }

    /** Its place in a top 10. */
    void rank(int n) {
        String s = n > 0 ? String.valueOf(n) : "";
        if (!s.equals(number)) outline = null;
        number = s;
    }

    /** The last card of a shelf: "Tout voir". */
    void more(String text) {
        texts(text, "", "", "");
        titleCut = "";
        progress(0);
        rank(0);
        picture("", 0);
        colours = new int[]{t.surface3, t.surface};
        icon = getContext().getDrawable(R.drawable.ic_grid).mutate();
        icon.setTint(t.text);
    }

    /** The picture to load; an empty address shows the title's colours. */
    void picture(String url, int widthDp) {
        String u = url == null ? "" : url;
        if (u.equals(wanted) && (picture != null || loading)) return;
        wanted = u;
        if (appearing != null) appearing.cancel();
        picture = null;
        shader = null;
        appeared = 1f;
        loading = false;
        loading = !Images.load(getContext(), this, u, Math.round(widthDp * dp));
        invalidate();
    }

    @Override
    public boolean wants(String url) {
        return url.equals(wanted);
    }

    @Override
    public void picture(Bitmap b, boolean now) {
        loading = false;
        picture = b;
        shader = b == null || fitted() ? null : new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        if (shader != null) {
            float s = Math.max(box.width() / b.getWidth(), box.height() / b.getHeight());
            matrix.setScale(s, s);
            matrix.postTranslate(box.left + (box.width() - b.getWidth() * s) / 2, box.top + (box.height() - b.getHeight() * s) / 2);
            shader.setLocalMatrix(matrix);
        }
        appeared = 1f;
        if (b != null && !now && Motion.on() && isShown()) {
            appeared = 0f;
            appearing = ValueAnimator.ofFloat(0f, 1f).setDuration(160);
            appearing.addUpdateListener(a -> {
                appeared = (float) a.getAnimatedValue();
                invalidate();
            });
            appearing.start();
        }
        invalidate();
    }

    /** A logo is shown whole on a plain surface; anything else fills the card. */
    private boolean fitted() {
        return shape == Shape.LOGO || shape == Shape.NOW;
    }

    // ---- focus ----

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect before) {
        super.onFocusChanged(focused, direction, before);
        if (moving != null) moving.cancel();
        float to = focused ? 1f : 0f;
        if (!Motion.on() || !isShown()) {
            lift = to;
            invalidate();
            return;
        }
        moving = ValueAnimator.ofFloat(lift, to).setDuration(Motion.SHORT + 20);
        moving.setInterpolator(Motion.ENTER);
        moving.addUpdateListener(a -> {
            lift = (float) a.getAnimatedValue();
            invalidate();
        });
        moving.start();
    }

    // ---- drawing ----

    @Override
    protected void onDraw(Canvas c) {
        c.save();
        // The picture grows from its foot, so the name under it stays where it is.
        float s = 1 + Math.min(GROW, GROW_DP / shape.height) * lift;
        c.scale(s, s, box.centerX(), box.bottom);
        if (!number.isEmpty()) number(c);
        if (shape == Shape.TILE) tile(c);
        else if (shape == Shape.NOW) now(c);
        else {
            image(c);
            badges(c);
            if (progress > 0) bar(c, box.left + 10 * dp, box.right - 10 * dp, box.bottom - 10 * dp);
        }
        if (lift > 0) {
            float out = (RING - 1.25f) * dp;
            at.set(box.left - out, box.top - out, box.right + out, box.bottom + out);
            t.line.setColor(t.focus);
            t.line.setAlpha(Math.round(255 * lift));
            t.line.setStrokeWidth(2.5f * dp);
            c.drawRoundRect(at, (RADIUS + RING - 1) * dp, (RADIUS + RING - 1) * dp, t.line);
        }
        c.restore();
        if (shape.lines > 0) names(c);
    }

    private void image(Canvas c) {
        if (appeared < 1f || picture == null || shader == null) empty(c);
        if (picture == null) return;
        t.image.setAlpha(Math.round(255 * appeared));
        if (shader != null) {
            t.image.setShader(shader);
            c.drawRoundRect(box, RADIUS * dp, RADIUS * dp, t.image);
            t.image.setShader(null);
        } else {
            fit(c, box, 14 * dp);
        }
    }

    /** What stands where a picture is not: a plain surface while it loads, else the title on its colours. */
    private void empty(Canvas c) {
        t.fill.setColor(t.surface);
        boolean bare = loading || picture != null || shape == Shape.LOGO;
        if (!bare) {
            if (tint == null) {
                tint = new LinearGradient(box.left, box.top, box.right, box.bottom, colours[0], colours[1],
                        Shader.TileMode.CLAMP);
            }
            t.fill.setColor(0xFFFFFFFF);
            t.fill.setShader(tint);
        }
        c.drawRoundRect(box, RADIUS * dp, RADIUS * dp, t.fill);
        t.fill.setShader(null);
        if (loading || picture != null) return;
        if (inside == null) {
            inside = StaticLayout.Builder.obtain(title, 0, title.length(), t.strong, Math.round(box.width() - 20 * dp))
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(4).setEllipsize(TextUtils.TruncateAt.END).build();
        }
        float y = box.centerY() - inside.getHeight() / 2f;
        if (icon != null) {
            int half = Math.round(13 * dp), x = Math.round(box.centerX());
            int top = Math.round(y - 34 * dp);
            icon.setBounds(x - half, top, x + half, top + 2 * half);
            icon.draw(c);
        }
        c.save();
        c.translate(box.left + 10 * dp, y);
        inside.draw(c);
        c.restore();
    }

    /** The whole picture inside a box, with some room around. */
    private void fit(Canvas c, RectF in, float room) {
        float s = Math.min((in.width() - 2 * room) / picture.getWidth(), (in.height() - 2 * room) / picture.getHeight());
        float w = picture.getWidth() * s / 2, h = picture.getHeight() * s / 2;
        at.set(in.centerX() - w, in.centerY() - h, in.centerX() + w, in.centerY() + h);
        c.drawBitmap(picture, null, at, t.image);
    }

    private void badges(Canvas c) {
        if (!tag.isEmpty()) pill(c, tag, box.right - 6 * dp - t.badge.measureText(tag) - 12 * dp);
        if (!note.isEmpty()) pill(c, note, box.left + 6 * dp);
    }

    private void pill(Canvas c, String text, float x) {
        float y = box.top + 6 * dp;
        at.set(x, y, x + t.badge.measureText(text) + 12 * dp, y + 20 * dp);
        t.fill.setColor(t.scrim);
        c.drawRoundRect(at, 6 * dp, 6 * dp, t.fill);
        c.drawText(text, x + 6 * dp, y + 14.3f * dp, t.badge);
    }

    private void bar(Canvas c, float left, float right, float y) {
        at.set(left, y, right, y + 4 * dp);
        t.fill.setColor(shape == Shape.NOW ? t.track : t.trackOnPicture);
        c.drawRoundRect(at, 2 * dp, 2 * dp, t.fill);
        at.right = left + (right - left) * Math.min(1f, progress);
        t.fill.setColor(t.accent);
        c.drawRoundRect(at, 2 * dp, 2 * dp, t.fill);
    }

    /** A large outlined figure from the card's left edge, its right part behind the poster. */
    private void number(Canvas c) {
        if (outline == null) outline = outline();
        Paint p = t.rank;
        c.save();
        c.translate(box.left - shape.left * dp + 1.5f * dp, box.bottom - 4 * dp);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF12151D);
        c.drawPath(outline, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * dp);
        p.setColor(lift > 0.5f ? t.focus : 0xFF8B8F9A);
        c.drawPath(outline, p);
        c.restore();
    }

    /** The figure's outline from its own left edge. The font's strokes cross inside a figure: joined, only the edge is left. */
    private Path outline() {
        TextPaint p = t.rank;
        p.setStyle(Paint.Style.FILL);
        p.setTextScaleX(1);
        // 10 is as wide as the others: narrower figures.
        float room = (shape.left + 10) * dp, w = p.measureText(number);
        if (w > room) p.setTextScaleX(room / w);
        Path raw = new Path(), joined = new Path();
        p.getTextPath(number, 0, number.length(), 0, 0, raw);
        if (!joined.op(raw, Path.Op.UNION)) joined.set(raw);
        joined.computeBounds(at, true);
        joined.offset(-at.left, 0);
        return joined;
    }

    private void tile(Canvas c) {
        if (tint == null) {
            tint = new LinearGradient(box.left, box.top, box.right, box.bottom, colours[0], colours[1], Shader.TileMode.CLAMP);
        }
        t.fill.setColor(0xFFFFFFFF);
        t.fill.setShader(tint);
        c.drawRoundRect(box, RADIUS * dp, RADIUS * dp, t.fill);
        t.fill.setShader(null);
        c.drawText(titleCut, 0, titleCut.length(), box.left + 14 * dp, box.top + 34 * dp, t.strong);
        c.drawText(under, box.left + 14 * dp, box.top + 56 * dp, t.sub);
    }

    /** A channel's logo, its name, what is on it and how far that is. */
    private void now(Canvas c) {
        t.fill.setColor(t.surface);
        c.drawRoundRect(box, RADIUS * dp, RADIUS * dp, t.fill);
        if (picture != null) {
            t.image.setAlpha(Math.round(255 * appeared));
            logo.set(box.left + 8 * dp, box.top + 8 * dp, box.left + 72 * dp, box.bottom - 8 * dp);
            fit(c, logo, 4 * dp);
        } else if (!loading) {
            String i = Ui.initials(title);
            c.drawText(i, box.left + 40 * dp - t.strong.measureText(i) / 2, box.centerY() + 6 * dp, t.strong);
        }
        float x = box.left + 82 * dp;
        boolean known = underCut.length() > 0;
        c.drawText(titleCut, 0, titleCut.length(), x, box.top + (known ? 26 : 47) * dp, t.sub);
        if (!known) return;
        t.name.setColor(t.text);
        c.drawText(underCut, 0, underCut.length(), x, box.top + 47 * dp, t.name);
        bar(c, x, box.right - 14 * dp, box.top + 62 * dp);
    }

    private void names(Canvas c) {
        float y = box.bottom + (RING + 4) * dp;
        t.name.setColor(lift > 0.5f ? t.text : t.text2);
        c.drawText(titleCut, 0, titleCut.length(), box.left + 1 * dp, y + 14 * dp, t.name);
        if (shape.lines > 1) c.drawText(underCut, 0, underCut.length(), box.left + 1 * dp, y + 14 * dp + 18 * dp, t.sub);
    }
}
