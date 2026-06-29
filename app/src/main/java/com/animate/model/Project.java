package com.animate.model;

public class Project {
    private String id;
    private String name;
    private float width;
    private float height;
    private long lastModified;

    public Project(String id, String name, float width, float height, long lastModified) {
        this.id = id;
        this.name = name;
        this.width = width;
        this.height = height;
        this.lastModified = lastModified;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public float getWidth() {
        return width;
    }

    public void setWidth(float width) {
        this.width = width;
    }

    public float getHeight() {
        return height;
    }

    public void setHeight(float height) {
        this.height = height;
    }

    public long getLastModified() {
        return lastModified;
    }

    public void setLastModified(long lastModified) {
        this.lastModified = lastModified;
    }
}
