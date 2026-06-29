package com.animate.model;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;

public class InitialStateCommand implements DrawingCommand {
    private final String layerId;
    private final Bitmap snapshot;

    public InitialStateCommand(String layerId, Bitmap bitmap) {
        this.layerId = layerId;
        this.snapshot = bitmap.copy(bitmap.getConfig(), true);
    }

    @Override
    public String getLayerId() {
        return layerId;
    }

    @Override
    public void execute(Canvas canvas) {
        Paint paint = new Paint();
        paint.setAntiAlias(true);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
        canvas.drawBitmap(snapshot, 0, 0, paint);
    }

    @Override
    public void execute(DrawingLayer layer) {
        execute(layer.getCanvas());
    }

    @Override
    public String getName() {
        return "Initial Layer State";
    }
}
