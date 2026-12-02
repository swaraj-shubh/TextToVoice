package com.bhashavoice.app.ui;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import com.bhashavoice.app.R;

import org.xmlpull.v1.XmlPullParser;

/**
 * Claymorphism surface: a puffy rounded shape with a soft outer drop shadow, an inner top-left
 * highlight and an inner bottom-right shade. "inset" draws a pressed-in (concave) well for inputs.
 * Stateful: when pressed it squishes into an inset; when disabled it fades.
 *
 * Usable from XML:  <drawable class="com.bhashavoice.app.ui.ClayDrawable" app:clayColor="..." .../>
 * The drawable reserves room for its shadow and reports it (plus content padding) via getPadding().
 */
public class ClayDrawable extends Drawable {
    private int color = Color.WHITE;
    private float radius, depth, contentPadH, contentPadV;
    private boolean inset, around;
    private int highlight = Color.WHITE, shadowBase = 0xFF3B2618;

    private boolean pressed, enabled = true;
    private int alpha = 255;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inner = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF shape = new RectF();
    private final Path shapePath = new Path();
    private final Path frame = new Path();

    public ClayDrawable() { }

    @Override
    public void inflate(@NonNull Resources r, @NonNull XmlPullParser parser, @NonNull AttributeSet attrs,
                        @Nullable Resources.Theme theme) {
        TypedArray a = theme != null
                ? theme.obtainStyledAttributes(attrs, R.styleable.ClayDrawable, 0, 0)
                : r.obtainAttributes(attrs, R.styleable.ClayDrawable);
        float dp = r.getDisplayMetrics().density;
        color = a.getColor(R.styleable.ClayDrawable_clayColor, color);
        radius = a.getDimension(R.styleable.ClayDrawable_clayRadius, 24 * dp);
        depth = a.getDimension(R.styleable.ClayDrawable_clayDepth, 8 * dp);
        contentPadH = a.getDimension(R.styleable.ClayDrawable_clayPaddingHorizontal, 16 * dp);
        contentPadV = a.getDimension(R.styleable.ClayDrawable_clayPaddingVertical, 16 * dp);
        inset = a.getBoolean(R.styleable.ClayDrawable_clayInset, false);
        around = a.getBoolean(R.styleable.ClayDrawable_clayShadowAround, false);
        a.recycle();
        // Day/night lighting comes from resources (values-night dims the highlight, deepens the shadow).
        highlight = r.getColor(R.color.clay_highlight, theme);
        shadowBase = r.getColor(R.color.clay_shadow, theme);
    }

    /** Space reserved around the shape for the outer shadow (more below/right, where light falls). */
    private float padStart() { return inset ? depth * 0.25f : around ? depth * 1.3f : depth * 0.9f; }
    private float padEnd() { return inset ? depth * 0.25f : around ? depth * 1.3f : depth * 1.8f; }

    @Override
    public boolean getPadding(@NonNull Rect p) {
        int s = Math.round(padStart()), e = Math.round(padEnd());
        p.set(s + (int) contentPadH, s + (int) contentPadV, e + (int) contentPadH, e + (int) contentPadV);
        return true;
    }

    // Rendered in software into a cached bitmap: GPU rendering ignores clipPath for shadow layers,
    // which leaked the inner-shadow frame as a light rectangle around the shape.
    private android.graphics.Bitmap cache;
    private int cacheKey;
    private final Paint blit = new Paint(Paint.FILTER_BITMAP_FLAG);

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;
        int key = java.util.Objects.hash(b.width(), b.height(), pressed, enabled, alpha);
        if (cache == null || cacheKey != key) {
            if (cache == null || cache.getWidth() != b.width() || cache.getHeight() != b.height()) {
                if (cache != null) cache.recycle();
                cache = android.graphics.Bitmap.createBitmap(b.width(), b.height(), android.graphics.Bitmap.Config.ARGB_8888);
            } else {
                cache.eraseColor(Color.TRANSPARENT);
            }
            render(new Canvas(cache), b.width(), b.height());
            cacheKey = key;
        }
        canvas.drawBitmap(cache, b.left, b.top, blit);
    }

    private void render(@NonNull Canvas c, int w, int h) {
        float s = padStart(), e = padEnd();
        shape.set(s, s, w - e, h - e);
        if (shape.width() <= 0 || shape.height() <= 0) return;
        float r = Math.min(radius, Math.min(shape.width(), shape.height()) / 2f);
        boolean concave = inset || (pressed && !around);
        float d = pressed && !inset ? depth * 0.55f : depth;
        int a = enabled ? alpha : alpha / 2;

        // 1. Outer drop shadow (raised surfaces only).
        if (around) {
            // Even dark halo on all four sides.
            shadow.setColor(color);
            shadow.setAlpha(a);
            shadow.setShadowLayer(d * (pressed ? 0.6f : 1.0f), 0f, d * 0.1f,
                    ColorUtils.setAlphaComponent(shade(color, 0.6f), a * 150 / 255));
            c.drawRoundRect(shape, r, r, shadow);
        } else if (!concave) {
            shadow.setColor(color);
            shadow.setAlpha(a);
            // Blur + offset stay inside the reserved padding so the shadow never gets cut off square.
            shadow.setShadowLayer(d * 0.85f, d * 0.25f, d * 0.45f,
                    ColorUtils.setAlphaComponent(shade(color, 0.45f), a * 110 / 255));
            c.drawRoundRect(shape, r, r, shadow);
        }

        // 2. Body.
        fill.setColor(concave || (around && pressed) ? shade(color, 0.06f) : color);
        fill.setAlpha(a);
        c.drawRoundRect(shape, r, r, fill);

        // 3. Inner light + inner shade, clipped to the shape.
        shapePath.reset();
        shapePath.addRoundRect(shape, r, r, Path.Direction.CW);
        c.save();
        c.clipPath(shapePath);
        int light = ColorUtils.setAlphaComponent(highlight, Color.alpha(highlight) * a * (concave ? 150 : 200) / (255 * 255));
        int dark = ColorUtils.setAlphaComponent(shade(color, 0.35f), a * (concave ? 120 : 70) / 255);
        float o = d * 0.45f;
        if (around) {
            // Dark inner rim on every edge (no top-left highlight); deeper when pressed.
            int rim = ColorUtils.setAlphaComponent(shade(color, 0.55f), a * (pressed ? 190 : 140) / 255);
            innerShadow(c, r, 0f, 0f, rim, d * 0.8f);
        } else if (concave) {
            innerShadow(c, r, o, o, dark, d);      // shade along top-left edge (pressed in)
            innerShadow(c, r, -o, -o, light, d);   // light along bottom-right edge
        } else {
            innerShadow(c, r, o, o, light, d);     // highlight along top-left edge (puffy)
            innerShadow(c, r, -o, -o, dark, d);    // shade along bottom-right edge
        }
        c.restore();
    }

    /** Draws a frame around the shape whose shadow falls inside it (offset dx/dy picks the edge). */
    private void innerShadow(Canvas c, float r, float dx, float dy, int color, float blur) {
        frame.reset();
        frame.setFillType(Path.FillType.EVEN_ODD);
        RectF big = new RectF(shape);
        big.inset(-blur * 4, -blur * 4);
        frame.addRect(big, Path.Direction.CW);
        frame.addRoundRect(shape, r, r, Path.Direction.CW);
        inner.setColor(Color.BLACK);
        inner.setShadowLayer(blur, dx, dy, color);
        c.drawPath(frame, inner);
    }

    /** Darkens a colour by mixing toward a warm brown-black (keeps shadows warm, not grey). */
    private int shade(int color, float amount) {
        return ColorUtils.blendARGB(color, shadowBase, amount);
    }

    @Override public boolean isStateful() { return true; }

    @Override
    protected boolean onStateChange(@NonNull int[] state) {
        boolean p = false, en = false;
        for (int s : state) {
            if (s == android.R.attr.state_pressed) p = true;
            if (s == android.R.attr.state_enabled) en = true;
        }
        if (p != pressed || en != enabled) {
            pressed = p;
            enabled = en;
            invalidateSelf();
            return true;
        }
        return false;
    }

    @Override public void setAlpha(int a) { alpha = a; invalidateSelf(); }
    @Override public void setColorFilter(@Nullable ColorFilter cf) { fill.setColorFilter(cf); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
