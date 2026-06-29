package com.animate.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

public class HsvColorWheelView extends View {
    private Paint huePaint;
    private Paint saturationPaint;
    private Paint selectorPaint;
    
    private float centerX;
    private float centerY;
    private float radius;
    
    private final float[] hsv = new float[]{0f, 1f, 1f};
    private OnColorChangeListener listener;

    public interface OnColorChangeListener {
        void onColorChanged(int color);
    }

    public HsvColorWheelView(Context context) {
        super(context);
        init();
    }

    public HsvColorWheelView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        huePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        saturationPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        
        selectorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        selectorPaint.setStyle(Paint.Style.STROKE);
        selectorPaint.setStrokeWidth(3f * getResources().getDisplayMetrics().density);
        selectorPaint.setColor(Color.WHITE);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        centerX = w / 2.0f;
        centerY = h / 2.0f;
        radius = Math.min(centerX, centerY) - selectorPaint.getStrokeWidth();

        int[] colors = new int[]{
                Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED
        };
        Shader sweepShader = new SweepGradient(centerX, centerY, colors, null);
        huePaint.setShader(sweepShader);

        Shader radialShader = new RadialGradient(centerX, centerY, radius, Color.WHITE, Color.TRANSPARENT, Shader.TileMode.CLAMP);
        saturationPaint.setShader(radialShader);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawCircle(centerX, centerY, radius, huePaint);
        canvas.drawCircle(centerX, centerY, radius, saturationPaint);

        double angleRad = Math.toRadians(hsv[0]);
        float r = hsv[1] * radius;
        float selX = centerX + (float) (r * Math.cos(angleRad));
        float selY = centerY - (float) (r * Math.sin(angleRad));

        selectorPaint.setColor(Color.BLACK);
        canvas.drawCircle(selX, selY, 8f * getResources().getDisplayMetrics().density, selectorPaint);
        selectorPaint.setColor(Color.WHITE);
        canvas.drawCircle(selX, selY, 7f * getResources().getDisplayMetrics().density, selectorPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                float dx = event.getX() - centerX;
                float dy = centerY - event.getY();
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                
                double angleRad = Math.atan2(dy, dx);
                if (angleRad < 0) {
                    angleRad += 2 * Math.PI;
                }
                hsv[0] = (float) Math.toDegrees(angleRad);
                hsv[1] = Math.min(1.0f, d / radius);
                
                invalidate();
                if (listener != null) {
                    listener.onColorChanged(Color.HSVToColor(hsv));
                }
                return true;
        }
        return super.onTouchEvent(event);
    }

    public void setColor(int color) {
        Color.colorToHSV(color, hsv);
        invalidate();
    }

    public void setBrightness(float value) {
        hsv[2] = value;
        invalidate();
        if (listener != null) {
            listener.onColorChanged(Color.HSVToColor(hsv));
        }
    }

    public float getBrightness() {
        return hsv[2];
    }

    public float[] getHsv() {
        return hsv;
    }

    public void setOnColorChangeListener(OnColorChangeListener listener) {
        this.listener = listener;
    }
}
