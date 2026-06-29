package com.animate.engine;

import java.util.ArrayList;
import java.util.List;
import com.animate.model.DrawingCommand;
import com.animate.model.DrawingLayer;
import com.animate.model.InitialStateCommand;

public class HistoryManager {
    private final List<DrawingCommand> commands = new ArrayList<>();
    private int versionIndex = -1;
    private int baseVersionIndex = -1;
    private static final int MAX_HISTORY = 200; // limit memory usage

    public void saveCommand(DrawingCommand command) {
        // Discard redo history
        while (commands.size() > versionIndex + 1) {
            commands.remove(commands.size() - 1);
        }
        commands.add(command);
        versionIndex = commands.size() - 1;

        // Trim oldest commands if over limit
        while (commands.size() > MAX_HISTORY && baseVersionIndex >= 0) {
            commands.remove(0);
            versionIndex--;
            baseVersionIndex--;
        }
    }

    public void saveInitialState(List<DrawingLayer> layers) {
        commands.clear();
        for (DrawingLayer layer : layers) {
            InitialStateCommand cmd = new InitialStateCommand(layer.getId(), layer.getBitmap());
            commands.add(cmd);
        }
        versionIndex = commands.size() - 1;
        baseVersionIndex = versionIndex;
    }

    public void undo(List<DrawingLayer> layers) {
        if (canUndo()) {
            versionIndex--;
            reRender(layers);
        }
    }

    public void redo(List<DrawingLayer> layers) {
        if (canRedo()) {
            versionIndex++;
            reRender(layers);
        }
    }

    public boolean canUndo() {
        return versionIndex > baseVersionIndex;
    }

    public boolean canRedo() {
        return versionIndex < commands.size() - 1;
    }

    public void clear() {
        commands.clear();
        versionIndex = -1;
        baseVersionIndex = -1;
    }

    public List<String> getHistoryStates() {
        List<String> list = new ArrayList<>();
        for (DrawingCommand cmd : commands) {
            list.add(cmd.getName());
        }
        return list;
    }

    public int getActiveStateIndex() {
        return versionIndex;
    }

    public void jumpToState(int index, List<DrawingLayer> layers) {
        if (index >= 0 && index < commands.size()) {
            versionIndex = index;
            reRender(layers);
        }
    }

    public void reRender(List<DrawingLayer> layers) {
        clearLayersRecursively(layers);
        for (int i = 0; i <= versionIndex; i++) {
            DrawingCommand cmd = commands.get(i);
            DrawingLayer target = findLayer(layers, cmd.getLayerId());
            if (target != null) {
                cmd.execute(target);
            }
        }
    }

    private void clearLayersRecursively(List<DrawingLayer> layers) {
        for (DrawingLayer layer : layers) {
            layer.clear();
            clearLayersRecursively(layer.getSubLayers());
        }
    }

    private DrawingLayer findLayer(List<DrawingLayer> layers, String id) {
        for (DrawingLayer layer : layers) {
            if (layer.getId().equals(id)) {
                return layer;
            }
            DrawingLayer found = findLayer(layer.getSubLayers(), id);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
