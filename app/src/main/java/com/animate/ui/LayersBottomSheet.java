package com.animate.ui;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Collections;
import java.util.List;

import com.animate.R;
import com.animate.engine.DrawCanvas;
import com.animate.model.DrawingLayer;

public class LayersBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = "LayersBottomSheet";
    private DrawCanvas canvas;
    private RecyclerView rvLayers;
    private LayersAdapter adapter;
    private SeekBar sbLayerOpacity;
    private TextView tvOpacityValue;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.bottom_sheet_layers, container, false);
        
        if (getActivity() instanceof MainActivity) {
            canvas = ((MainActivity) getActivity()).getCanvas();
        }

        rvLayers = view.findViewById(R.id.rvLayers);
        sbLayerOpacity = view.findViewById(R.id.sbLayerOpacity);
        tvOpacityValue = view.findViewById(R.id.tvOpacityValue);
        
        rvLayers.setLayoutManager(new LinearLayoutManager(getContext()));
        
        ImageButton btnAddLayer = view.findViewById(R.id.btnAddLayer);
        btnAddLayer.setOnClickListener(v -> {
            if (canvas != null) {
                if (canvas.getLayers().size() >= 8) {
                    Toast.makeText(getContext(), "Max 8 layers reached", Toast.LENGTH_SHORT).show();
                    return;
                }
                canvas.addLayer();
                updateUI();
            }
        });

        sbLayerOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @SuppressLint("SetTextI18n")
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && canvas != null && canvas.getActiveLayer() != null) {
                    float opacity = progress / 100.0f;
                    canvas.getActiveLayer().setOpacity(opacity);
                    tvOpacityValue.setText(progress + "%");
                    canvas.invalidate();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        updateUI();
        return view;
    }

    @SuppressLint("SetTextI18n")
    private void updateUI() {
        if (canvas == null) return;
        
        List<DrawingLayer> layers = canvas.getLayers();
        adapter = new LayersAdapter(layers);
        rvLayers.setAdapter(adapter);

        DrawingLayer active = canvas.getActiveLayer();
        if (active != null) {
            int opacityProgress = (int) (active.getOpacity() * 100);
            sbLayerOpacity.setProgress(opacityProgress);
            tvOpacityValue.setText(opacityProgress + "%");
        }
    }

    private class LayersAdapter extends RecyclerView.Adapter<LayersAdapter.ViewHolder> {
        private final List<DrawingLayer> layersList;

        public LayersAdapter(List<DrawingLayer> list) {
            this.layersList = list;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_layer, parent, false);
            return new ViewHolder(v);
        }

        @SuppressLint("SetTextI18n")
        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            int idx = layersList.size() - 1 - position;
            DrawingLayer layer = layersList.get(idx);

            holder.tvLayerName.setText(layer.getName());
            
            boolean isActive = (layer == canvas.getActiveLayer());
            holder.viewActiveIndicator.setVisibility(isActive ? View.VISIBLE : View.INVISIBLE);
            holder.itemView.setSelected(isActive);

            holder.btnVisibility.setImageResource(layer.isVisible() ? R.drawable.ic_eye_visible : R.drawable.ic_eye_hidden);
            holder.btnLock.setImageResource(layer.isLocked() ? R.drawable.ic_lock : R.drawable.ic_unlock);

            holder.btnVisibility.setOnClickListener(v -> {
                layer.setVisible(!layer.isVisible());
                notifyItemChanged(position);
                canvas.invalidate();
            });

            holder.btnLock.setOnClickListener(v -> {
                layer.setLocked(!layer.isLocked());
                notifyItemChanged(position);
            });

            holder.btnMoveUp.setOnClickListener(v -> {
                if (idx < layersList.size() - 1) {
                    Collections.swap(layersList, idx, idx + 1);
                    canvas.historyManager.reRender(layersList);
                    updateUI();
                    canvas.invalidate();
                }
            });

            holder.btnMoveDown.setOnClickListener(v -> {
                if (idx > 0) {
                    Collections.swap(layersList, idx, idx - 1);
                    canvas.historyManager.reRender(layersList);
                    updateUI();
                    canvas.invalidate();
                }
            });

            holder.btnDelete.setOnClickListener(v -> {
                if (layersList.size() <= 1) {
                    Toast.makeText(getContext(), "Cannot delete the only layer", Toast.LENGTH_SHORT).show();
                    return;
                }
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Delete Layer")
                        .setMessage("Are you sure you want to delete \"" + layer.getName() + "\"?")
                        .setPositiveButton("Delete", (dialog, which) -> {
                            canvas.deleteLayer(layer);
                            updateUI();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });

            holder.tvLayerName.setOnClickListener(v -> {
                EditText input = new EditText(getContext());
                input.setText(layer.getName());
                input.setSelection(layer.getName().length());
                
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Rename Layer")
                        .setView(input)
                        .setPositiveButton("Rename", (dialog, which) -> {
                            String name = input.getText().toString().trim();
                            if (!name.isEmpty()) {
                                layer.setName(name);
                                notifyItemChanged(position);
                            }
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });

            holder.itemView.setOnClickListener(v -> {
                canvas.setActiveLayer(layer);
                updateUI();
            });
        }

        @Override
        public int getItemCount() {
            return layersList.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            View viewActiveIndicator;
            TextView tvLayerName;
            ImageButton btnVisibility;
            ImageButton btnLock;
            ImageButton btnMoveUp;
            ImageButton btnMoveDown;
            ImageButton btnDelete;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                viewActiveIndicator = itemView.findViewById(R.id.viewActiveIndicator);
                tvLayerName = itemView.findViewById(R.id.tvLayerName);
                btnVisibility = itemView.findViewById(R.id.btnVisibility);
                btnLock = itemView.findViewById(R.id.btnLock);
                btnMoveUp = itemView.findViewById(R.id.btnMoveUp);
                btnMoveDown = itemView.findViewById(R.id.btnMoveDown);
                btnDelete = itemView.findViewById(R.id.btnDelete);
            }
        }
    }
}
