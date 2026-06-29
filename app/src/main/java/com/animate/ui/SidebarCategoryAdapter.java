package com.animate.ui;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.animate.R;
import com.animate.model.BrushCategory;

import java.util.List;

public class SidebarCategoryAdapter extends RecyclerView.Adapter<SidebarCategoryAdapter.CategoryViewHolder> {
    private final List<BrushCategory> categories;
    private BrushCategory selectedCategory;
    private final OnCategoryClickListener listener;

    public interface OnCategoryClickListener {
        void onCategoryClick(BrushCategory category);
    }

    public SidebarCategoryAdapter(List<BrushCategory> categories, BrushCategory selectedCategory, OnCategoryClickListener listener) {
        this.categories = categories;
        this.selectedCategory = selectedCategory;
        this.listener = listener;
    }

    public void setSelectedCategory(BrushCategory category) {
        this.selectedCategory = category;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CategoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        return new CategoryViewHolder(inflater.inflate(R.layout.item_sidebar_category, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull CategoryViewHolder holder, int position) {
        BrushCategory category = categories.get(position);
        holder.tvCategoryName.setText(category.getDisplayName());

        boolean isSelected = category == selectedCategory;
        if (isSelected) {
            holder.itemView.setBackgroundColor(Color.parseColor("#1A1A1A"));
            holder.tvCategoryName.setTextColor(Color.parseColor("#FFFFFF"));
            holder.tvCategoryName.setTypeface(null, android.graphics.Typeface.BOLD);
        } else {
            holder.itemView.setBackgroundColor(Color.TRANSPARENT);
            holder.tvCategoryName.setTextColor(Color.parseColor("#888888"));
            holder.tvCategoryName.setTypeface(null, android.graphics.Typeface.NORMAL);
        }

        holder.itemView.setOnClickListener(v -> {
            selectedCategory = category;
            notifyDataSetChanged();
            listener.onCategoryClick(category);
        });
    }

    @Override
    public int getItemCount() {
        return categories.size();
    }

    static class CategoryViewHolder extends RecyclerView.ViewHolder {
        ImageView ivCategoryIcon;
        TextView tvCategoryName;

        CategoryViewHolder(View itemView) {
            super(itemView);
            ivCategoryIcon = itemView.findViewById(R.id.ivCategoryIcon);
            tvCategoryName = itemView.findViewById(R.id.tvCategoryName);
            
            // Helper to modify typeface programmatically
            tvCategoryName.setTag(tvCategoryName.getTypeface());
        }
    }
}
