package com.animate.engine;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.LruCache;

public class StampGenerator {
    private static final int CACHE_SIZE = 32;
    private static final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(CACHE_SIZE) {
        @Override
        protected void entryRemoved(boolean evicted, String key, Bitmap oldValue, Bitmap newValue) {
            if (oldValue != null && !oldValue.isRecycled()) {
                oldValue.recycle();
            }
        }
    };

    public static Bitmap generateStamp(String name, int size) {
        String key = name + "_" + size;
        Bitmap cached = cache.get(key);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }

        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        bitmap.eraseColor(Color.TRANSPARENT);

        Paint paint = new Paint();
        paint.setAntiAlias(true);
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(size * 0.08f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);

        float cx = size / 2.0f;
        float cy = size / 2.0f;
        float radius = size * 0.4f;

        switch (name) {
            case "chain_link":
                // Interlocking chain link link: draw two rounded rectangles slightly offset or overlapped
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.12f);
                // Draw a horizontal rounded rect in the center
                float rw = size * 0.6f;
                float rh = size * 0.28f;
                RectF rect = new RectF(cx - rw/2, cy - rh/2, cx + rw/2, cy + rh/2);
                canvas.drawRoundRect(rect, rh/2, rh/2, paint);
                break;

            case "stitch_cross":
                // X stitch pattern
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.1f);
                canvas.drawLine(cx - radius, cy - radius, cx + radius, cy + radius, paint);
                canvas.drawLine(cx + radius, cy - radius, cx - radius, cy + radius, paint);
                break;

            case "stitch_line":
                // Simple dash stitch
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.12f);
                canvas.drawLine(cx - radius, cy, cx + radius, cy, paint);
                break;

            case "star_4pt":
                // 4-pointed star
                paint.setStyle(Paint.Style.FILL);
                Path path4 = new Path();
                path4.moveTo(cx, cy - radius);
                path4.quadTo(cx, cy, cx + radius, cy);
                path4.quadTo(cx, cy, cx, cy + radius);
                path4.quadTo(cx, cy, cx - radius, cy);
                path4.quadTo(cx, cy, cx, cy - radius);
                canvas.drawPath(path4, paint);
                break;

            case "star_6pt":
                // 6-pointed star
                paint.setStyle(Paint.Style.FILL);
                Path path6 = new Path();
                for (int i = 0; i < 6; i++) {
                    double angle = i * Math.PI / 3;
                    float r = (i % 2 == 0) ? radius : radius * 0.4f;
                    float x = (float) (cx + r * Math.cos(angle));
                    float y = (float) (cy + r * Math.sin(angle));
                    if (i == 0) path6.moveTo(x, y);
                    else path6.lineTo(x, y);
                }
                path6.close();
                canvas.drawPath(path6, paint);
                break;

            case "star_8pt":
                // 8-pointed star
                paint.setStyle(Paint.Style.FILL);
                Path path8 = new Path();
                for (int i = 0; i < 16; i++) {
                    double angle = i * Math.PI / 8;
                    float r = (i % 2 == 0) ? radius : radius * 0.25f;
                    float x = (float) (cx + r * Math.cos(angle));
                    float y = (float) (cy + r * Math.sin(angle));
                    if (i == 0) path8.moveTo(x, y);
                    else path8.lineTo(x, y);
                }
                path8.close();
                canvas.drawPath(path8, paint);
                break;

            case "dot_solid":
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, radius, paint);
                break;

            case "dot_hollow":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.12f);
                canvas.drawCircle(cx, cy, radius, paint);
                break;

            case "cross_ortho":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.1f);
                canvas.drawLine(cx, cy - radius, cx, cy + radius, paint);
                canvas.drawLine(cx - radius, cy, cx + radius, cy, paint);
                break;

            case "cross_diag":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.1f);
                canvas.drawLine(cx - radius * 0.7f, cy - radius * 0.7f, cx + radius * 0.7f, cy + radius * 0.7f, paint);
                canvas.drawLine(cx + radius * 0.7f, cy - radius * 0.7f, cx - radius * 0.7f, cy + radius * 0.7f, paint);
                break;

            case "hatching_parallel":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.06f);
                // Draw 4 parallel diagonal lines
                for (int i = -2; i <= 2; i++) {
                    float offset = i * size * 0.18f;
                    canvas.drawLine(cx - radius + offset, cy - radius - offset, cx + radius + offset, cy + radius - offset, paint);
                }
                break;

            case "hatching_cross":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.06f);
                // Draw cross hatching lines
                for (int i = -2; i <= 2; i++) {
                    float offset = i * size * 0.18f;
                    canvas.drawLine(cx - radius + offset, cy - radius - offset, cx + radius + offset, cy + radius - offset, paint);
                    canvas.drawLine(cx - radius + offset, cy + radius + offset, cx + radius + offset, cy - radius + offset, paint);
                }
                break;

            case "hatching_circular":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.06f);
                canvas.drawCircle(cx, cy, radius, paint);
                canvas.drawCircle(cx, cy, radius * 0.66f, paint);
                canvas.drawCircle(cx, cy, radius * 0.33f, paint);
                break;

            case "stripes_horiz":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.08f);
                // 3 horizontal stripes
                canvas.drawLine(cx - radius, cy - radius * 0.5f, cx + radius, cy - radius * 0.5f, paint);
                canvas.drawLine(cx - radius, cy, cx + radius, cy, paint);
                canvas.drawLine(cx - radius, cy + radius * 0.5f, cx + radius, cy + radius * 0.5f, paint);
                break;

            case "grid_square":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.06f);
                // Horizontal lines
                canvas.drawLine(cx - radius, cy - radius * 0.5f, cx + radius, cy - radius * 0.5f, paint);
                canvas.drawLine(cx - radius, cy + radius * 0.5f, cx + radius, cy + radius * 0.5f, paint);
                // Vertical lines
                canvas.drawLine(cx - radius * 0.5f, cy - radius, cx - radius * 0.5f, cy + radius, paint);
                canvas.drawLine(cx + radius * 0.5f, cy - radius, cx + radius * 0.5f, cy + radius, paint);
                break;

            case "houndstooth":
                paint.setStyle(Paint.Style.FILL);
                Path hound = new Path();
                hound.moveTo(cx - radius, cy - radius);
                hound.lineTo(cx, cy - radius);
                hound.lineTo(cx, cy);
                hound.lineTo(cx - radius, cy);
                hound.close();
                hound.moveTo(cx, cy);
                hound.lineTo(cx + radius, cy - radius);
                hound.lineTo(cx + radius, cy);
                hound.lineTo(cx, cy + radius);
                hound.close();
                canvas.drawPath(hound, paint);
                break;

            case "speed_lines":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.05f);
                // Radiating lines from left to right
                canvas.drawLine(cx - radius, cy - radius * 0.3f, cx + radius, cy - radius * 0.6f, paint);
                canvas.drawLine(cx - radius, cy, cx + radius * 0.8f, cy, paint);
                canvas.drawLine(cx - radius, cy + radius * 0.3f, cx + radius, cy + radius * 0.6f, paint);
                break;

            case "flash_bolt":
                paint.setStyle(Paint.Style.FILL);
                Path bolt = new Path();
                bolt.moveTo(cx + radius * 0.2f, cy - radius);
                bolt.lineTo(cx - radius * 0.5f, cy + radius * 0.1f);
                bolt.lineTo(cx, cy + radius * 0.1f);
                bolt.lineTo(cx - radius * 0.2f, cy + radius);
                bolt.lineTo(cx + radius * 0.5f, cy - radius * 0.1f);
                bolt.lineTo(cx, cy - radius * 0.1f);
                bolt.close();
                canvas.drawPath(bolt, paint);
                break;

            case "wedge_shape":
                paint.setStyle(Paint.Style.FILL);
                Path wedge = new Path();
                wedge.moveTo(cx, cy - radius);
                wedge.lineTo(cx + radius * 0.7f, cy + radius);
                wedge.lineTo(cx - radius * 0.7f, cy + radius);
                wedge.close();
                canvas.drawPath(wedge, paint);
                break;

            case "lace_scallop":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.08f);
                // Scallop pattern along horizontal center line
                RectF oval = new RectF(cx - radius, cy - radius, cx, cy);
                canvas.drawArc(oval, 180, 180, false, paint);
                RectF oval2 = new RectF(cx, cy - radius, cx + radius, cy);
                canvas.drawArc(oval2, 180, 180, false, paint);
                canvas.drawLine(cx - radius, cy, cx + radius, cy, paint);
                break;

            case "ripple_wave":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.08f);
                Path wave = new Path();
                wave.moveTo(cx - radius, cy);
                wave.quadTo(cx - radius * 0.5f, cy - radius * 0.5f, cx, cy);
                wave.quadTo(cx + radius * 0.5f, cy + radius * 0.5f, cx + radius, cy);
                canvas.drawPath(wave, paint);
                break;

            case "tube_shape":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.08f);
                // Draw top/bottom borders of a horizontal tube plus some shading inside
                canvas.drawLine(cx - radius, cy - radius * 0.5f, cx + radius, cy - radius * 0.5f, paint);
                canvas.drawLine(cx - radius, cy + radius * 0.5f, cx + radius, cy + radius * 0.5f, paint);
                paint.setAlpha(120);
                paint.setStrokeWidth(size * 0.04f);
                canvas.drawLine(cx - radius, cy, cx + radius, cy, paint);
                break;

            case "pile_lines":
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(size * 0.04f);
                // Draw multiple thin perpendicular/radiating bristle lines
                for (int i = -3; i <= 3; i++) {
                    float offset = i * size * 0.12f;
                    canvas.drawLine(cx + offset, cy - radius, cx + offset * 0.5f, cy + radius, paint);
                }
                break;

            default:
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, radius, paint);
                break;
        }

        cache.put(key, bitmap);
        return bitmap;
    }
}
