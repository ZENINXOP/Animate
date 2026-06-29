package com.animate.model;

public enum BrushCategory {
    ALL("All"),
    FAVORITES("Favorites"),
    PEN("Pen"),
    BRUSH("Brush"),
    PENCIL("Pencil"),
    AIRBRUSH("Airbrush"),
    OUTLINE("Outline"),
    HAIR("Hair"),
    LIGHT("Light"),
    DIGITAL("Digital"),
    POINTILLISM("Pointillism"),
    WATERCOLOR("Watercolor"),
    TEXTURE("Texture"),
    CHAIN("Chain"),
    STAMP("Stamp"),
    SPECIAL("Special"),
    ERASER("Eraser");

    private final String displayName;

    BrushCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
