package com.animate.engine.tools;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Point;
import java.util.LinkedList;
import java.util.Queue;

public class JavaFillAlgorithm {
    private int[][] pixels;
    private Point clickedPixel;
    private final Queue<Range> ranges = new LinkedList<>();
    private final int targetColor = 0xFFFFFFFF;
    private int colorToBeReplaced;
    private int colorToleranceThresholdSquared;
    private boolean[][] filledPixels;
    private Bitmap bitmap;
    private boolean considerTolerance;
    private int width;
    private int height;

    public static class Range {
        public int line;
        public int start;
        public int end;
        public boolean direction; // true for UP, false for DOWN

        public Range() {}

        public Range(int line, int start, int end, boolean direction) {
            this.line = line;
            this.start = start;
            this.end = end;
            this.direction = direction;
        }
    }

    public void setParameters(
            Bitmap bitmap,
            Point clickedPixel,
            int colorToBeReplaced,
            float colorToleranceThreshold
    ) {
        this.bitmap = bitmap;
        this.width = bitmap.getWidth();
        this.height = bitmap.getHeight();
        
        this.pixels = new int[height][width];
        for (int i = 0; i < height; i++) {
            this.bitmap.getPixels(pixels[i], 0, width, 0, i, width, 1);
        }
        
        this.filledPixels = new boolean[height][width];
        this.clickedPixel = clickedPixel;
        this.colorToBeReplaced = colorToBeReplaced;
        this.colorToleranceThresholdSquared = (int) (colorToleranceThreshold * colorToleranceThreshold);
        this.considerTolerance = colorToleranceThreshold > 0;
    }

    public boolean[][] getFilledPixels() {
        return filledPixels;
    }

    public void performFilling() {
        android.util.Log.d("JavaFillAlgorithm", "performFilling: start clickedPixel=(" + clickedPixel.x + "," + clickedPixel.y + ")"
                + ", colorToBeReplaced=" + Integer.toHexString(colorToBeReplaced)
                + ", colorToleranceThresholdSquared=" + colorToleranceThresholdSquared
                + ", considerTolerance=" + considerTolerance);
        
        Range range = generateRangeAndReplaceColor(
                clickedPixel.y, clickedPixel.x, true
        );
        ranges.add(range);
        ranges.add(new Range(range.line, range.start, range.end, false));
        int row;
        int processedRanges = 0;
        while (!ranges.isEmpty()) {
            range = ranges.poll();
            if (range == null) break;
            processedRanges++;
            boolean direction = range.direction;
            int diff = direction ? -1 : 1;
            row = range.line + diff;
            if (row >= 0 && row < height) {
                checkRangeAndGenerateNewRanges(range, row, direction);
            }
        }
        android.util.Log.d("JavaFillAlgorithm", "performFilling finished: processed " + processedRanges + " ranges");
    }

    private boolean shouldCellBeFilled(int row, int col) {
        if (filledPixels[row][col]) return false;
        int pixelColor = pixels[row][col];
        if (pixelColor == colorToBeReplaced) return true;
        return considerTolerance && isPixelWithinColorTolerance(pixelColor, colorToBeReplaced);
    }

    private boolean validateAndAssign(int row, int col) {
        if (shouldCellBeFilled(row, col)) {
            pixels[row][col] = targetColor;
            filledPixels[row][col] = true;
            return true;
        }
        return false;
    }

    private int getStartIndex(int row, int col) {
        int start = -1;
        for (int i = col; i >= 0; i--) {
            if (!validateAndAssign(row, i)) {
                start = i;
                break;
            }
        }
        return start + 1;
    }

    private int getEndIndex(int row, int col) {
        int end = width;
        for (int i = col; i < width; i++) {
            if (!validateAndAssign(row, i)) {
                end = i;
                break;
            }
        }
        return end - 1;
    }

    private Range generateRangeAndReplaceColor(int row, int col, boolean direction) {
        pixels[row][col] = targetColor;
        filledPixels[row][col] = true;

        int start = getStartIndex(row, col - 1);
        int end = getEndIndex(row, col + 1);
        
        return new Range(row, start, end, direction);
    }

    private void checkRangeAndGenerateNewRanges(Range range, int row, boolean directionUp) {
        Range newRange;
        int col = range.start;
        while (col <= range.end) {
            if (shouldCellBeFilled(row, col)) {
                newRange = generateRangeAndReplaceColor(row, col, directionUp);
                ranges.add(newRange);
                if (newRange.start <= range.start - 2) {
                    ranges.add(new Range(row, newRange.start, range.start - 2, !directionUp));
                }
                if (newRange.end >= range.end + 2) {
                    ranges.add(new Range(row, range.end + 2, newRange.end, !directionUp));
                }
                if (newRange.end >= range.end - 1) {
                    break;
                } else {
                    col = newRange.end + 1;
                }
            }
            col++;
        }
    }

    private boolean isPixelWithinColorTolerance(int pixel, int referenceColor) {
        int redDiff = Color.red(pixel) - Color.red(referenceColor);
        int greenDiff = Color.green(pixel) - Color.green(referenceColor);
        int blueDiff = Color.blue(pixel) - Color.blue(referenceColor);
        int alphaDiff = Color.alpha(pixel) - Color.alpha(referenceColor);
        return (redDiff * redDiff + greenDiff * greenDiff + blueDiff * blueDiff + alphaDiff * alphaDiff)
                <= colorToleranceThresholdSquared;
    }
}
