package com.onefilm.android.tv.ui.adapter;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.onefilm.android.tv.R;
import com.onefilm.android.tv.databinding.AdapterFileBinding;
import com.onefilm.android.tv.utils.ResUtil;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class FileAdapter extends RecyclerView.Adapter<FileAdapter.ViewHolder> {

    public static class Item {
        @Nullable public final File file;
        public final String label;
        @Nullable public final String subLabel;
        public final String actionId;
        public final boolean folder;

        public Item(@Nullable File file, String label, @Nullable String subLabel, @Nullable String actionId, boolean folder) {
            this.file = file;
            this.label = label;
            this.subLabel = subLabel;
            this.actionId = actionId;
            this.folder = folder;
        }
    }

    private final OnClickListener listener;
    private final List<Item> mItems = new ArrayList<>();
    private int cardBg = 0xFFFFFFFF;
    private int labelColor = 0xFF1C1C1E;
    private int subColor = 0xFF636366;
    private int strokeColor = 0x1A3C3C43;
    private int iconColor = 0xFF3A3A3C;

    public FileAdapter(OnClickListener listener) {
        this.listener = listener;
    }

    public void setThemeColors(int cardBg, int labelColor, int subColor, int strokeColor, int iconColor) {
        this.cardBg = cardBg;
        this.labelColor = labelColor;
        this.subColor = subColor;
        this.strokeColor = strokeColor;
        this.iconColor = iconColor;
    }

    public interface OnClickListener {
        void onItemClick(File file);

        default void onSpecialItemClick(String actionId) {
        }
    }

    public void addAll(List<File> files) {
        List<Item> list = new ArrayList<>();
        for (File f : files) {
            list.add(new Item(f, f.getName(), null, null, f.isDirectory()));
        }
        addItems(list);
    }

    public void addItems(List<Item> items) {
        mItems.clear();
        mItems.addAll(items);
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return mItems.size();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(AdapterFileBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Item item = mItems.get(position);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(ResUtil.dp2px(10));
        bg.setColor(cardBg);
        bg.setStroke(ResUtil.dp2px(1), strokeColor);
        holder.binding.getRoot().setBackground(bg);
        holder.binding.name.setText(item.label);
        holder.binding.name.setTextColor(labelColor);
        if (item.subLabel != null && !item.subLabel.isEmpty()) {
            holder.binding.sub.setVisibility(android.view.View.VISIBLE);
            holder.binding.sub.setText(item.subLabel);
            holder.binding.sub.setTextColor(subColor);
        } else {
            holder.binding.sub.setVisibility(android.view.View.GONE);
        }
        holder.binding.image.setImageResource(item.folder ? R.drawable.ic_folder : R.drawable.ic_file);
        ImageViewCompat.setImageTintList(holder.binding.image, ColorStateList.valueOf(iconColor));
        holder.binding.getRoot().setOnClickListener(v -> {
            if (item.actionId != null) listener.onSpecialItemClick(item.actionId);
            else if (item.file != null) listener.onItemClick(item.file);
        });
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        private final AdapterFileBinding binding;

        ViewHolder(@NonNull AdapterFileBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
