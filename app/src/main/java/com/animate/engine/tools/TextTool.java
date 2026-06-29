package com.animate.engine.tools;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.view.MotionEvent;

import java.util.LinkedList;

import com.animate.engine.DrawCanvas;
import com.animate.model.DrawingCommand;
import com.animate.model.DrawingLayer;
import com.animate.model.Point;

public class TextTool implements Tool {
    private final DrawCanvas canvas;

    // Text properties
    private String text = "Double tap to edit text";
    private float fontSize = 48f;
    private String fontFamily = "sans-serif";
    private boolean bold = false;
    private boolean italic = false;
    private boolean underline = false;
    private float letterSpacing = 0.0f; // ems
    private float lineHeight = 1.0f; // multiplier
    private int textColor = Color.BLACK;

    // Transforms
    private float posX = 100;
    private float posY = 200;
    private float rotationAngle = 0;
    private float scale = 1.0f;

    // Gesture tracking
    private Point dragDown = new Point(0, 0);
    private boolean isDragging = false;
    private int activeHandleIndex = -1; // -1: body move, 0: rotation, 1: scale

    public TextTool(DrawCanvas canvas) {
        this.canvas = canvas;
        // Default position in center
        this.posX = canvas.documentSize.x / 2f;
        this.posY = canvas.documentSize.y / 2f;
    }

    public String getText() { return text; }
    public void setText(String text) {
        this.text = text;
        canvas.invalidate();
    }

    public float getFontSize() { return fontSize; }
    public void setFontSize(float fontSize) {
        this.fontSize = fontSize;
        canvas.invalidate();
    }

    public String getFontFamily() { return fontFamily; }
    public void setFontFamily(String fontFamily) {
        this.fontFamily = fontFamily;
        canvas.invalidate();
    }

    public boolean isBold() { return bold; }
    public void setBold(boolean bold) {
        this.bold = bold;
        canvas.invalidate();
    }

    public boolean isItalic() { return italic; }
    public void setItalic(boolean italic) {
        this.italic = italic;
        canvas.invalidate();
    }

    public boolean isUnderline() { return underline; }
    public void setUnderline(boolean underline) {
        this.underline = underline;
        canvas.invalidate();
    }

    public float getLetterSpacing() { return letterSpacing; }
    public void setLetterSpacing(float letterSpacing) {
        this.letterSpacing = letterSpacing;
        canvas.invalidate();
    }

    public float getLineHeight() { return lineHeight; }
    public void setLineHeight(float lineHeight) {
        this.lineHeight = lineHeight;
        canvas.invalidate();
    }

    public int getTextColor() { return textColor; }
    public void setTextColor(int textColor) {
        this.textColor = textColor;
        canvas.invalidate();
    }

    @Override
    public LinkedList<com.animate.model.DrawPath> getToolPaths() {
        return null;
    }

    public void init() {
        isDragging = false;
        activeHandleIndex = -1;
    }

    public boolean onTouchEvent(MotionEvent event) {
        DrawingLayer activeLayer = canvas.getActiveLayer();
        if (activeLayer == null || activeLayer.isLocked()) {
            return false;
        }

        int action = event.getActionMasked();
        Point mapped = canvas.mapPoint(event.getX(), event.getY());

        // Simple double tap detection
        if (action == MotionEvent.ACTION_DOWN && event.getButtonState() == 0) {
            // Check double tap manually
            long clickTime = System.currentTimeMillis();
            // ... standard double tap can trigger text edit modal ...
        }

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                dragDown.set(mapped.x, mapped.y);
                activeHandleIndex = getHitHandle(mapped);
                isDragging = true;
                break;

            case MotionEvent.ACTION_MOVE:
                if (isDragging) {
                    float dx = mapped.x - dragDown.x;
                    float dy = mapped.y - dragDown.y;

                    if (activeHandleIndex == -1) {
                        // Move text position
                        posX += dx;
                        posY += dy;
                    } else if (activeHandleIndex == 0) {
                        // Rotate text
                        double currentAngle = Math.toDegrees(Math.atan2(mapped.y - posY, mapped.x - posX));
                        rotationAngle = (float) (currentAngle - 90);
                    } else if (activeHandleIndex == 1) {
                        // Scale text
                        float currentDist = (float) Math.hypot(mapped.x - posX, mapped.y - posY);
                        float initialDist = (float) Math.hypot(dragDown.x - posX, dragDown.y - posY);
                        if (initialDist > 0) {
                            scale *= (currentDist / initialDist);
                        }
                    }

                    dragDown.set(mapped.x, mapped.y);
                    canvas.invalidate();
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                isDragging = false;
                activeHandleIndex = -1;
                break;
        }
        return true;
    }

    private int getHitHandle(Point pt) {
        float factor = canvas.getScaleFactor();
        float toleranceRadius = 30f / factor;

        // Rotation handle (placed 60px above text center)
        float rx = posX;
        float ry = posY - 80 * scale;
        if (Math.hypot(pt.x - rx, pt.y - ry) < toleranceRadius) {
            return 0;
        }

        // Scale handle (placed 80px right of text center)
        float sx = posX + 100 * scale;
        float sy = posY;
        if (Math.hypot(pt.x - sx, pt.y - sy) < toleranceRadius) {
            return 1;
        }

        return -1;
    }

    public void bakeText() {
        DrawingLayer activeLayer = canvas.getActiveLayer();
        if (activeLayer == null || activeLayer.isLocked()) return;

        final Bitmap beforeState = Bitmap.createBitmap(activeLayer.getBitmap());
        final String layerId = activeLayer.getId();

        Canvas c = activeLayer.getCanvas();
        c.save();
        if (canvas.selectionManager != null && canvas.selectionManager.hasSelection()) {
            c.clipPath(canvas.selectionManager.getSelectionPath());
        }

        drawTextInternal(c);
        c.restore();

        final Bitmap afterState = Bitmap.createBitmap(activeLayer.getBitmap());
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
                return "Add Text";
            }
        };
        canvas.historyManager.saveCommand(cmd);
        canvas.invalidate();
    }

    public void drawSelection(Canvas c, Paint paint) {
        // Render text preview
        drawTextInternal(c);

        // Draw helper bounding outline circles
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f / canvas.getScaleFactor());
        paint.setColor(Color.parseColor("#4488FF"));

        float factor = canvas.getScaleFactor();

        // Rotation line
        c.drawLine(posX, posY, posX, posY - 80 * scale, paint);

        // Handles
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        c.drawCircle(posX, posY - 80 * scale, 8f / factor, paint); // rotation circle
        c.drawCircle(posX + 100 * scale, posY, 8f / factor, paint); // scaling circle

        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.parseColor("#4488FF"));
        c.drawCircle(posX, posY - 80 * scale, 8f / factor, paint);
        c.drawCircle(posX + 100 * scale, posY, 8f / factor, paint);
    }

    private void drawTextInternal(Canvas c) {
        c.save();
        c.translate(posX, posY);
        c.rotate(rotationAngle);
        c.scale(scale, scale);

        TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setTextSize(fontSize);
        textPaint.setColor(textColor);
        textPaint.setLetterSpacing(letterSpacing);
        textPaint.setUnderlineText(underline);

        int style = Typeface.NORMAL;
        if (bold && italic) style = Typeface.BOLD_ITALIC;
        else if (bold) style = Typeface.BOLD;
        else if (italic) style = Typeface.ITALIC;

        textPaint.setTypeface(Typeface.create(fontFamily, style));

        // Use StaticLayout to draw multi-line text with line height support
        int textWidth = (int) textPaint.measureText(text) + 20;
        textWidth = Math.max(100, textWidth);

        android.text.StaticLayout layout = new android.text.StaticLayout(
                text, textPaint, textWidth,
                android.text.Layout.Alignment.ALIGN_CENTER,
                lineHeight, 0.0f, false);

        c.translate(-textWidth / 2f, -layout.getHeight() / 2f);
        layout.draw(c);

        c.restore();
    }

    @Override
    public boolean allowVersionBackup() {
        return false;
    }
}
