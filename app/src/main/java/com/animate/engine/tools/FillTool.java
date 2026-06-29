package com.animate.engine.tools;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Matrix;
import android.util.Log;
import android.view.MotionEvent;

import androidx.preference.PreferenceManager;

import java.util.LinkedList;

import com.animate.engine.DrawCanvas;
import com.animate.engine.DrawRenderer;
import com.animate.engine.NativeLib;
import com.animate.model.DrawingCommand;
import com.animate.model.DrawingLayer;
import com.animate.model.Point;

public class FillTool implements Tool {
    private final DrawCanvas canvas;

    // Fill settings
    private int tolerance = 20;
    private boolean contiguous = true;
    private boolean fillWholeLayer = false;
    private boolean fillSelection = false;

    // Fill styles
    private boolean patternEnabled = false;
    private Bitmap patternBitmap = null;

    private boolean gradientEnabled = false;
    private android.graphics.Shader fillShader = null; // linear/radial gradient shader

    private int fillColor = Color.BLUE;

    public FillTool(DrawCanvas canvas) {
        this.canvas = canvas;
    }

    public int getTolerance() { return tolerance; }
    public void setTolerance(int tolerance) { this.tolerance = tolerance; }

    public boolean isContiguous() { return contiguous; }
    public void setContiguous(boolean contiguous) { this.contiguous = contiguous; }

    public boolean isFillWholeLayer() { return fillWholeLayer; }
    public void setFillWholeLayer(boolean fillWholeLayer) { this.fillWholeLayer = fillWholeLayer; }

    public boolean isFillSelection() { return fillSelection; }
    public void setFillSelection(boolean fillSelection) { this.fillSelection = fillSelection; }

    public boolean isPatternEnabled() { return patternEnabled; }
    public void setPatternEnabled(boolean patternEnabled) { this.patternEnabled = patternEnabled; }

    public Bitmap getPatternBitmap() { return patternBitmap; }
    public void setPatternBitmap(Bitmap patternBitmap) { this.patternBitmap = patternBitmap; }

    public boolean isGradientEnabled() { return gradientEnabled; }
    public void setGradientEnabled(boolean gradientEnabled) { this.gradientEnabled = gradientEnabled; }

    public android.graphics.Shader getFillShader() { return fillShader; }
    public void setFillShader(android.graphics.Shader fillShader) { this.fillShader = fillShader; }

    public int getFillColor() { return fillColor; }
    public void setFillColor(int fillColor) { this.fillColor = fillColor; }

    @Override
    public LinkedList<com.animate.model.DrawPath> getToolPaths() {
        return null;
    }

    private boolean pendingFill = false;
    private float pendingX, pendingY;

    public void init() {
        pendingFill = false;
    }

    public void cancelPendingFill() {
        pendingFill = false;
    }

    public boolean onTouchEvent(MotionEvent event) {
        DrawingLayer activeLayer = canvas.getActiveLayer();
        if (activeLayer == null || activeLayer.isLocked() || !activeLayer.isVisible()) {
            return false;
        }

        int action = event.getActionMasked();

        if (action == MotionEvent.ACTION_DOWN) {
            Point mapped = canvas.mapPoint(event.getX(), event.getY());
            pendingX = mapped.x;
            pendingY = mapped.y;
            pendingFill = true;
            return true;
        }

        if (action == MotionEvent.ACTION_UP && pendingFill) {
            Point mapped = new Point(pendingX, pendingY);
            pendingFill = false;
            executeFill(activeLayer, mapped);
            canvas.invalidate();
            return true;
        }

        if (action == MotionEvent.ACTION_CANCEL) {
            pendingFill = false;
            return true;
        }

        return false;
    }

    private void executeFill(DrawingLayer layer, Point mapped) {
        int w = layer.getBitmap().getWidth();
        int h = layer.getBitmap().getHeight();

        fillColor = PreferenceManager.getDefaultSharedPreferences(canvas.getContext())
                .getInt("strokeColor", Color.BLACK);

        final Bitmap beforeState = Bitmap.createBitmap(layer.getBitmap());
        final String layerId = layer.getId();

        Canvas c = layer.getCanvas();
        c.save();

        // 1. Set clipping path if selection is active
        boolean hasSelection = canvas.selectionManager != null && canvas.selectionManager.hasSelection();
        if (hasSelection) {
            c.clipPath(canvas.selectionManager.getSelectionPath());
        }

        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (patternEnabled && patternBitmap != null) {
            fillPaint.setShader(new android.graphics.BitmapShader(patternBitmap, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT));
        } else if (gradientEnabled && fillShader != null) {
            fillPaint.setShader(fillShader);
        } else {
            fillPaint.setColor(fillColor);
        }

        if (fillWholeLayer || (fillSelection && hasSelection)) {
            // Fill entire clip/bounds
            c.drawRect(0, 0, w, h, fillPaint);
        } else {
            // Contiguous or global flood fill based on touched coordinate
            int startX = (int) mapped.x;
            int startY = (int) mapped.y;
            if (startX >= 0 && startX < w && startY >= 0 && startY < h) {
                // Build a composite reference bitmap using the official DrawRenderer
                Bitmap refBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas refCanvas = new Canvas(refBitmap);
                Paint refPaint = new Paint();
                DrawRenderer.renderToCanvas(refCanvas, refPaint, 1.0f, new Matrix(),
                        canvas.getLayers(), canvas.documentColor, canvas.documentSize, true, canvas);

                int colorToBeReplaced = refBitmap.getPixel(startX, startY);
                Log.d("FillTool", "executeFill: w=" + w + ", h=" + h + ", startX=" + startX + ", startY=" + startY 
                        + ", colorToBeReplaced=" + Integer.toHexString(colorToBeReplaced) + ", tolerance=" + tolerance 
                        + ", contiguous=" + contiguous);

                Bitmap mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                int[] maskPixels = new int[w * h];

                if (!contiguous) {
                    // Global non-contiguous fill (pure Java implementation)
                    int[] refPixels = new int[w * h];
                    refBitmap.getPixels(refPixels, 0, w, 0, 0, w, h);
                    
                    float colorToleranceThreshold = 510f * tolerance / 100f;
                    float colorToleranceThresholdSquared = colorToleranceThreshold * colorToleranceThreshold;
                    
                    int refRed = Color.red(colorToBeReplaced);
                    int refGreen = Color.green(colorToBeReplaced);
                    int refBlue = Color.blue(colorToBeReplaced);
                    int refAlpha = Color.alpha(colorToBeReplaced);
                    
                    int matchCount = 0;
                    for (int i = 0; i < w * h; i++) {
                        int pixel = refPixels[i];
                        if (pixel == colorToBeReplaced) {
                            maskPixels[i] = 0xFFFFFFFF;
                            matchCount++;
                        } else if (colorToleranceThreshold > 0) {
                            int rDiff = Color.red(pixel) - refRed;
                            int gDiff = Color.green(pixel) - refGreen;
                            int bDiff = Color.blue(pixel) - refBlue;
                            int aDiff = Color.alpha(pixel) - refAlpha;
                            if (rDiff * rDiff + gDiff * gDiff + bDiff * bDiff + aDiff * aDiff <= colorToleranceThresholdSquared) {
                                maskPixels[i] = 0xFFFFFFFF;
                                matchCount++;
                            }
                        }
                    }
                    Log.d("FillTool", "executeFill (non-contiguous): matched " + matchCount + " pixels");
                    mask.setPixels(maskPixels, 0, w, 0, 0, w, h);
                } else {
                    // Contiguous scanline fill using JavaFillAlgorithm (from Catrobat/Paintroid)
                    float colorToleranceThreshold = 510f * tolerance / 100f;
                    JavaFillAlgorithm fillAlgorithm = new JavaFillAlgorithm();
                    fillAlgorithm.setParameters(refBitmap, new android.graphics.Point(startX, startY), colorToBeReplaced, colorToleranceThreshold);
                    fillAlgorithm.performFilling();
                    boolean[][] filledPixels = fillAlgorithm.getFilledPixels();

                    int matchCount = 0;
                    for (int y = 0; y < h; y++) {
                        int rowOffset = y * w;
                        for (int x = 0; x < w; x++) {
                            if (filledPixels[y][x]) {
                                maskPixels[rowOffset + x] = 0xFFFFFFFF;
                                matchCount++;
                            }
                        }
                    }
                    Log.d("FillTool", "executeFill (contiguous): matched " + matchCount + " pixels");
                    mask.setPixels(maskPixels, 0, w, 0, 0, w, h);
                }

                refBitmap.recycle();

                // Build output fill bitmap
                Bitmap fillBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas fc = new Canvas(fillBmp);
                fc.drawRect(0, 0, w, h, fillPaint);

                // Apply mask to fillBmp using DST_IN
                Bitmap resultBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas rc = new Canvas(resultBmp);
                rc.drawBitmap(fillBmp, 0, 0, null);
                
                Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                maskPaint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
                rc.drawBitmap(mask, 0, 0, maskPaint);

                // Draw result back on active layer canvas
                c.drawBitmap(resultBmp, 0, 0, null);

                // Recycle local bitmaps
                mask.recycle();
                fillBmp.recycle();
                resultBmp.recycle();
            }
        }

        c.restore();

        final Bitmap afterState = Bitmap.createBitmap(layer.getBitmap());
        DrawingCommand cmd = new DrawingCommand() {
            @Override
            public String getLayerId() {
                return layerId;
            }
            @Override
            public void execute(Canvas canvas) {
                Paint p = new Paint();
                p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC));
                canvas.drawBitmap(afterState, 0, 0, p);
            }
            @Override
            public void execute(DrawingLayer layer) {
                execute(layer.getCanvas());
            }
            @Override
            public String getName() {
                return "Bucket Fill";
            }
        };
        canvas.historyManager.saveCommand(cmd);
    }

    public void drawSelection(Canvas c, Paint paint) {}

    public boolean allowVersionBackup() {
        return false;
    }
}
