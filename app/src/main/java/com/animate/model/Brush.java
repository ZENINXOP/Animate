package com.animate.model;

public class Brush {
    public enum Type {
        PEN, PENCIL, AIRBRUSH, MARKER, CALLIGRAPHY, PAINT_BRUSH, ERASER
    }

    private Type type;
    private float size;
    private float opacity;
    private float flow;
    private float hardness;
    private float spacing;

    public Brush(Type type, float size, float opacity, float flow, float hardness, float spacing) {
        this.type = type;
        this.size = size;
        this.opacity = opacity;
        this.flow = flow;
        this.hardness = hardness;
        this.spacing = spacing;
    }

    public static Brush createPreset(Type type, float size) {
        switch (type) {
            case PEN:
                return new Brush(type, size, 1.0f, 1.0f, 0.9f, 0.05f);
            case PENCIL:
                return new Brush(type, size, 0.8f, 0.3f, 0.5f, 0.15f);
            case AIRBRUSH:
                return new Brush(type, size, 0.5f, 0.15f, 0.0f, 0.05f);
            case MARKER:
                return new Brush(type, size, 0.7f, 0.8f, 0.8f, 0.05f);
            case CALLIGRAPHY:
                return new Brush(type, size, 1.0f, 1.0f, 0.95f, 0.02f);
            case PAINT_BRUSH:
                return new Brush(type, size, 0.9f, 0.5f, 0.4f, 0.05f);
            case ERASER:
                return new Brush(type, size, 1.0f, 1.0f, 0.9f, 0.05f);
            default:
                return new Brush(Type.PEN, size, 1.0f, 1.0f, 0.9f, 0.05f);
        }
    }

    public Type getType() { return type; }
    public void setType(Type type) { this.type = type; }

    public float getSize() { return size; }
    public void setSize(float size) { this.size = size; }

    public float getOpacity() { return opacity; }
    public void setOpacity(float opacity) { this.opacity = opacity; }

    public float getFlow() { return flow; }
    public void setFlow(float flow) { this.flow = flow; }

    public float getHardness() { return hardness; }
    public void setHardness(float hardness) { this.hardness = hardness; }

    public float getSpacing() { return spacing; }
    public void setSpacing(float spacing) { this.spacing = spacing; }

    public void saveToPreferences(android.content.SharedPreferences prefs, String prefix) {
        prefs.edit()
                .putString(prefix + "_type", type.name())
                .putFloat(prefix + "_size", size)
                .putFloat(prefix + "_opacity", opacity)
                .putFloat(prefix + "_flow", flow)
                .putFloat(prefix + "_hardness", hardness)
                .putFloat(prefix + "_spacing", spacing)
                .apply();
    }

    public void loadFromPreferences(android.content.SharedPreferences prefs, String prefix) {
        String typeName = prefs.getString(prefix + "_type", type.name());
        try {
            this.type = Type.valueOf(typeName);
        } catch (IllegalArgumentException ignored) {}
        this.size = prefs.getFloat(prefix + "_size", size);
        this.opacity = prefs.getFloat(prefix + "_opacity", opacity);
        this.flow = prefs.getFloat(prefix + "_flow", flow);
        this.hardness = prefs.getFloat(prefix + "_hardness", hardness);
        this.spacing = prefs.getFloat(prefix + "_spacing", spacing);
    }
}
