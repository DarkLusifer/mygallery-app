package com.example.mygallery.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.mygallery.databinding.ItemMediaBinding;
import com.example.mygallery.models.MediaFile;

import java.util.ArrayList;
import java.util.List;

public class MediaAdapter extends RecyclerView.Adapter<MediaAdapter.MediaViewHolder> {

    private List<MediaFile> mediaFiles = new ArrayList<>();
    private final OnMediaClickListener listener;

    public interface OnMediaClickListener {
        void onMediaClick(MediaFile mediaFile, int position);
        void onMediaLongClick(MediaFile mediaFile, int position);
    }

    public MediaAdapter(OnMediaClickListener listener) {
        this.listener = listener;
    }

    public void setMediaFiles(List<MediaFile> mediaFiles) {
        this.mediaFiles = mediaFiles;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MediaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemMediaBinding binding = ItemMediaBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new MediaViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull MediaViewHolder holder, int position) {
        MediaFile mediaFile = mediaFiles.get(position);
        holder.bind(mediaFile);
    }

    @Override
    public int getItemCount() {
        return mediaFiles.size();
    }

    class MediaViewHolder extends RecyclerView.ViewHolder {
        private final ItemMediaBinding binding;

        public MediaViewHolder(ItemMediaBinding binding) {
            super(binding.getRoot());
            this.binding = binding;

            binding.getRoot().setOnClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    listener.onMediaClick(mediaFiles.get(pos), pos);
                }
            });

            binding.getRoot().setOnLongClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    listener.onMediaLongClick(mediaFiles.get(pos), pos);
                }
                return true;
            });
        }

        public void bind(MediaFile mediaFile) {
            Glide.with(binding.ivMedia.getContext())
                    .load(mediaFile.getUri())
                    .centerCrop()
                    .into(binding.ivMedia);

            if (mediaFile.isVideo()) {
                binding.ivPlayIcon.setVisibility(View.VISIBLE);
                binding.tvDuration.setVisibility(View.VISIBLE);
                binding.tvDuration.setText(mediaFile.getDuration());
            } else {
                binding.ivPlayIcon.setVisibility(View.GONE);
                binding.tvDuration.setVisibility(View.GONE);
            }
        }
    }
}