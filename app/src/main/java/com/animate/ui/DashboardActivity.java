package com.animate.ui;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import com.animate.R;
import com.animate.model.Project;
import com.animate.utils.ProjectManager;

public class DashboardActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private TextView emptyView;
    private ProjectAdapter adapter;
    private List<Project> projectList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        recyclerView = findViewById(R.id.recyclerView);
        emptyView = findViewById(R.id.emptyView);

        recyclerView.setLayoutManager(new GridLayoutManager(this, 2));

        findViewById(R.id.fabAdd).setOnClickListener(v -> showNewProjectDialog());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadProjects();
    }

    private void loadProjects() {
        projectList = ProjectManager.getAllProjects(this);
        if (projectList.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            emptyView.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
            adapter = new ProjectAdapter(this, projectList, new OnProjectClickListener() {
                @Override
                public void onProjectClick(Project project) {
                    Intent intent = new Intent(DashboardActivity.this, MainActivity.class);
                    intent.putExtra("projectId", project.getId());
                    startActivity(intent);
                }

                @Override
                public void onProjectLongClick(View view, Project project) {
                    showProjectPopupMenu(view, project);
                }
            });
            recyclerView.setAdapter(adapter);
        }
    }

    private void showProjectPopupMenu(View view, Project project) {
        PopupMenu popup = new PopupMenu(this, view);
        popup.getMenu().add("Rename");
        popup.getMenu().add("Delete");
        popup.setOnMenuItemClickListener(item -> {
            if ("Rename".equals(item.getTitle())) {
                showRenameDialog(project);
                return true;
            } else if ("Delete".equals(item.getTitle())) {
                showDeleteConfirmDialog(project);
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void showRenameDialog(Project project) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
        builder.setTitle("Rename Project");
        final EditText input = new EditText(this);
        input.setText(project.getName());
        input.setSelection(project.getName().length());
        builder.setView(input);
        builder.setPositiveButton("Rename", (dialog, which) -> {
            String newName = input.getText().toString().trim();
            if (!newName.isEmpty()) {
                project.setName(newName);
                project.setLastModified(System.currentTimeMillis());
                ProjectManager.saveProjectMetadata(this, project);
                loadProjects();
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showDeleteConfirmDialog(Project project) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete Project")
                .setMessage("Are you sure you want to delete \"" + project.getName() + "\"?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    ProjectManager.deleteProject(this, project.getId());
                    loadProjects();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showNewProjectDialog() {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
        builder.setTitle("New Project");

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_new_project, null);
        builder.setView(dialogView);

        EditText etProjectName = dialogView.findViewById(R.id.etProjectName);
        Spinner spinnerRatio = dialogView.findViewById(R.id.spinnerRatio);
        View layoutCustomSize = dialogView.findViewById(R.id.layoutCustomSize);
        EditText etWidth = dialogView.findViewById(R.id.etWidth);
        EditText etHeight = dialogView.findViewById(R.id.etHeight);

        String[] ratios = {"1:1 Square (1000x1000)", "16:9 Landscape (1920x1080)", "9:16 Portrait (1080x1920)", "4:3 Standard (1024x768)", "Custom"};
        ArrayAdapter<String> ratioAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, ratios);
        ratioAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerRatio.setAdapter(ratioAdapter);

        spinnerRatio.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == 4) { // Custom
                    layoutCustomSize.setVisibility(View.VISIBLE);
                } else {
                    layoutCustomSize.setVisibility(View.GONE);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        builder.setPositiveButton("Create", (dialog, which) -> {
            String name = etProjectName.getText().toString().trim();
            if (name.isEmpty()) name = "Untitled Project";

            float w = 1000, h = 1000;
            int selected = spinnerRatio.getSelectedItemPosition();
            if (selected == 0) { // 1:1
                w = 1000; h = 1000;
            } else if (selected == 1) { // 16:9
                w = 1920; h = 1080;
            } else if (selected == 2) { // 9:16
                w = 1080; h = 1920;
            } else if (selected == 3) { // 4:3
                w = 1024; h = 768;
            } else if (selected == 4) { // Custom
                try {
                    w = Float.parseFloat(etWidth.getText().toString());
                    h = Float.parseFloat(etHeight.getText().toString());
                } catch (Exception e) {
                    w = 1000; h = 1000;
                }
            }

            Project project = ProjectManager.createProject(this, name, w, h);
            Intent intent = new Intent(DashboardActivity.this, MainActivity.class);
            intent.putExtra("projectId", project.getId());
            startActivity(intent);
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    interface OnProjectClickListener {
        void onProjectClick(Project project);
        void onProjectLongClick(View view, Project project);
    }

    private static class ProjectAdapter extends RecyclerView.Adapter<ProjectAdapter.ViewHolder> {
        private final Context context;
        private final List<Project> list;
        private final OnProjectClickListener listener;
        private final SimpleDateFormat dateFormat = new SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault());

        public ProjectAdapter(Context context, List<Project> list, OnProjectClickListener listener) {
            this.context = context;
            this.list = list;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(context).inflate(R.layout.item_project, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Project project = list.get(position);
            holder.projectName.setText(project.getName());
            holder.projectDate.setText("Modified: " + dateFormat.format(new Date(project.getLastModified())));

            Bitmap thumb = ProjectManager.loadProjectThumbnail(context, project.getId());
            if (thumb != null) {
                holder.thumbnail.setImageBitmap(thumb);
            } else {
                holder.thumbnail.setImageResource(android.R.drawable.ic_menu_gallery);
            }

            holder.itemView.setOnClickListener(v -> listener.onProjectClick(project));
            holder.itemView.setOnLongClickListener(v -> {
                listener.onProjectLongClick(holder.itemView, project);
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ImageView thumbnail;
            TextView projectName;
            TextView projectDate;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                thumbnail = itemView.findViewById(R.id.thumbnail);
                projectName = itemView.findViewById(R.id.projectName);
                projectDate = itemView.findViewById(R.id.projectDate);
            }
        }
    }
}
