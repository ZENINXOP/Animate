package com.animate.model;

import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PointF;
import androidx.annotation.NonNull;

public class Point extends PointF {
    public int color = Color.WHITE;
    public COMMANDS command = COMMANDS.none;
    private Point leftHandle = null;
    private Point rightHandle = null;

    public Point(float x, float y) {
        super(x, y);
    }

    public Point(float x, float y, COMMANDS command) {
        super(x, y);
        this.command = command;
    }

    public Point(float x, float y, COMMANDS command, int color) {
        super(x, y);
        this.command = command;
        this.color = color;
    }

    public Point getRightHandle() {
        if (this.command == COMMANDS.handle) {
            return null;
        } else {
            Point point = new Point(this.x, this.y);
            point.command = COMMANDS.handle;
            if (rightHandle != null) {
                point.add(rightHandle);
            }
            return point;
        }
    }

    public void setRightHandle(Point rightHandle) {
        this.rightHandle = rightHandle;
    }

    public Point getLeftHandle() {
        if (this.command == COMMANDS.handle) {
            return null;
        } else {
            Point point = new Point(this.x, this.y);
            point.command = COMMANDS.handle;
            if (leftHandle != null) {
                point.add(leftHandle);
            }
            return point;
        }
    }

    public void setLeftHandle(Point leftHandle) {
        this.leftHandle = leftHandle;
    }

    public void add(Point point) {
        this.x += point.x;
        this.y += point.y;
    }

    public Point applySubtract(Point point) {
        this.x -= point.x;
        this.y -= point.y;
        return this;
    }

    public Point subtract(Point point) {
        return new Point(this.x - point.x, this.y - point.y);
    }

    public void applyMultiply(float number) {
        this.x *= number;
        this.y *= number;
    }

    public Point multiply(float scale) {
        return new Point(this.x * scale, this.y * scale);
    }

    public Path getShape(float size) {
        return Shapes.diamondShape(x, y, size);
    }

    @NonNull
    @Override
    public Point clone() {
        Point point = new Point(x, y, command, color);
        if (this.getLeftHandle() != null) point.setLeftHandle(this.getLeftHandle().applySubtract(this));
        if (this.getRightHandle() != null)
            point.setRightHandle(this.getRightHandle().applySubtract(this));
        return point;
    }

    public enum COMMANDS {none, move, line, horizontal, vertical, cubicBezier, smoothCubicBezier, handle}
}
