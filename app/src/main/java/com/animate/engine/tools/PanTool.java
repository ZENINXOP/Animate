package com.animate.engine.tools;

import android.graphics.Matrix;
import android.graphics.PointF;
import android.view.MotionEvent;

import java.util.LinkedList;

import com.animate.model.DrawPath;
import com.animate.engine.DrawCanvas;

public class PanTool implements Tool {
    private static final float MIN_SCALE = 0.05f;
    private static final float MAX_SCALE = 20f;

    final DrawCanvas canvas;
    private final PointF touchDown = new PointF(0, 0);
    private final PointF previousFocus = new PointF();
    private float previousSpan;
    private float previousAngle;
    private boolean multiTouchActive;
    private boolean blockSingleTouchUntilUp;
    private final Matrix gestureMatrix = new Matrix();

    /**
     * Binds the tool to a DrawCanvas.
     *
     * @param canvas DrawCanvas to bind to the tool
     */
    public PanTool(DrawCanvas canvas) {
        this.canvas = canvas;
    }

    public LinkedList<DrawPath> getToolPaths() {
        return null;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getPointerCount() >= 2) {
            handleMultiTouch(event);
            return true;
        }

        int action = event.getActionMasked();
        if (blockSingleTouchUntilUp) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                blockSingleTouchUntilUp = false;
            }
            return true;
        }

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                touchDown.set(event.getX(), event.getY());
                break;

            case MotionEvent.ACTION_MOVE:
                float dx = event.getX() - touchDown.x;
                float dy = event.getY() - touchDown.y;
                canvas.viewportMatrix.postTranslate(dx, dy);
                touchDown.set(event.getX(), event.getY());
                break;
        }
        return true;
    }

    private void handleMultiTouch(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_POINTER_UP) {
            multiTouchActive = false;
            blockSingleTouchUntilUp = event.getPointerCount() - 1 < 2;
            return;
        }

        float focusX = (event.getX(0) + event.getX(1)) / 2f;
        float focusY = (event.getY(0) + event.getY(1)) / 2f;
        float deltaX = event.getX(1) - event.getX(0);
        float deltaY = event.getY(1) - event.getY(0);
        float span = (float) Math.hypot(deltaX, deltaY);
        float angle = (float) Math.toDegrees(Math.atan2(deltaY, deltaX));

        if (!multiTouchActive || action == MotionEvent.ACTION_POINTER_DOWN) {
            previousFocus.set(focusX, focusY);
            previousSpan = span;
            previousAngle = angle;
            multiTouchActive = true;
            blockSingleTouchUntilUp = true;
            return;
        }

        if (action != MotionEvent.ACTION_MOVE || previousSpan <= 0f || span <= 0f) {
            return;
        }

        float scaleFactor = span / previousSpan;
        float currentScale = canvas.getScaleFactor();
        scaleFactor = Math.max(MIN_SCALE / currentScale, Math.min(MAX_SCALE / currentScale, scaleFactor));
        float angleDelta = normalizeAngle(angle - previousAngle);

        gestureMatrix.setTranslate(-previousFocus.x, -previousFocus.y);
        gestureMatrix.postScale(scaleFactor, scaleFactor);
        gestureMatrix.postRotate(angleDelta);
        gestureMatrix.postTranslate(focusX, focusY);
        canvas.viewportMatrix.postConcat(gestureMatrix);

        previousFocus.set(focusX, focusY);
        previousSpan = span;
        previousAngle = angle;
    }

    private float normalizeAngle(float angle) {
        while (angle > 180f) angle -= 360f;
        while (angle < -180f) angle += 360f;
        return angle;
    }

    public void init() {
        multiTouchActive = false;
        blockSingleTouchUntilUp = false;
    }

    public boolean allowVersionBackup() {
        return false;
    }
}
