package id.bagas.browser;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.provider.Settings;
import android.view.View;

/**
 * Indikator loading gaya SkewLoader yang dipakai di seluruh Estte Browser:
 * kotak miring (skew) bergaris tebal dengan isian pink yang mengisi dari
 * kiri ke kanan mengikuti kemiringan, kemiringan bergoyang halus, dan teks
 * "Loading..." gaya tulisan tangan spidol (font Kalam Bold, SIL OFL).
 *
 * Dua mode: tentu (progres nyata 0-100, mis. memuat halaman/unduhan) dan
 * tak tentu (animasi loop, mis. pull-to-refresh/dialog proses).
 * Menghormati pengaturan animasi sistem: bila skala durasi animator mati,
 * tampilan statis tanpa gerakan.
 */
public class SkewLoaderView extends View {

    public static final int PINK = Color.rgb(244, 63, 128); // #F43F80

    private static Typeface kalamTypeface;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path barPath = new Path();
    private final Path fillPath = new Path();

    private boolean dark;
    private boolean showText;
    private boolean fullWidth;
    private boolean indeterminate = true;
    private float progress;        // 0..1 yang sedang digambar
    private float targetProgress;  // 0..1 tujuan (mode tentu)
    private float barHeightDp = 14f;
    private float textSizeDp = 26f;
    private long startTimeMs;
    private boolean running;
    private long lastFrameMs;
    private int lastPercent = -1;
    private boolean animationsEnabled;
    private boolean powerSaver;

    public SkewLoaderView(Context context) {
        super(context);
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(PINK);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        bgPaint.setStyle(Paint.Style.FILL);
        textPaint.setTextAlign(Paint.Align.CENTER);
        Typeface tf = kalam(context);
        if (tf != null) textPaint.setTypeface(tf);
        float scale = 1f;
        try {
            scale = Settings.Global.getFloat(context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        } catch (Exception ignored) { }
        animationsEnabled = scale != 0f;
        applyColors();
    }

    /** Font Kalam Bold dibundel di assets (lisensi SIL OFL, lihat README). */
    static Typeface kalam(Context context) {
        if (kalamTypeface == null) {
            try {
                kalamTypeface = Typeface.createFromAsset(
                        context.getAssets(), "fonts/Kalam-Bold.ttf");
            } catch (Exception e) {
                kalamTypeface = Typeface.create("cursive", Typeface.BOLD);
            }
        }
        return kalamTypeface;
    }

    /** Mode hemat daya: animasi mati, tampilan statis. */
    public void setPowerSaver(boolean saver) {
        powerSaver = saver;
        if (saver) { running = false; invalidate(); }
    }

    private boolean animOn() { return animationsEnabled && !powerSaver; }

    public void setDark(boolean dark) {
        this.dark = dark;
        applyColors();
        invalidate();
    }

    private void applyColors() {
        strokePaint.setColor(dark ? Color.rgb(245, 240, 232) : Color.rgb(20, 18, 16));
        textPaint.setColor(dark ? Color.rgb(245, 240, 232) : Color.rgb(20, 18, 16));
        bgPaint.setColor(dark ? Color.argb(120, 255, 255, 255)
                : Color.argb(235, 255, 255, 255));
    }

    /** Bilah selebar view (indikator halaman ramping di bawah toolbar). */
    public void setFullWidth(boolean full) {
        fullWidth = full;
        invalidate();
    }

    public void setShowText(boolean show) {
        showText = show;
        requestLayout();
        invalidate();
    }

    /** Tinggi bilah dalam dp (ramping untuk toolbar, lebih besar untuk dialog). */
    public void setBarHeightDp(float dp) {
        barHeightDp = dp;
        requestLayout();
        invalidate();
    }

    public void setTextSizeDp(float dp) {
        textSizeDp = dp;
        requestLayout();
        invalidate();
    }

    /** Mode tentu: progres nyata 0-100. */
    public void setProgress(int percent) {
        indeterminate = false;
        int clamped = Math.max(0, Math.min(100, percent));
        if (clamped == lastPercent && running) return;
        lastPercent = clamped;
        targetProgress = clamped / 100f;
        if (!animOn()) progress = targetProgress;
        start();
        invalidate();
    }

    /** Mode tak tentu: isian beranimasi loop. */
    public void setIndeterminate() {
        indeterminate = true;
        start();
        invalidate();
    }

    public void start() {
        if (!running && getVisibility() == VISIBLE) {
            running = true;
            if (startTimeMs == 0) startTimeMs = System.currentTimeMillis();
            if (animOn()) postInvalidateOnAnimation();
        }
    }

    public void stop() {
        running = false;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getVisibility() == VISIBLE) start();
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) start(); else stop();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) {
            startTimeMs = System.currentTimeMillis();
            start();
        } else {
            stop();
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        if (MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED
                || MeasureSpec.getMode(widthSpec) == MeasureSpec.AT_MOST && w == 0) {
            w = (int) dp(220);
        }
        float h = dp(barHeightDp) + dp(10);
        if (showText) h += dp(textSizeDp) * 1.25f;
        int height = resolveSize((int) Math.ceil(h), heightSpec);
        setMeasuredDimension(resolveSize(w, widthSpec), height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        long now = System.currentTimeMillis();
        float t = animOn() ? (now - startTimeMs) / 2400f : 0.35f; // siklus 2,4 dtk
        float phase = t - (float) Math.floor(t);

        float w = getWidth();
        float pad = dp(6);
        float barW = fullWidth ? Math.max(dp(40), w - pad * 2)
                : Math.min(w - pad * 2, dp(330));
        float barH = dp(barHeightDp);
        float textH = showText ? dp(textSizeDp) * 1.25f : 0f;
        float cx = w / 2f;
        float barTop = textH + (getHeight() - textH - barH) / 2f;

        if (showText) {
            int dots = animOn() ? 1 + (int) (phase * 3) % 3 : 3;
            StringBuilder sb = new StringBuilder("Loading");
            for (int i = 0; i < dots; i++) sb.append('.');
            textPaint.setTextSize(dp(textSizeDp));
            float wobble = animOn()
                    ? (float) Math.sin(phase * Math.PI * 4) * dp(1.2f) : 0f;
            canvas.drawText(sb.toString(), cx,
                    textH - dp(textSizeDp) * 0.28f + wobble, textPaint);
        }

        // Kemiringan bergoyang halus seperti pratinjau yang disetujui.
        float skewBase = fullWidth ? dp(4) : dp(9);
        float skew = skewBase + (animOn()
                ? (float) Math.sin(phase * Math.PI * 4) * dp(fullWidth ? 0.8f : 2.2f) : 0f);
        float x0 = cx - barW / 2f;
        float x1 = cx + barW / 2f;
        float y0 = barTop;
        float y1 = barTop + barH;
        float slant = Math.min(dp(3), barH * 0.16f);

        barPath.reset();
        barPath.moveTo(x0 + skew, y0);
        barPath.lineTo(x1, y0 + slant);
        barPath.lineTo(x1 - skew, y1);
        barPath.lineTo(x0, y1 - slant);
        barPath.close();
        canvas.drawPath(barPath, bgPaint);

        // Progres yang digambar.
        float shown;
        if (indeterminate) {
            if (animOn()) {
                float p = phase;
                shown = p * p * (3 - 2 * p); // smoothstep, loop
            } else {
                shown = 0.55f;
            }
        } else {
            if (animOn()) {
                progress += (targetProgress - progress) * 0.22f;
                if (Math.abs(targetProgress - progress) < 0.004f) {
                    progress = targetProgress;
                }
            } else {
                progress = targetProgress;
            }
            shown = progress;
        }

        float inset = Math.min(Math.max(dp(1f), barH * 0.2f), barH * 0.32f);
        float innerW = barW - inset * 2;
        float fillW = innerW * shown;
        if (fillW > dp(2)) {
            float fx0 = x0 + inset + skew * 0.72f;
            float fy0 = y0 + inset * 0.8f;
            float fx1 = fx0 + fillW;
            float fy1 = y1 - inset * 0.8f;
            fillPath.reset();
            fillPath.moveTo(fx0, fy0);
            fillPath.lineTo(fx1, fy0 + slant * 0.6f);
            fillPath.lineTo(fx1 - skew * 0.72f, fy1);
            fillPath.lineTo(fx0 - skew * 0.72f, fy1 - slant * 0.6f);
            fillPath.close();
            canvas.save();
            canvas.clipPath(barPath);
            canvas.drawPath(fillPath, fillPaint);
            canvas.restore();
        }

        strokePaint.setStrokeWidth(Math.max(dp(1f), Math.min(dp(2.2f), barH * 0.22f)));
        canvas.drawPath(barPath, strokePaint);

        // Berhenti total bila mode tentu sudah mencapai target, dan
        // batasi animasi ke ~30fps agar tidak membakar CPU/GPU.
        boolean settled = !indeterminate && progress == targetProgress;
        if (settled) running = false;
        if (running && animOn() && isShown()) {
            long elapsed = now - lastFrameMs;
            lastFrameMs = now;
            if (elapsed >= 40) {
                postInvalidateDelayed(40);
            } else {
                postInvalidateDelayed(Math.max(1, 40 - elapsed));
            }
        }
    }
}
