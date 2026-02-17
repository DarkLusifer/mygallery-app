package com.example.mygallery.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.mygallery.R;
import com.example.mygallery.databinding.ItemViewpagerImageBinding;
import com.example.mygallery.databinding.ItemViewpagerVideoBinding;
import com.example.mygallery.models.MediaFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ViewPagerAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private final List<MediaFile> mediaList;
    private final Map<Integer, Float> rotations = new HashMap<>();
    private final OnItemClickListener listener;
    private static final int TYPE_IMAGE = 0;
    private static final int TYPE_VIDEO = 1;

    public interface OnItemClickListener {
        void onItemClick();
        void onPlayClick(int position);
    }

    public ViewPagerAdapter(List<MediaFile> mediaList, OnItemClickListener listener) {
        this.mediaList = mediaList;
        this.listener = listener;
    }

    @Override
    public int getItemViewType(int position) {
        return mediaList.get(position).isVideo() ? TYPE_VIDEO : TYPE_IMAGE;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == TYPE_VIDEO) {
            ItemViewpagerVideoBinding binding = ItemViewpagerVideoBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
            return new VideoViewHolder(binding);
        } else {
            ItemViewpagerImageBinding binding = ItemViewpagerImageBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
            return new ImageViewHolder(binding);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        MediaFile mediaFile = mediaList.get(position);
        float rotation = rotations.getOrDefault(position, 0f);

        if (holder instanceof ImageViewHolder) {
            ImageViewHolder imageHolder = (ImageViewHolder) holder;
            
            imageHolder.binding.photoView.setRotation(rotation);
            imageHolder.binding.photoView.setAllowParentInterceptOnEdge(true);

            Glide.with(imageHolder.binding.photoView.getContext())
                    .load(mediaFile.getUri())
                    .into(imageHolder.binding.photoView);

            // Using both photo tap and outside tap to ensure UI toggle works everywhere
            imageHolder.binding.photoView.setOnPhotoTapListener((view, x, y) -> {
                if (listener != null) listener.onItemClick();
            });
            
            imageHolder.binding.photoView.setOnOutsidePhotoTapListener(view -> {
                if (listener != null) listener.onItemClick();
            });
            
        } else if (holder instanceof VideoViewHolder) {
            VideoViewHolder videoHolder = (VideoViewHolder) holder;
            videoHolder.binding.playerView.setVisibility(View.GONE);
            
            ImageView thumbnail = videoHolder.binding.ivThumbnail;
            if (thumbnail != null) {
                thumbnail.setVisibility(View.VISIBLE);
                Glide.with(videoHolder.binding.ivThumbnail.getContext())
                        .load(mediaFile.getUri())
                        .into(thumbnail);
                
                thumbnail.setOnClickListener(v -> {
                    if (listener != null) listener.onItemClick();
                });
            }

            if (videoHolder.binding.ivPlayCenter != null) {
                videoHolder.binding.ivPlayCenter.setVisibility(View.VISIBLE);
                videoHolder.binding.ivPlayCenter.setOnClickListener(v -> {
                    if (listener != null) listener.onPlayClick(position);
                });
            }
        }
    }

    @Override
    public int getItemCount() {
        return mediaList.size();
    }

    public void rotateImage(int position) {
        float currentRotation = rotations.getOrDefault(position, 0f);
        float newRotation = (currentRotation + 90f) % 360f;
        rotations.put(position, newRotation);
        notifyItemChanged(position);
    }

    public static class ImageViewHolder extends RecyclerView.ViewHolder {
        public ItemViewpagerImageBinding binding;
        public ImageViewHolder(ItemViewpagerImageBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    public static class VideoViewHolder extends RecyclerView.ViewHolder {
        public ItemViewpagerVideoBinding binding;
        public VideoViewHolder(ItemViewpagerVideoBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
