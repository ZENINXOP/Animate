package com.animate.ui;

import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.animate.R;
import com.animate.engine.BrushPreviewGenerator;
import com.animate.model.BrushInfo;

import java.util.List;
import java.util.Locale;

public class BrushBrowserAdapter extends RecyclerView.Adapter<BrushBrowserAdapter.BrushListViewHolder> {
    private static final int MAX_PREVIEW_SIZE_PX = 400;

    private List<BrushInfo> brushes;
    private final BrushPreviewGenerator previewGenerator;
    private final OnItemClickListener clickListener;
    private final OnFavoriteClickListener favoriteClickListener;
    private final OnDetailsClickListener detailsClickListener;
    private String selectedBrushId = "";

    public interface OnItemClickListener {
        void onItemClick(BrushInfo brush);
    }

    public interface OnFavoriteClickListener {
        void onFavoriteClick(BrushInfo brush);
    }

    public interface OnDetailsClickListener {
        void onDetailsClick(BrushInfo brush);
    }

    public BrushBrowserAdapter(List<BrushInfo> brushes,
            BrushPreviewGenerator previewGenerator,
            OnItemClickListener clickListener,
            OnFavoriteClickListener favoriteClickListener,
            OnDetailsClickListener detailsClickListener) {
        this.brushes = brushes;
        this.previewGenerator = previewGenerator;
        this.clickListener = clickListener;
        this.favoriteClickListener = favoriteClickListener;
        this.detailsClickListener = detailsClickListener;
    }

    public List<BrushInfo> getBrushes() {
        return brushes;
    }

    public void setSelectedBrushId(String id) {
        this.selectedBrushId = id;
        notifyDataSetChanged();
    }

    public void updateData(List<BrushInfo> newBrushes) {
        this.brushes = newBrushes;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public BrushListViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new BrushListViewHolder(inflater.inflate(R.layout.item_brush_list, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull BrushListViewHolder holder, int position) {
        BrushInfo brush = brushes.get(position);
        holder.tvBrushName.setText(brush.humanizeName());
        holder.tvBrushSize.setText(String.format(Locale.US, "%.1f", brush.getSize()));

        // Highlight selected brush item
        boolean isSelected = brush.getId().equals(selectedBrushId);
        if (isSelected) {
            holder.itemView.setBackgroundColor(android.graphics.Color.parseColor("#2A3F5F"));
        } else {
            holder.itemView.setBackgroundColor(android.graphics.Color.parseColor("#1A1A1A"));
        }

        // Favorite icon: filled star if favorite, outline star if not (or add icon if mapping to reference UI)
        holder.btnFavorite.setImageResource(brush.isFavorite() ?
            R.drawable.ic_favorite_filled : R.drawable.ic_favorite_border);

        holder.btnFavorite.setOnClickListener(v -> {
            favoriteClickListener.onFavoriteClick(brush);
            notifyItemChanged(holder.getAdapterPosition());
        });

        holder.itemView.setOnClickListener(v -> clickListener.onItemClick(brush));

        holder.btnDetails.setOnClickListener(v -> {
            detailsClickListener.onDetailsClick(brush);
        });

        // Load preview async with custom size
        loadPreviewAsync(holder.ivBrushPreview, brush);
    }

    @Override
    public void onViewRecycled(@NonNull BrushListViewHolder holder) {
        super.onViewRecycled(holder);
        holder.ivBrushPreview.setTag(null);
        holder.ivBrushPreview.setImageBitmap(null);
    }

    private void loadPreviewAsync(ImageView imageView, BrushInfo brush) {
        // High quality preview: wide aspect ratio
        int widthPx = 300;
        int heightPx = 60;
        String requestKey = brush.getId() + "_" + widthPx + "x" + heightPx;
        imageView.setTag(requestKey);

        Bitmap cached = previewGenerator.getFromCache(brush, widthPx, heightPx);
        if (cached != null && !cached.isRecycled()) {
            imageView.setImageBitmap(cached);
            return;
        }
        imageView.setImageBitmap(null);
        previewGenerator.generatePreviewAsync(brush, widthPx, heightPx, (brushInfo, preview) -> {
            imageView.post(() -> {
                if (requestKey.equals(imageView.getTag())
                        && preview != null && !preview.isRecycled()) {
                    imageView.setImageBitmap(preview);
                }
            });
        });
    }

    @Override
    public int getItemCount() {
        return brushes != null ? brushes.size() : 0;
    }

    static class BrushListViewHolder extends RecyclerView.ViewHolder {
        ImageView ivBrushPreview;
        TextView tvBrushName;
        TextView tvBrushSize;
        ImageButton btnFavorite;
        ImageButton btnDetails;

        BrushListViewHolder(View itemView) {
            super(itemView);
            ivBrushPreview = itemView.findViewById(R.id.ivBrushPreview);
            tvBrushName = itemView.findViewById(R.id.tvBrushName);
            tvBrushSize = itemView.findViewById(R.id.tvBrushSize);
            btnFavorite = itemView.findViewById(R.id.btnFavorite);
            btnDetails = itemView.findViewById(R.id.btnDetails);
        }
    }
}
