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
import com.example.mygallery.activities.AlbumDetailActivity;
import com.example.mygallery.models.Album;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AlbumAdapter extends RecyclerView.Adapter<AlbumAdapter.AlbumViewHolder> {
    private final Context context;
    private final List<Album> albumList;
    private boolean isSelectionMode = false;
    private final Set<Album> selectedAlbums = new HashSet<>();
    private SelectionChangeListener selectionChangeListener;

    public interface SelectionChangeListener {
        void onSelectionChanged(int count);
    }

    public AlbumAdapter(Context context, List<Album> albumList) {
        this.context = context;
        this.albumList = albumList;
    }

    public void setSelectionChangeListener(SelectionChangeListener listener) {
        this.selectionChangeListener = listener;
    }

    @NonNull
    @Override
    public AlbumViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_album, parent, false);
        return new AlbumViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AlbumViewHolder holder, int position) {
        Album album = albumList.get(position);
        holder.albumName.setText(album.getName());
        holder.albumCount.setText(String.valueOf(album.getCount()));

        Glide.with(context)
                .load(album.getCoverUri())
                .placeholder(R.drawable.ic_album_themed)
                .into(holder.albumCover);

        // Selection UI
        if (selectedAlbums.contains(album)) {
            holder.selectionOverlay.setVisibility(View.VISIBLE);
            holder.icSelected.setVisibility(View.VISIBLE);
        } else {
            holder.selectionOverlay.setVisibility(View.GONE);
            holder.icSelected.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (isSelectionMode) {
                toggleSelection(album, position);
            } else {
                Intent intent = new Intent(context, AlbumDetailActivity.class);
                intent.putExtra("album_name", album.getName());
                context.startActivity(intent);
            }
        });

        holder.itemView.setOnLongClickListener(v -> {
            if (!isSelectionMode) {
                isSelectionMode = true;
                toggleSelection(album, position);
                return true;
            }
            return false;
        });
    }

    private void toggleSelection(Album album, int position) {
        if (selectedAlbums.contains(album)) {
            selectedAlbums.remove(album);
        } else {
            selectedAlbums.add(album);
        }

        if (selectedAlbums.isEmpty()) {
            isSelectionMode = false;
        }

        notifyItemChanged(position);
        if (selectionChangeListener != null) {
            selectionChangeListener.onSelectionChanged(selectedAlbums.size());
        }
    }

    public void selectAll() {
        if (selectedAlbums.size() == albumList.size()) {
            selectedAlbums.clear();
            isSelectionMode = false;
        } else {
            selectedAlbums.addAll(albumList);
            isSelectionMode = true;
        }
        notifyDataSetChanged();
        if (selectionChangeListener != null) {
            selectionChangeListener.onSelectionChanged(selectedAlbums.size());
        }
    }

    public void clearSelection() {
        isSelectionMode = false;
        selectedAlbums.clear();
        notifyDataSetChanged();
        if (selectionChangeListener != null) {
            selectionChangeListener.onSelectionChanged(0);
        }
    }

    public List<Album> getSelectedItems() {
        return new ArrayList<>(selectedAlbums);
    }

    @Override
    public int getItemCount() {
        return albumList.size();
    }

    public static class AlbumViewHolder extends RecyclerView.ViewHolder {
        ImageView albumCover;
        TextView albumName, albumCount;
        View selectionOverlay;
        ImageView icSelected;

        public AlbumViewHolder(@NonNull View itemView) {
            super(itemView);
            albumCover = itemView.findViewById(R.id.albumCover);
            albumName = itemView.findViewById(R.id.albumName);
            albumCount = itemView.findViewById(R.id.albumCount);
            selectionOverlay = itemView.findViewById(R.id.selectionOverlay);
            icSelected = itemView.findViewById(R.id.ic_selected);
        }
    }
}
