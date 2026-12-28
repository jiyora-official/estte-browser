package id.bagas.browser;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.provider.Settings;
import android.view.View;

/**
 * Layar loading pembuka Estte Browser gaya SkewLoader (disetujui pengguna
 * dari pratinjau): latar elegan putih bergelombang abu lembut dengan
 * titik halftone memudar (ElegantBackground), logo Estte berdenyut
 * halus, teks "Loading..." tulisan tangan, bilah miring berisian pink,
 * dan nama aplikasi kecil di bawah bilah. Digambar native dengan Canvas —
 * bukan berkas video/GIF. Proporsi ramping seperti pratinjau terakhir.
 */
public class SkewSplashView extends View {

    private final boolean dark;
    private boolean animationsEnabled;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SkewLoaderView loader;
    private Bitmap logo;
    private long startTimeMs;
    private boolean running;
    private int loaderMeasuredW, loaderMeasuredH;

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

    public void setPowerSaver(boolean saver) {
        if (saver) {
            animationsEnabled = false;
            loader.setPowerSaver(true);
            running = false;
        }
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
                    // dengan latar elegan.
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
            } catch (Throwable ignored) { }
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
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) {
            running = true;
            loader.start();
            if (animationsEnabled) postInvalidateDelayed(33);
        } else {
            running = false;
            loader.stop();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        loader.stop();
        // Logo tidak di-recycle manual: frame terakhir mungkin masih
        // memakai bitmapnya di GPU; biarkan GC yang membersihkan.
        logo = null;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        long now = System.currentTimeMillis();
        float t = animationsEnabled ? (now - startTimeMs) / 2400f : 0.35f;
        float phase = t - (float) Math.floor(t);

        // Latar elegan v2.0: gelombang abu lembut + titik halftone.
        ElegantBackground.drawScene(canvas, w, h, dark,
                getResources().getDisplayMetrics().density);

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
            paint.setColor(Color.argb(dark ? 70 : 30, 70, 80, 100));
            canvas.drawCircle(cx, top + size / 2 + dp(5), size * 0.66f, paint);
            paint.setColor(dark ? Color.argb(225, 42, 44, 51)
                    : Color.argb(235, 255, 255, 255));
            canvas.drawCircle(cx, top + size / 2, size * 0.66f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1.2f, dp(1)));
            paint.setColor(dark ? Color.argb(90, 190, 198, 214)
                    : Color.argb(64, 148, 158, 176));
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
        if (loaderMeasuredW != (int) loaderW || loaderMeasuredH != (int) loaderH) {
            loaderMeasuredW = (int) loaderW;
            loaderMeasuredH = (int) loaderH;
            loader.measure(
                    MeasureSpec.makeMeasureSpec(loaderMeasuredW, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(loaderMeasuredH, MeasureSpec.EXACTLY));
            loader.layout(0, 0, loaderMeasuredW, loaderMeasuredH);
        }
        loader.draw(canvas);
        canvas.restore();

        // Nama aplikasi kecil di bawah bilah.
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.NORMAL));
        paint.setLetterSpacing(0.08f);
        paint.setTextSize(dp(16));
        paint.setColor(dark ? Color.rgb(226, 230, 238) : Color.rgb(92, 102, 118));
        canvas.drawText("Estte Browser", cx, loaderTop + loaderH + dp(30), paint);

        if (running && animationsEnabled && isShown()) postInvalidateDelayed(33);
    }

}
