package com.animate.model;

import android.graphics.Canvas;

public interface DrawingCommand {
    void execute(Canvas canvas);
    void execute(DrawingLayer layer);
    String getLayerId();
    default String getName() { return "Paint Stroke"; }
}
