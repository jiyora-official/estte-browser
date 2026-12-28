package id.bagas.browser;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Latar elegan Estte Browser v2.0, digambar programatis dengan Canvas
 * mengikuti referensi pengguna: putih bersih dengan gelombang lengkung
 * abu-abu sangat lembut berlapis di sudut kiri atas dan kanan bawah,
 * garis lengkung tipis yang saling bersilangan, serta pola titik-titik
 * halftone memudar di sudut kanan atas dan kiri bawah.
 * Mode gelap memakai varian arang/abu gelap yang sama gayanya.
 * Bukan berkas gambar; tidak membundel gambar referensi.
 */
public class ElegantBackground extends Drawable {

    private final boolean dark;
    private final float density;
    private final float cornerRadiusDp;

    public ElegantBackground(boolean dark, float density) {
        this(dark, density, 0f);
    }

    public ElegantBackground(boolean dark, float density, float cornerRadiusDp) {
        this.dark = dark;
        this.density = density;
        this.cornerRadiusDp = cornerRadiusDp;
    }

    @Override
    public void draw(Canvas canvas) {
        float w = getBounds().width();
        float h = getBounds().height();
        if (w <= 0 || h <= 0) return;
        canvas.save();
        canvas.translate(getBounds().left, getBounds().top);
        if (cornerRadiusDp > 0) {
            clipPath.reset();
            float r = cornerRadiusDp * density;
            clipPath.addRoundRect(0, 0, w, h,
                    new float[]{r, r, 0, 0, 0, 0, 0, 0}, Path.Direction.CW);
            canvas.clipPath(clipPath);
        }
        drawScene(canvas, w, h, dark, density);
        canvas.restore();
    }

    // Cache bitmap hasil render (maks 3 ukuran, maks 1080px): menggambar gelombang +
    // ratusan titik halftone setiap frame sangat mahal. Satu entri saja
    // membuat halaman awal/menu/splash yang beda ukuran saling mengusir
    // cache dan render ulang terus; kini beberapa ukuran disimpan.
    private static final java.util.LinkedHashMap<String, Bitmap> CACHE =
            new java.util.LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(
                        java.util.Map.Entry<String, Bitmap> eldest) {
                    // JANGAN recycle bitmap yang terbuang: dengan hardware
                    // acceleration bitmap itu mungkin masih dipakai GPU
                    // untuk frame yang belum selesai ("trying to use a
                    // recycled bitmap" = force close). Biarkan GC.
                    return size() > 3;
                }
            };
    private static final Paint BITMAP_PAINT = new Paint(Paint.FILTER_BITMAP_FLAG);
    private static final android.graphics.RectF BITMAP_DST =
            new android.graphics.RectF();
    private final Path clipPath = new Path();

    /** Gambar latar elegan memenuhi area w x h. Dipakai juga splash. */
    public static synchronized void drawScene(Canvas canvas, float w, float h,
            boolean dark, float density) {
        int iw = Math.max(1, Math.round(w));
        int ih = Math.max(1, Math.round(h));
        String key = iw + "x" + ih + (dark ? "d" : "l");
        Bitmap bmp = CACHE.get(key);
        if (bmp == null || bmp.isRecycled()) {
            try {
                float scale = Math.min(1f, 1080f / Math.max(iw, ih));
                int bw = Math.max(1, Math.round(iw * scale));
                int bh = Math.max(1, Math.round(ih * scale));
                bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bmp);
                if (scale != 1f) c.scale(scale, scale);
                drawSceneUncached(c, iw, ih, dark, density);
                CACHE.put(key, bmp);
            } catch (OutOfMemoryError e) {
                // Memori penuh: latar polos saja, jangan force close
                // hanya karena menggambar background.
                Paint solid = new Paint();
                solid.setColor(dark ? Color.rgb(24, 25, 30) : Color.WHITE);
                canvas.drawRect(0, 0, w, h, solid);
                return;
            }
        }
        BITMAP_DST.set(0, 0, w, h);
        canvas.drawBitmap(bmp, null, BITMAP_DST, BITMAP_PAINT);
    }

    private static void drawSceneUncached(Canvas canvas, float w, float h,
            boolean dark, float density) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Dasar: putih bersih sedikit gradasi ke abu sangat muda;
        // gelap: arang ke abu gelap kebiruan tipis.
        int[] base = dark
                ? new int[]{Color.rgb(30, 31, 36), Color.rgb(24, 25, 30),
                        Color.rgb(19, 20, 24)}
                : new int[]{Color.rgb(255, 255, 255), Color.rgb(250, 250, 251),
                        Color.rgb(243, 244, 246)};
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, 0, w * 0.4f, h, base,
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        // Gelombang berlapis di sudut kiri atas dan kanan bawah.
        drawWaves(canvas, w, h, dark, false);
        drawWaves(canvas, w, h, dark, true);

        // Garis lengkung tipis bersilangan di kedua sudut gelombang.
        drawCurves(canvas, w, h, dark, density, false);
        drawCurves(canvas, w, h, dark, density, true);

        // Titik halftone memudar: kanan atas dan kiri bawah.
        drawHalftone(canvas, w, h, dark, density, true);
        drawHalftone(canvas, w, h, dark, density, false);
    }

    /**
     * Lapisan gelombang transparansi rendah. Sudut kiri atas digambar
     * langsung; sudut kanan bawah adalah cerminan 180 derajat.
     */
    private static void drawWaves(Canvas canvas, float w, float h,
            boolean dark, boolean bottomRight) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.FILL);
        canvas.save();
        if (bottomRight) canvas.rotate(180, w / 2f, h / 2f);

        // Tiga lapisan pita lengkung dari tepi atas/kiri.
        float[][] layers = {
            // {alphaTerang, alphaGelap, jangkauanX, jangkauanY, lengkung}
            {46, 34, 0.72f, 0.30f, 0.16f},
            {34, 26, 0.58f, 0.24f, 0.13f},
            {58, 42, 0.44f, 0.18f, 0.10f},
        };
        for (float[] layer : layers) {
            int alpha = (int) (dark ? layer[1] : layer[0]);
            paint.setColor(dark
                    ? Color.argb(alpha, 190, 198, 214)
                    : Color.argb(alpha, 176, 184, 198));
            float ex = w * layer[2];
            float ey = h * layer[3];
            float bend = h * layer[4];
            Path p = new Path();
            p.moveTo(0, 0);
            p.lineTo(ex, 0);
            // Tepi lengkung turun menyapu ke tepi kiri.
            p.cubicTo(ex * 0.72f, bend * 0.55f,
                    w * 0.30f, ey * 0.72f,
                    0, ey);
            p.close();
            canvas.drawPath(p, paint);
        }

        // Pita putih/arang pemisah agar lapisan terasa bertumpuk lembut.
        paint.setColor(dark ? Color.argb(120, 24, 25, 30)
                : Color.argb(150, 255, 255, 255));
        Path band = new Path();
        band.moveTo(0, h * 0.205f);
        band.cubicTo(w * 0.26f, h * 0.145f, w * 0.44f, h * 0.075f,
                w * 0.63f, 0);
        band.lineTo(w * 0.71f, 0);
        band.cubicTo(w * 0.48f, h * 0.105f, w * 0.27f, h * 0.185f,
                0, h * 0.255f);
        band.close();
        canvas.drawPath(band, paint);
        canvas.restore();
    }

    /** Dua garis lengkung tipis yang bersilangan di sudut gelombang. */
    private static void drawCurves(Canvas canvas, float w, float h,
            boolean dark, float density, boolean bottomRight) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, 0.9f * density));
        paint.setColor(dark ? Color.argb(72, 200, 208, 224)
                : Color.argb(64, 148, 158, 176));
        canvas.save();
        if (bottomRight) canvas.rotate(180, w / 2f, h / 2f);
        Path a = new Path();
        a.moveTo(w * 0.50f, 0);
        a.cubicTo(w * 0.42f, h * 0.10f, w * 0.20f, h * 0.16f, 0, h * 0.24f);
        canvas.drawPath(a, paint);
        Path b = new Path();
        b.moveTo(w * 0.66f, 0);
        b.cubicTo(w * 0.46f, h * 0.13f, w * 0.16f, h * 0.17f, 0, h * 0.15f);
        canvas.drawPath(b, paint);
        canvas.restore();
    }

    /**
     * Titik-titik halftone: membesar dan menebal ke arah sudut,
     * memudar menjauh. topRight=true sudut kanan atas, false kiri bawah.
     */
    private static void drawHalftone(Canvas canvas, float w, float h,
            boolean dark, float density, boolean topRight) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.FILL);
        float step = Math.max(14f * density, w / 26f);
        float regionW = w * 0.42f;
        float regionH = h * 0.30f;
        int cols = (int) (regionW / step) + 1;
        int rows = (int) (regionH / step) + 1;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                // Jarak ternormalisasi dari sudut (0 = di sudut).
                float fx = col / (float) Math.max(1, cols - 1);
                float fy = row / (float) Math.max(1, rows - 1);
                float dist = (fx + fy) / 2f;
                float strength = 1f - dist;
                if (strength <= 0.04f) continue;
                float radius = step * 0.16f * strength + 0.6f * density;
                int alpha = (int) ((dark ? 66 : 58) * strength);
                paint.setColor(dark
                        ? Color.argb(alpha, 198, 206, 222)
                        : Color.argb(alpha, 156, 166, 182));
                float x = topRight ? w - col * step - step * 0.5f
                        : col * step + step * 0.5f;
                float y = topRight ? row * step + step * 0.5f
                        : h - row * step - step * 0.5f;
                canvas.drawCircle(x, y, radius, paint);
            }
        }
    }

    @Override
    public void setAlpha(int alpha) { }

    @Override
    public void setColorFilter(ColorFilter colorFilter) { }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
