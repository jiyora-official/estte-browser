package id.bagas.browser;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.provider.Settings;
import android.view.View;

/**
 * Layar loading pembuka Estte Browser gaya SkewLoader (disetujui pengguna
 * dari pratinjau): background batik kawung gradasi, logo Estte berdenyut
 * halus, teks "Loading..." tulisan tangan, bilah miring berisian pink,
 * dan nama aplikasi kecil di bawah bilah. Digambar native dengan Canvas —
 * bukan berkas video/GIF. Proporsi ramping seperti pratinjau terakhir.
 */
public class SkewSplashView extends View {

    private final boolean dark;
    private final boolean animationsEnabled;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SkewLoaderView loader;
    private Bitmap logo;
    private long startTimeMs;
    private boolean running;

    public SkewSplashView(Context context, boolean dark) {
        super(context);
        this.dark = dark;
        float scale = 1f;
        try {
            scale = Settings.Global.getFloat(context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        } catch (Exception ignored) { }
        animationsEnabled = scale != 0f;
        loader = new SkewLoaderView(context);
        loader.setDark(dark);
        loader.setShowText(true);
        loader.setTextSizeDp(27);
        loader.setBarHeightDp(20);
        loader.setIndeterminate();
        setClickable(true);
        setContentDescription("Memuat Estte Browser");
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private Bitmap logoBitmap() {
        if (logo == null) {
            try {
                Bitmap raw = BitmapFactory.decodeResource(
                        getResources(), R.mipmap.ic_launcher);
                if (raw != null) {
                    // Putih pada logo dijadikan transparan agar menyatu
                    // dengan background batik gradasi.
                    Bitmap out = raw.copy(Bitmap.Config.ARGB_8888, true);
                    int w = out.getWidth(), h = out.getHeight();
                    int[] px = new int[w * h];
                    out.getPixels(px, 0, w, 0, 0, w, h);
                    for (int i = 0; i < px.length; i++) {
                        int c = px[i];
                        if (Color.red(c) > 245 && Color.green(c) > 245
                                && Color.blue(c) > 245) {
                            px[i] = Color.TRANSPARENT;
                        }
                    }
                    out.setPixels(px, 0, w, 0, 0, w, h);
                    logo = out;
                }
            } catch (Exception ignored) { }
        }
        return logo;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startTimeMs = System.currentTimeMillis();
        running = true;
        loader.start();
        if (animationsEnabled) postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        loader.stop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        long now = System.currentTimeMillis();
        float t = animationsEnabled ? (now - startTimeMs) / 2400f : 0.35f;
        float phase = t - (float) Math.floor(t);

        // Gradasi batik: terang krem-cokelat muda-indigo lembut,
        // gelap memakai palet batik gelap aplikasi.
        int[] colors = dark
                ? new int[]{Color.rgb(40, 34, 54), Color.rgb(52, 42, 56),
                        Color.rgb(30, 34, 62)}
                : new int[]{Color.rgb(250, 243, 226), Color.rgb(243, 226, 199),
                        Color.rgb(214, 219, 238)};
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, 0, w * 0.35f, h,
                colors, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        // Motif kawung samar (empat kelopak elips) diulang.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1.2f, dp(0.9f)));
        paint.setColor(dark ? Color.argb(44, 216, 178, 120)
                : Color.argb(30, 121, 72, 40));
        float tile = dp(110);
        float r = tile / 2f;
        for (float cy = -tile; cy < h + tile; cy += tile) {
            for (float cx = -tile; cx < w + tile; cx += tile) {
                drawKawung(canvas, cx, cy, r);
                drawKawung(canvas, cx + r, cy + r, r);
            }
        }

        float cx = w / 2f;
        float centerY = h * 0.46f;

        // Logo ukuran sedang-ramping, denyut + naik-turun pelan.
        Bitmap bmp = logoBitmap();
        float logoSize = Math.min(dp(104), w * 0.30f);
        if (bmp != null) {
            float pulse = animationsEnabled
                    ? 1f + 0.02f * (float) Math.sin(phase * Math.PI * 4) : 1f;
            float size = logoSize * pulse;
            float bob = animationsEnabled
                    ? (float) Math.sin(phase * Math.PI * 4) * dp(3.5f) : 0f;
            float top = centerY - dp(150) + bob;
            // Kartu lingkaran lembut di belakang logo + bayangan halus.
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(dark ? 56 : 34, 60, 40, 20));
            canvas.drawCircle(cx, top + size / 2 + dp(5), size * 0.66f, paint);
            paint.setColor(dark ? Color.argb(215, 52, 46, 76)
                    : Color.argb(225, 255, 252, 246));
            canvas.drawCircle(cx, top + size / 2, size * 0.66f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.2f, dp(1)));
            paint.setColor(dark ? Color.argb(90, 216, 178, 120)
                    : Color.argb(60, 121, 85, 52));
            canvas.drawCircle(cx, top + size / 2, size * 0.66f, paint);
            paint.setStyle(Paint.Style.FILL);
            RectF dst = new RectF(cx - size / 2, top, cx + size / 2, top + size);
            canvas.drawBitmap(bmp, null, dst, paint);
        }

        // Teks Loading... + bilah SkewLoader (komponen yang sama dengan
        // indikator loading lain di aplikasi).
        float loaderW = Math.min(w - dp(64), dp(300));
        float loaderH = dp(30) * 1.25f + dp(22) + dp(12);
        float loaderLeft = cx - loaderW / 2;
        float loaderTop = centerY - dp(6);
        canvas.save();
        canvas.translate(loaderLeft, loaderTop);
        loader.measure(
                MeasureSpec.makeMeasureSpec((int) loaderW, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec((int) loaderH, MeasureSpec.EXACTLY));
        loader.layout(0, 0, (int) loaderW, (int) loaderH);
        loader.draw(canvas);
        canvas.restore();

        // Nama aplikasi kecil di bawah bilah.
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.NORMAL));
        paint.setLetterSpacing(0.08f);
        paint.setTextSize(dp(16));
        paint.setColor(dark ? Color.rgb(222, 214, 236) : Color.rgb(88, 66, 44));
        canvas.drawText("Estte Browser", cx, loaderTop + loaderH + dp(30), paint);

        if (running && animationsEnabled) postInvalidateOnAnimation();
    }

    private void drawKawung(Canvas canvas, float cx, float cy, float r) {
        float petalW = r * 0.62f;
        float petalH = r * 0.95f;
        canvas.drawOval(new RectF(cx - petalW / 2, cy - petalH,
                cx + petalW / 2, cy), paint);
        canvas.drawOval(new RectF(cx - petalW / 2, cy,
                cx + petalW / 2, cy + petalH), paint);
        canvas.drawOval(new RectF(cx - petalH, cy - petalW / 2,
                cx, cy + petalW / 2), paint);
        canvas.drawOval(new RectF(cx, cy - petalW / 2,
                cx + petalH, cy + petalW / 2), paint);
    }
}
