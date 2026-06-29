package com.animate.engine;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.animate.io.SVGFileHandler;
import com.animate.model.DrawingLayer;
import com.animate.model.Point;
import com.animate.model.ToolType;
import com.animate.engine.tools.Tool;
import com.animate.engine.tools.PaintTool;
import com.animate.engine.tools.EraserTool;
import com.animate.engine.tools.PanTool;
import com.animate.engine.tools.SelectionTool;
import com.animate.engine.tools.TransformTool;
import com.animate.engine.tools.ShapeTool;
import com.animate.engine.tools.FillTool;
import com.animate.engine.tools.GradientTool;
import com.animate.engine.tools.TextTool;

public final class DrawCanvas extends View {

    public final Paint paint = new Paint();
    public final android.graphics.Matrix viewportMatrix = new android.graphics.Matrix();
    public final HistoryManager historyManager = new HistoryManager();
    public final Point documentSize = new Point(0, 0);
    public final PaintTool paintTool = new PaintTool(this);
    public final EraserTool eraserTool = new EraserTool(this);
    public final PanTool panTool = new PanTool(this);
    public final SelectionTool selectionTool = new SelectionTool(this);
    public final TransformTool transformTool = new TransformTool(this);
    public final ShapeTool shapeTool = new ShapeTool(this);
    public final FillTool fillTool = new FillTool(this);
    public final GradientTool gradientTool = new GradientTool(this);
    public final TextTool textTool = new TextTool(this);
    private final SVGFileHandler svgHelper = new SVGFileHandler(this);
    
    // Raster Layer System
    public final List<DrawingLayer> layers = new ArrayList<>();
    private DrawingLayer activeLayer;
    public SelectionManager selectionManager;
    public SymmetryManager symmetryManager;
    public RulerManager rulerManager;

    private final android.view.GestureDetector gestureDetector = new android.view.GestureDetector(getContext(), new android.view.GestureDetector.SimpleOnGestureListener() {
        @Override
        public boolean onDoubleTap(@NonNull MotionEvent e) {
            centerDocument();
            return true;
        }
    });

    public int documentColor = Color.WHITE;
    private ToolType tool = ToolType.NONE;

    private boolean drawMinimal = false;
    private OnCanvasUpdateListener updateListener;

    public DrawCanvas(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setFocusable(true);
        setFocusableInTouchMode(true);
        
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
        documentSize.set(
                Float.parseFloat(prefs.getString("documentWidth", "1000")),
                Float.parseFloat(prefs.getString("documentHeight", "1000"))
        );
        initDefaultLayer();
    }

    public DrawCanvas(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public DrawCanvas(Context context) {
        this(context, null, 0);
    }

    public void initDefaultLayer() {
        for (DrawingLayer layer : layers) {
            layer.recycle();
        }
        layers.clear();

        int width = (int) documentSize.x;
        int height = (int) documentSize.y;
        if (width <= 0) width = 1000;
        if (height <= 0) height = 1000;

        DrawingLayer defaultLayer = new DrawingLayer(java.util.UUID.randomUUID().toString(), "Layer 1", width, height);
        layers.add(defaultLayer);
        activeLayer = defaultLayer;
        
        selectionManager = new SelectionManager(width, height);
        symmetryManager = new SymmetryManager(width, height);
        rulerManager = new RulerManager(width, height);
        
        historyManager.saveInitialState(layers);
    }

    public void setOnCanvasUpdateListener(OnCanvasUpdateListener listener) {
        this.updateListener = listener;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        centerDocument();
    }

    public void centerDocument() {
        viewportMatrix.reset();
        float scale = 0.8f * Math.min(
                getWidth() / documentSize.x,
                getHeight() / documentSize.y
        );
        viewportMatrix.postScale(scale, scale);
        float dx = (getWidth() - documentSize.x * scale) / 2;
        float dy = (getHeight() - documentSize.y * scale) / 2;
        viewportMatrix.postTranslate(dx, dy);
        invalidate();
    }

    public void saveFile(Uri uri) throws IOException {
        svgHelper.createSVG();
        svgHelper.writeFile(Objects.requireNonNull(getContext().getContentResolver().openOutputStream(uri, "wt")));
    }

    @SuppressLint("DefaultLocale")
    public void loadFile(Uri uri) throws IOException {
        initDefaultLayer();
        svgHelper.loadFile(getContext().getContentResolver().openInputStream(uri));
        if (getTool() != null) getTool().init();
        centerDocument();
        historyManager.saveInitialState(layers);

        SharedPreferences.Editor editor = PreferenceManager.getDefaultSharedPreferences(getContext()).edit();
        editor.putString("documentWidth", String.format("%d", (int) documentSize.x));
        editor.putString("documentHeight", String.format("%d", (int) documentSize.y));
        editor.apply();
    }

    public void loadFileFromContent(String content) {
        initDefaultLayer();
        svgHelper.parseFile(content);
        if (getTool() != null) getTool().init();
        centerDocument();
        historyManager.saveInitialState(layers);
    }

    public String getSVGString() {
        return svgHelper.getSVGString();
    }

    private boolean isMultiTouchGesture = false;

    public boolean canUndo() {
        return historyManager.canUndo();
    }

    public boolean canRedo() {
        return historyManager.canRedo();
    }

    public void cancelCurrentStroke() {
        if (tool == ToolType.PAINT || tool == ToolType.ERASER) {
            historyManager.reRender(layers);
        } else if (tool == ToolType.SELECT) {
            selectionTool.init();
        }
        fillTool.cancelPendingFill();
        postInvalidate();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        gestureDetector.onTouchEvent(event);
        int action = event.getActionMasked();

        if (action == MotionEvent.ACTION_DOWN) {
            isMultiTouchGesture = false;
        }

        if (event.getPointerCount() >= 2) {
            if (!isMultiTouchGesture) {
                isMultiTouchGesture = true;
                cancelCurrentStroke();
            }
            panTool.onTouchEvent(event);
            postInvalidate();
            return true;
        }

        if (isMultiTouchGesture) {
            panTool.onTouchEvent(event);
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                isMultiTouchGesture = false;
            }
            return true;
        }

        if (rulerManager != null && rulerManager.getType() != RulerManager.Type.NONE) {
            Point mapped = mapPoint(event.getX(), event.getY());
            MotionEvent mappedEvent = MotionEvent.obtain(
                    event.getDownTime(), event.getEventTime(), event.getAction(),
                    mapped.x, mapped.y, event.getMetaState());
            boolean handled = rulerManager.handleTouchEvent(mappedEvent, getScaleFactor());
            mappedEvent.recycle();
            if (handled) {
                invalidate();
                return true;
            }
        }

        Point mapped = mapPoint(event.getX(), event.getY());
        boolean inBounds = mapped.x >= 0 && mapped.x < documentSize.x &&
                           mapped.y >= 0 && mapped.y < documentSize.y;

        // For ACTION_DOWN, require in-bounds. For MOVE/UP, always pass to tool
        // so strokes don't cut off when finger moves fast outside canvas
        if (!inBounds && event.getAction() == MotionEvent.ACTION_DOWN) {
            return true;
        }

        // Pass original view-space event to tools; they call mapPoint() internally
        if (tool == ToolType.NONE || !Objects.requireNonNull(getTool()).onTouchEvent(event)) {
            return false;
        } else {
            postInvalidate();
            return true;
        }
    }

    public void undo() {
        historyManager.undo(layers);
        postInvalidate();
        if (tool == ToolType.ERASER) getTool().init();
    }

    public void redo() {
        historyManager.redo(layers);
        postInvalidate();
        if (tool == ToolType.ERASER) getTool().init();
    }

    public Bitmap toBitmap() {
        Bitmap bitmap = Bitmap.createBitmap((int) this.documentSize.x, (int) this.documentSize.y, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        this.drawMinimal = true;
        this.draw(canvas);
        this.drawMinimal = false;
        return bitmap;
    }

    public Tool getTool() {
        if (tool == null) return null;
        switch (tool) {
            case NONE:
                return null;
            case PAINT:
                return paintTool;
            case ERASER:
                return eraserTool;
            case PAN:
                return panTool;
            case SELECT:
                return selectionTool;
            case TRANSFORM:
                return transformTool;
            case SHAPE:
                return shapeTool;
            case FILL:
                return fillTool;
            case GRADIENT:
                return gradientTool;
            case TEXT:
                return textTool;
        }
        return null;
    }

    public void setTool(ToolType tool) {
        if (this.tool == ToolType.SELECT && tool != ToolType.SELECT) {
            selectionTool.commitSelection();
        }
        if (this.tool == ToolType.TRANSFORM && tool != ToolType.TRANSFORM) {
            transformTool.commitTransform();
        }
        if (this.tool == ToolType.TEXT && tool != ToolType.TEXT) {
            textTool.bakeText();
        }
        this.tool = tool;
        if (tool != ToolType.NONE && getTool() != null) {
            getTool().init();
        }
        postInvalidate();
    }

    public ToolType getToolType() {
        return tool;
    }

    public enum GridType {
        NONE, SQUARE, ISOMETRIC
    }
    public GridType activeGrid = GridType.NONE;
    public int gridSpacing = 50;
    public boolean snapToGrid = false;

    public Point mapPoint(float x, float y) {
        android.graphics.Matrix inverse = new android.graphics.Matrix();
        viewportMatrix.invert(inverse);
        float[] pts = {x, y};
        inverse.mapPoints(pts);
        
        float mx = pts[0];
        float my = pts[1];
        if (snapToGrid && activeGrid == GridType.SQUARE) {
            mx = Math.round(mx / gridSpacing) * gridSpacing;
            my = Math.round(my / gridSpacing) * gridSpacing;
        }
        return new Point(mx, my);
    }

    public float getScaleFactor() {
        float[] values = new float[9];
        viewportMatrix.getValues(values);
        float scaleX = values[android.graphics.Matrix.MSCALE_X];
        float skewY = values[android.graphics.Matrix.MSKEW_Y];
        return (float) Math.sqrt(scaleX * scaleX + skewY * skewY);
    }

    public Point getPosition() {
        float[] values = new float[9];
        viewportMatrix.getValues(values);
        return new Point(values[android.graphics.Matrix.MTRANS_X], values[android.graphics.Matrix.MTRANS_Y]);
    }

    public DrawingLayer getActiveLayer() {
        return activeLayer;
    }

    public void setActiveLayer(DrawingLayer activeLayer) {
        this.activeLayer = activeLayer;
        invalidate();
    }

    public List<DrawingLayer> getLayers() {
        return layers;
    }

    public void addLayer() {
        if (layers.size() >= 8) return;
        String id = java.util.UUID.randomUUID().toString();
        String name = "Layer " + (layers.size() + 1);
        DrawingLayer layer = new DrawingLayer(id, name, (int) documentSize.x, (int) documentSize.y);
        layers.add(layer);
        activeLayer = layer;
        invalidate();
    }

    public void addLayerWithBitmap(Bitmap importedBmp) {
        if (layers.size() >= 8) return;
        String id = java.util.UUID.randomUUID().toString();
        String name = "Layer " + (layers.size() + 1);
        DrawingLayer layer = new DrawingLayer(id, name, (int) documentSize.x, (int) documentSize.y);
        Canvas c = layer.getCanvas();
        if (c != null && importedBmp != null) {
            android.graphics.RectF dstRect = new android.graphics.RectF(0, 0, documentSize.x, documentSize.y);
            android.graphics.RectF srcRect = new android.graphics.RectF(0, 0, importedBmp.getWidth(), importedBmp.getHeight());
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.setRectToRect(srcRect, dstRect, android.graphics.Matrix.ScaleToFit.CENTER);
            c.drawBitmap(importedBmp, m, null);
        }
        layers.add(layer);
        activeLayer = layer;
        invalidate();
    }

    public void deleteLayer(DrawingLayer layer) {
        if (layers.size() <= 1) return;
        layers.remove(layer);
        layer.recycle();
        if (activeLayer == layer) {
            activeLayer = layers.get(layers.size() - 1);
        }
        historyManager.reRender(layers);
        invalidate();
    }

    // Canvas Navigation Helpers
    public void rotateCanvas(float degrees) {
        viewportMatrix.postRotate(degrees, getWidth() / 2f, getHeight() / 2f);
        invalidate();
    }

    public void zoomCanvas(float factor) {
        viewportMatrix.postScale(factor, factor, getWidth() / 2f, getHeight() / 2f);
        invalidate();
    }

    public void mirrorCanvas() {
        viewportMatrix.postScale(-1, 1, getWidth() / 2f, getHeight() / 2f);
        invalidate();
    }

    public void flipCanvas() {
        viewportMatrix.postScale(1, -1, getWidth() / 2f, getHeight() / 2f);
        invalidate();
    }

    public void resetView() {
        centerDocument();
    }

    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float screenDensity = getResources().getDisplayMetrics().density;
        if (updateListener != null) {
            updateListener.onCanvasUpdated();
        }

        DrawRenderer.renderToCanvas(canvas, paint, screenDensity, viewportMatrix,
                layers, documentColor, documentSize,
                drawMinimal, this);

        if (!drawMinimal && selectionManager != null && selectionManager.hasSelection()) {
            canvas.save();
            canvas.concat(viewportMatrix);
            paint.reset();
            paint.setAntiAlias(true);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f / getScaleFactor());
            
            // Static selection outline (no continuous redraw for performance)
            paint.setColor(Color.parseColor("#0088FF"));
            paint.setPathEffect(new android.graphics.DashPathEffect(new float[]{8, 8}, 0));
            canvas.drawPath(selectionManager.getSelectionPath(), paint);
            canvas.restore();
        }

        if (!drawMinimal && getTool() == selectionTool) {
            canvas.save();
            canvas.concat(viewportMatrix);
            selectionTool.drawSelection(canvas, paint);
            canvas.restore();
        }

        if (!drawMinimal && getTool() == transformTool) {
            canvas.save();
            canvas.concat(viewportMatrix);
            transformTool.drawSelection(canvas, paint);
            canvas.restore();
        }

        if (!drawMinimal && getTool() == shapeTool) {
            canvas.save();
            canvas.concat(viewportMatrix);
            shapeTool.drawSelection(canvas, paint);
            canvas.restore();
        }

        if (!drawMinimal && getTool() == gradientTool) {
            canvas.save();
            canvas.concat(viewportMatrix);
            gradientTool.drawSelection(canvas, paint);
            canvas.restore();
        }

        if (!drawMinimal && getTool() == textTool) {
            canvas.save();
            canvas.concat(viewportMatrix);
            textTool.drawSelection(canvas, paint);
            canvas.restore();
        }

        if (!drawMinimal && symmetryManager != null) {
            canvas.save();
            canvas.concat(viewportMatrix);
            symmetryManager.drawSymmetryGuides(canvas, paint, getScaleFactor());
            canvas.restore();
        }

        if (!drawMinimal && rulerManager != null) {
            canvas.save();
            canvas.concat(viewportMatrix);
            rulerManager.drawRulerGuides(canvas, paint, getScaleFactor());
            canvas.restore();
        }
    }
}
