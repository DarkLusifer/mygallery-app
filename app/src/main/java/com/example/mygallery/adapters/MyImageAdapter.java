package com.example.mygallery.adapters;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.mygallery.R;
import com.example.mygallery.activities.ImageViewerActivity;
import com.example.mygallery.models.GalleryItem;
import com.example.mygallery.models.MediaFile;
import com.example.mygallery.utils.MediaDataHolder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MyImageAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private final Context context;
    private final List<GalleryItem> items;
    private final List<MediaFile> originalMediaList;
    private final int mode;
    private boolean isSelectionMode = false;
    private final Set<MediaFile> selectedItems = new HashSet<>();
    private SelectionChangeListener selectionChangeListener;

    public interface SelectionChangeListener {
        void onSelectionChanged(int count);
    }

    public MyImageAdapter(Context context, List<GalleryItem> items, List<MediaFile> originalMediaList, int mode) {
        this.context = context;
        this.items = items;
        this.originalMediaList = originalMediaList;
        this.mode = mode;
    }

    public void setSelectionChangeListener(SelectionChangeListener listener) {
        this.selectionChangeListener = listener;
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).getType();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == GalleryItem.TYPE_HEADER) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_date_header, parent, false);
            return new HeaderViewHolder(view);
        } else {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_image, parent, false);
            return new MediaViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        GalleryItem item = items.get(position);

        if (holder instanceof HeaderViewHolder) {
            ((HeaderViewHolder) holder).tvDateHeader.setText(item.getDate());
        } else if (holder instanceof MediaViewHolder) {
            MediaViewHolder mediaHolder = (MediaViewHolder) holder;
            MediaFile media = item.getMediaFile();

            Glide.with(context)
                    .load(media.getUri())
                    .centerCrop()
                    .into(mediaHolder.imageView);

            mediaHolder.icPlay.setVisibility(media.isVideo() ? View.VISIBLE : View.GONE);

            if (selectedItems.contains(media)) {
                mediaHolder.selectionOverlay.setVisibility(View.VISIBLE);
                mediaHolder.icSelected.setVisibility(View.VISIBLE);
            } else {
                mediaHolder.selectionOverlay.setVisibility(View.GONE);
                mediaHolder.icSelected.setVisibility(View.GONE);
            }

            mediaHolder.itemView.setOnClickListener(v -> {
                if (isSelectionMode) {
                    toggleSelection(media, position);
                } else {
                    int originalPos = originalMediaList.indexOf(media);
                    MediaDataHolder.getInstance().setMediaList(originalMediaList);
                    Intent intent = new Intent(context, ImageViewerActivity.class);
                    intent.putExtra("position", originalPos);
                    intent.putExtra("mode", mode);
                    context.startActivity(intent);
                }
            });

            mediaHolder.itemView.setOnLongClickListener(v -> {
                if (!isSelectionMode) {
                    isSelectionMode = true;
                    toggleSelection(media, position);
                    return true;
                }
                return false;
            });
        }
    }

    private void toggleSelection(MediaFile media, int position) {
        if (selectedItems.contains(media)) {
            selectedItems.remove(media);
        } else {
            selectedItems.add(media);
        }
        
        if (selectedItems.isEmpty()) {
            isSelectionMode = false;
        }
        
        notifyItemChanged(position);
        if (selectionChangeListener != null) {
            selectionChangeListener.onSelectionChanged(selectedItems.size());
        }
    }

    public void selectAll() {
        if (selectedItems.size() == originalMediaList.size()) {
            selectedItems.clear();
            isSelectionMode = false;
        } else {
            selectedItems.addAll(originalMediaList);
            isSelectionMode = true;
        }
        notifyDataSetChanged();
        if (selectionChangeListener != null) {
            selectionChangeListener.onSelectionChanged(selectedItems.size());
        }
    }

    public void clearSelection() {
        isSelectionMode = false;
        selectedItems.clear();
        notifyDataSetChanged();
        if (selectionChangeListener != null) {
            selectionChangeListener.onSelectionChanged(0);
        }
    }

    public List<MediaFile> getSelectedItems() {
        return new ArrayList<>(selectedItems);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class MediaViewHolder extends RecyclerView.ViewHolder {
        ImageView imageView;
        ImageView icPlay;
        View selectionOverlay;
        ImageView icSelected;

        public MediaViewHolder(@NonNull View itemView) {
            super(itemView);
            imageView = itemView.findViewById(R.id.imageView);
            icPlay = itemView.findViewById(R.id.ic_play);
            selectionOverlay = itemView.findViewById(R.id.selectionOverlay);
            icSelected = itemView.findViewById(R.id.ic_selected);
        }
    }

    public static class HeaderViewHolder extends RecyclerView.ViewHolder {
        TextView tvDateHeader;

        public HeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDateHeader = itemView.findViewById(R.id.tvDateHeader);
        }
    }
}
