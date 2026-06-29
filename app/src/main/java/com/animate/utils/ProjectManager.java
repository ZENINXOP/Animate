package com.animate.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.AtomicFile;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.animate.model.Project;

public class ProjectManager {
    private static final String FOLDER_NAME = "projects";

    private static File getProjectsDir(Context context) {
        File dir = new File(context.getFilesDir(), FOLDER_NAME);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static List<Project> getAllProjects(Context context) {
        List<Project> list = new ArrayList<>();
        File dir = getProjectsDir(context);
        File[] files = dir.listFiles((d, name) ->
                name.endsWith(".json") && !name.endsWith(".drawing.json")
        );
        if (files != null) {
            for (File file : files) {
                Project project = readProjectMetadata(file);
                if (project != null) {
                    list.add(project);
                }
            }
        }
        // Sort by lastModified descending (newest first)
        list.sort((a, b) -> Long.compare(b.getLastModified(), a.getLastModified()));
        return list;
    }

    private static Project readProjectMetadata(File file) {
        try (FileInputStream fis = new AtomicFile(file).openRead();
             BufferedReader reader = new BufferedReader(new InputStreamReader(fis, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            JSONObject json = new JSONObject(sb.toString());
            return new Project(
                    json.getString("id"),
                    json.getString("name"),
                    (float) json.getDouble("width"),
                    (float) json.getDouble("height"),
                    json.getLong("lastModified")
            );
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static Project createProject(Context context, String name, float width, float height) {
        String id = UUID.randomUUID().toString();
        Project project = new Project(id, name, width, height, System.currentTimeMillis());
        saveProjectMetadata(context, project);
        // Write empty SVG initially
        saveProjectSVG(context, id, "");
        return project;
    }

    public static void saveProjectMetadata(Context context, Project project) {
        File file = new File(getProjectsDir(context), project.getId() + ".json");
        AtomicFile atomicFile = new AtomicFile(file);
        FileOutputStream fos = null;
        try {
            JSONObject json = new JSONObject();
            json.put("id", project.getId());
            json.put("name", project.getName());
            json.put("width", project.getWidth());
            json.put("height", project.getHeight());
            json.put("lastModified", project.getLastModified());

            fos = atomicFile.startWrite();
            fos.write(json.toString().getBytes(StandardCharsets.UTF_8));
            atomicFile.finishWrite(fos);
        } catch (Exception e) {
            if (fos != null) atomicFile.failWrite(fos);
            e.printStackTrace();
        }
    }

    public static Project getProject(Context context, String id) {
        File dir = getProjectsDir(context);
        File file = new File(dir, id + ".json");
        if (file.exists()) {
            return readProjectMetadata(file);
        }
        return null;
    }

    public static String loadProjectSVG(Context context, String id) {
        File file = new File(getProjectsDir(context), id + ".svg");
        try {
            if (!file.exists()) return "";
            try (FileInputStream fis = new AtomicFile(file).openRead();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(fis, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append("\n");
                }
                return sb.toString();
            }
        } catch (Exception e) {
            e.printStackTrace();
            return "";
        }
    }



    public static void saveProjectSVG(Context context, String id, String svgContent) {
        File file = new File(getProjectsDir(context), id + ".svg");
        AtomicFile atomicFile = new AtomicFile(file);
        FileOutputStream fos = null;
        try {
            fos = atomicFile.startWrite();
            fos.write(svgContent.getBytes(StandardCharsets.UTF_8));
            atomicFile.finishWrite(fos);
        } catch (Exception e) {
            if (fos != null) atomicFile.failWrite(fos);
            e.printStackTrace();
        }
    }



    public static void saveProjectThumbnail(Context context, String id, Bitmap bitmap) {
        try {
            File dir = getProjectsDir(context);
            File file = new File(dir, id + ".png");
            FileOutputStream fos = new FileOutputStream(file);
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
            fos.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static Bitmap loadProjectThumbnail(Context context, String id) {
        File dir = getProjectsDir(context);
        File file = new File(dir, id + ".png");
        if (file.exists()) {
            return BitmapFactory.decodeFile(file.getAbsolutePath());
        }
        return null;
    }

    public static void deleteProject(Context context, String id) {
        File dir = getProjectsDir(context);
        new File(dir, id + ".json").delete();
        new File(dir, id + ".svg").delete();
        new File(dir, id + ".png").delete();
    }
}
