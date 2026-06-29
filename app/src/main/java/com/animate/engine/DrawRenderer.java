package com.animate.engine;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Matrix;

import java.util.List;

import com.animate.model.DrawingLayer;
import com.animate.model.Point;

public class DrawRenderer {
    private static final Paint sLayerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint sGridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public static void renderToCanvas(Canvas canvas, Paint paint, float screenDensity,
                                      Matrix viewportMatrix,
                                      List<DrawingLayer> layers, int documentColor, Point documentSize,
                                      boolean drawMinimal, DrawCanvas canvasView) {
        canvas.save();
        if (!drawMinimal) {
            canvas.concat(viewportMatrix);
        }

        // Draw page background
        paint.setColor(documentColor);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(0, 0, documentSize.x, documentSize.y, paint);
        paint.reset();

        // Find the current scale factor from matrix to keep stroke width consistent!
        float scale = 1f;
        if (!drawMinimal) {
            float[] values = new float[9];
            viewportMatrix.getValues(values);
            float scaleX = values[Matrix.MSCALE_X];
            float skewY = values[Matrix.MSKEW_Y];
            scale = (float) Math.sqrt(scaleX * scaleX + skewY * skewY);
        }

        // Draw a stroke for the page
        if (!drawMinimal) {
            paint.setColor(Color.GRAY);
            paint.setStrokeWidth(5 / scale);
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawRect(0, 0, documentSize.x, documentSize.y, paint);
            paint.reset();
        }

        // Clip all drawings to the document boundaries
        canvas.save();
        canvas.clipRect(0, 0, documentSize.x, documentSize.y);

        // Render recursive layers supporting Groups and Clipping Masks
        renderLayers(canvas, layers, 1.0f, documentSize);

        if (!drawMinimal && canvasView != null) {
            drawGrids(canvas, canvasView);
        }

        canvas.restore(); // Restore clipRect boundary
        canvas.restore(); // Restore matrix
    }

    private static void drawGrids(Canvas canvas, DrawCanvas canvasView) {
        if (canvasView.activeGrid == DrawCanvas.GridType.NONE) return;

        sGridPaint.reset();
        sGridPaint.setStyle(Paint.Style.STROKE);
        sGridPaint.setStrokeWidth(1.0f / canvasView.getScaleFactor());
        sGridPaint.setColor(Color.parseColor("#33888888"));

        float w = canvasView.documentSize.x;
        float h = canvasView.documentSize.y;
        float spacing = canvasView.gridSpacing;

        if (canvasView.activeGrid == DrawCanvas.GridType.SQUARE) {
            for (float y = 0; y <= h; y += spacing) {
                canvas.drawLine(0, y, w, y, sGridPaint);
            }
            for (float x = 0; x <= w; x += spacing) {
                canvas.drawLine(x, 0, x, h, sGridPaint);
            }
        } else if (canvasView.activeGrid == DrawCanvas.GridType.ISOMETRIC) {
            float isospacing = spacing * (float) Math.sqrt(3) / 2f;
            float diagLimit = (float) Math.hypot(w, h);
            for (float offset = -diagLimit; offset <= diagLimit; offset += spacing * 2) {
                float tan30 = (float) Math.tan(Math.toRadians(30));
                canvas.drawLine(0, offset, w, w * tan30 + offset, sGridPaint);
                canvas.drawLine(0, offset, w, -w * tan30 + offset, sGridPaint);
            }
        }

        // Draw pixel grid when zoomed in heavily
        if (canvasView.getScaleFactor() > 12f) {
            sGridPaint.setColor(Color.parseColor("#22888888"));
            sGridPaint.setStrokeWidth(0.5f / canvasView.getScaleFactor());
            for (int x = 0; x <= w; x++) {
                canvas.drawLine(x, 0, x, h, sGridPaint);
            }
            for (int y = 0; y <= h; y++) {
                canvas.drawLine(0, y, w, y, sGridPaint);
            }
        }

        // Draw safe area boundaries
        sGridPaint.setColor(Color.parseColor("#2200FF00")); // safe area action boundary
        canvas.drawRect(w * 0.1f, h * 0.1f, w * 0.9f, h * 0.9f, sGridPaint);
        canvas.drawRect(w * 0.05f, h * 0.05f, w * 0.95f, h * 0.95f, sGridPaint);

        // Draw center lines
        sGridPaint.setColor(Color.parseColor("#33FF0000"));
        canvas.drawLine(w / 2f, 0, w / 2f, h, sGridPaint);
        canvas.drawLine(0, h / 2f, w, h / 2f, sGridPaint);
    }

    private static void renderLayers(Canvas canvas, List<DrawingLayer> layers, float opacityMultiplier, Point docSize) {
        for (int i = 0; i < layers.size(); i++) {
            DrawingLayer layer = layers.get(i);
            if (!layer.isVisible()) continue;

            sLayerPaint.reset();
            sLayerPaint.setAntiAlias(true);
            sLayerPaint.setAlpha((int) (layer.getOpacity() * opacityMultiplier * 255));

            if (layer.isGroup()) {
                renderLayers(canvas, layer.getSubLayers(), layer.getOpacity() * opacityMultiplier, docSize);
            } else if (layer.isClippingMask() && i > 0) {
                DrawingLayer baseLayer = layers.get(i - 1);
                
                int saveCount = canvas.saveLayer(0, 0, docSize.x, docSize.y, null);
                canvas.drawBitmap(layer.getBitmap(), 0, 0, sLayerPaint);
                
                sLayerPaint.reset();
                sLayerPaint.setAntiAlias(true);
                sLayerPaint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
                canvas.drawBitmap(baseLayer.getBitmap(), 0, 0, sLayerPaint);
                canvas.restoreToCount(saveCount);
            } else {
                if (layer.getBitmap() != null) {
                    canvas.drawBitmap(layer.getBitmap(), 0, 0, sLayerPaint);
                }
            }
        }
    }
}
