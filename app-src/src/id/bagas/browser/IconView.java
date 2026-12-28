package id.bagas.browser;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Ikon vektor garis modern yang digambar programatis (Canvas/Path):
 * gaya konsisten di seluruh aplikasi — garis setara 2dp, ujung dan
 * sambungan membulat, satu warna mengikuti tema. Menggantikan emoji
 * sebagai ikon UI yang terlihat kuno. Koordinat rancangan 24x24.
 */
public class IconView extends View {

    private String name;
    private int color = Color.BLACK;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmpRect = new RectF();
    private final Path tmpPath = new Path();

    public IconView(Context context, String name, int color) {
        super(context);
        this.name = name;
        this.color = color;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setIcon(String name, int color) {
        this.name = name;
        this.color = color;
        invalidate();
    }

    // Skala dari koordinat rancangan 24 ke piksel view.
    private float s;
    private float x(float v) { return v * s; }

    private void line(Canvas c, float x1, float y1, float x2, float y2) {
        c.drawLine(x(x1), x(y1), x(x2), x(y2), stroke);
    }

    private void circle(Canvas c, float cx, float cy, float r, boolean filled) {
        c.drawCircle(x(cx), x(cy), x(r), filled ? fill : stroke);
    }

    private void rect(Canvas c, float l, float t, float r, float b, float rad) {
        tmpRect.set(x(l), x(t), x(r), x(b));
        c.drawRoundRect(tmpRect, x(rad), x(rad), stroke);
    }

    private void arc(Canvas c, float l, float t, float r, float b,
                     float start, float sweep) {
        tmpRect.set(x(l), x(t), x(r), x(b));
        c.drawArc(tmpRect, start, sweep, false, stroke);
    }

    private void path(Canvas c, float[][] pts, boolean close, boolean filled) {
        Path p = tmpPath;
        p.reset();
        p.moveTo(x(pts[0][0]), x(pts[0][1]));
        for (int i = 1; i < pts.length; i++) p.lineTo(x(pts[i][0]), x(pts[i][1]));
        if (close) p.close();
        c.drawPath(p, filled ? fill : stroke);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        int size = Math.min(getWidth(), getHeight());
        if (size <= 0) return;
        c.save();
        c.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
        s = size / 24f;
        stroke.setColor(color);
        stroke.setStrokeWidth(Math.max(1.4f, 1.9f * s));
        fill.setColor(color);
        String n = name == null ? "" : name;
        switch (n) {
            case "dots":
                circle(c, 12, 5, 1.5f, true);
                circle(c, 12, 12, 1.5f, true);
                circle(c, 12, 19, 1.5f, true);
                break;
            case "lock":
                rect(c, 5, 10.5f, 19, 20, 2.5f);
                arc(c, 8, 4, 16, 13, 180, 180);
                circle(c, 12, 15.2f, 1.4f, true);
                break;
            case "search":
                circle(c, 10.5f, 10.5f, 6.5f, false);
                line(c, 15.5f, 15.5f, 20.5f, 20.5f);
                break;
            case "refresh":
                arc(c, 4.5f, 4.5f, 19.5f, 19.5f, -60, 300);
                path(c, new float[][]{{19.8f, 3.8f}, {19.6f, 8.6f}, {15f, 8.2f}}, false, false);
                break;
            case "forward":
                line(c, 4, 12, 19, 12);
                path(c, new float[][]{{13.5f, 6}, {19.5f, 12}, {13.5f, 18}}, false, false);
                break;
            case "plus":
                line(c, 12, 5, 12, 19);
                line(c, 5, 12, 19, 12);
                break;
            case "incognito":
                circle(c, 7.5f, 14, 3.6f, false);
                circle(c, 16.5f, 14, 3.6f, false);
                line(c, 11.1f, 13, 12.9f, 13);
                path(c, new float[][]{{3.9f, 13.4f}, {2.8f, 8.5f}}, false, false);
                path(c, new float[][]{{20.1f, 13.4f}, {21.2f, 8.5f}}, false, false);
                break;
            case "reopen":
                arc(c, 4.5f, 4.5f, 19.5f, 19.5f, 120, 300);
                path(c, new float[][]{{4.2f, 3.8f}, {4.4f, 8.6f}, {9f, 8.2f}}, false, false);
                break;
            case "share":
                line(c, 12, 15, 12, 4);
                path(c, new float[][]{{7, 8.5f}, {12, 3.5f}, {17, 8.5f}}, false, false);
                path(c, new float[][]{{5, 13}, {5, 20}, {19, 20}, {19, 13}}, false, false);
                break;
            case "copy":
                rect(c, 8.5f, 8.5f, 20, 20, 2.5f);
                path(c, new float[][]{{15.5f, 8.5f}, {15.5f, 6}, {13, 4}, {6, 4},
                        {4, 6}, {4, 15.5f}, {6, 15.5f}}, false, false);
                break;
            case "home":
                path(c, new float[][]{{4, 11}, {12, 4}, {20, 11}}, false, false);
                path(c, new float[][]{{6.5f, 9.5f}, {6.5f, 20}, {17.5f, 20}, {17.5f, 9.5f}},
                        false, false);
                break;
            case "star":
                path(c, new float[][]{{12, 3.5f}, {14.6f, 9.2f}, {20.8f, 9.8f},
                        {16.1f, 14f}, {17.6f, 20.2f}, {12, 16.9f}, {6.4f, 20.2f},
                        {7.9f, 14f}, {3.2f, 9.8f}, {9.4f, 9.2f}}, true, false);
                break;
            case "bookmark":
                path(c, new float[][]{{6.5f, 4}, {17.5f, 4}, {17.5f, 20},
                        {12, 15.8f}, {6.5f, 20}}, true, false);
                break;
            case "export":
                line(c, 12, 4, 12, 15);
                path(c, new float[][]{{7.5f, 10.5f}, {12, 15.5f}, {16.5f, 10.5f}}, false, false);
                path(c, new float[][]{{4.5f, 16}, {4.5f, 20}, {19.5f, 20}, {19.5f, 16}},
                        false, false);
                break;
            case "import":
                line(c, 12, 15, 12, 4);
                path(c, new float[][]{{7.5f, 8.5f}, {12, 3.5f}, {16.5f, 8.5f}}, false, false);
                path(c, new float[][]{{4.5f, 16}, {4.5f, 20}, {19.5f, 20}, {19.5f, 16}},
                        false, false);
                break;
            case "history":
                circle(c, 12, 12, 8.5f, false);
                path(c, new float[][]{{12, 7.5f}, {12, 12}, {15.5f, 14}}, false, false);
                break;
            case "download":
                line(c, 12, 4, 12, 15);
                path(c, new float[][]{{7, 10.5f}, {12, 15.5f}, {17, 10.5f}}, false, false);
                line(c, 5, 20, 19, 20);
                break;
            case "reading-save":
                path(c, new float[][]{{6.5f, 4}, {17.5f, 4}, {17.5f, 20},
                        {12, 15.8f}, {6.5f, 20}}, true, false);
                line(c, 12, 7, 12, 11);
                line(c, 10, 9, 14, 9);
                break;
            case "book":
                path(c, new float[][]{{12, 6.5f}, {9, 4.8f}, {4.5f, 5}, {4.5f, 19},
                        {9, 18.8f}, {12, 20.5f}, {15, 18.8f}, {19.5f, 19},
                        {19.5f, 5}, {15, 4.8f}, {12, 6.5f}}, false, false);
                line(c, 12, 6.5f, 12, 20.5f);
                break;
            case "desktop":
                rect(c, 3.5f, 5, 20.5f, 16.5f, 2);
                line(c, 12, 16.5f, 12, 20);
                line(c, 8, 20.5f, 16, 20.5f);
                break;
            case "settings":
                line(c, 4, 7, 20, 7);
                circle(c, 9, 7, 2.4f, false);
                line(c, 4, 12, 20, 12);
                circle(c, 15, 12, 2.4f, false);
                line(c, 4, 17, 20, 17);
                circle(c, 7, 17, 2.4f, false);
                break;
            case "translate":
                circle(c, 12, 12, 8.5f, false);
                arc(c, 7, 3.5f, 17, 20.5f, 90, 180);
                arc(c, 7, 3.5f, 17, 20.5f, -90, 180);
                line(c, 3.8f, 9.5f, 20.2f, 9.5f);
                line(c, 3.8f, 14.5f, 20.2f, 14.5f);
                break;
            case "reader":
                rect(c, 5, 4, 19, 20, 2);
                line(c, 8.5f, 9, 15.5f, 9);
                line(c, 8.5f, 12.5f, 15.5f, 12.5f);
                line(c, 8.5f, 16, 13, 16);
                break;
            case "mic":
                rect(c, 9, 3.5f, 15, 14, 3);
                arc(c, 5.5f, 9, 18.5f, 19, 0, 180);
                line(c, 12, 19, 12, 21.5f);
                break;
            case "qr":
                rect(c, 4, 4, 10, 10, 1.5f);
                rect(c, 14, 4, 20, 10, 1.5f);
                rect(c, 4, 14, 10, 20, 1.5f);
                circle(c, 7, 7, 1.2f, true);
                circle(c, 17, 7, 1.2f, true);
                circle(c, 7, 17, 1.2f, true);
                line(c, 14, 14, 17, 14);
                line(c, 17, 14, 17, 17);
                line(c, 20, 17, 20, 20);
                line(c, 14, 20, 17, 20);
                break;
            case "profile":
                circle(c, 12, 8.5f, 4, false);
                arc(c, 4.5f, 14, 19.5f, 25, 180, 180);
                break;
            case "edit":
                path(c, new float[][]{{5, 19}, {5.8f, 15.2f}, {16.5f, 4.5f},
                        {19.5f, 7.5f}, {8.8f, 18.2f}}, true, false);
                line(c, 14.5f, 6.5f, 17.5f, 9.5f);
                break;
            case "palette":
                circle(c, 12, 12, 8.5f, false);
                circle(c, 8.5f, 10, 1.3f, true);
                circle(c, 12, 7.8f, 1.3f, true);
                circle(c, 15.5f, 10.5f, 1.3f, true);
                arc(c, 13, 13, 20.5f, 20.5f, -90, 180);
                break;
            case "shield":
                path(c, new float[][]{{12, 3.5f}, {19, 6}, {19, 11.5f},
                        {16.5f, 17.5f}, {12, 20.5f}, {7.5f, 17.5f}, {5, 11.5f},
                        {5, 6}}, true, false);
                path(c, new float[][]{{9, 12}, {11.2f, 14.2f}, {15.2f, 9.8f}}, false, false);
                break;
            case "update":
                circle(c, 12, 12, 8.5f, false);
                line(c, 12, 16.5f, 12, 8);
                path(c, new float[][]{{8.2f, 11.5f}, {12, 7.8f}, {15.8f, 11.5f}}, false, false);
                break;
            case "broom":
                line(c, 15.5f, 4, 11, 12.5f);
                path(c, new float[][]{{11, 12.5f}, {5, 13.5f}, {4, 20}, {10.5f, 20},
                        {13.5f, 15}}, false, false);
                line(c, 6.5f, 16.5f, 11.5f, 15.5f);
                break;
            case "trash":
                line(c, 4.5f, 6.5f, 19.5f, 6.5f);
                path(c, new float[][]{{6.5f, 6.5f}, {7.5f, 20}, {16.5f, 20},
                        {17.5f, 6.5f}}, false, false);
                path(c, new float[][]{{9.5f, 6.5f}, {9.5f, 4}, {14.5f, 4}, {14.5f, 6.5f}},
                        false, false);
                line(c, 10, 10, 10.4f, 16.5f);
                line(c, 14, 10, 13.6f, 16.5f);
                break;
            case "eraser":
                path(c, new float[][]{{6, 15.5f}, {14.5f, 5.5f}, {19, 10},
                        {12.5f, 18.5f}, {8, 18.5f}}, true, false);
                line(c, 5, 21, 20, 21);
                break;
            case "info":
                circle(c, 12, 12, 8.5f, false);
                line(c, 12, 11, 12, 16.5f);
                circle(c, 12, 7.8f, 1.3f, true);
                break;
            case "close":
                line(c, 6, 6, 18, 18);
                line(c, 18, 6, 6, 18);
                break;
            case "chevron-up":
                path(c, new float[][]{{6, 15}, {12, 9}, {18, 15}}, false, false);
                break;
            case "chevron-down":
                path(c, new float[][]{{6, 9}, {12, 15}, {18, 9}}, false, false);
                break;
            case "play":
                path(c, new float[][]{{8.5f, 5.5f}, {18.5f, 12}, {8.5f, 18.5f}}, true, true);
                break;
            case "newspaper":
                rect(c, 3.5f, 5.5f, 17.5f, 18.5f, 2);
                path(c, new float[][]{{17.5f, 9}, {20.5f, 9}, {20.5f, 18.5f},
                        {17.5f, 18.5f}}, false, false);
                rect(c, 6.5f, 8.5f, 11, 12.5f, 1);
                line(c, 13, 9, 15.5f, 9);
                line(c, 13, 12, 15.5f, 12);
                line(c, 6.5f, 15.5f, 15.5f, 15.5f);
                break;
            case "check":
                path(c, new float[][]{{5, 12.5f}, {10, 17.5f}, {19, 7}}, false, false);
                break;
            case "warning":
                path(c, new float[][]{{12, 4}, {21, 20}, {3, 20}}, true, false);
                line(c, 12, 10, 12, 14.5f);
                circle(c, 12, 17.2f, 1.2f, true);
                break;
            case "globe":
                circle(c, 12, 12, 8.5f, false);
                arc(c, 7, 3.5f, 17, 20.5f, 90, 180);
                arc(c, 7, 3.5f, 17, 20.5f, -90, 180);
                line(c, 3.8f, 12, 20.2f, 12);
                break;
            default:
                circle(c, 12, 12, 3, false);
                break;
        }
        c.restore();
    }
}
