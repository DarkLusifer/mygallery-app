package com.example.mygallery.activities;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.ContentUris;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.format.DateUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.view.ActionMode;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mygallery.R;
import com.example.mygallery.adapters.MyImageAdapter;
import com.example.mygallery.models.GalleryItem;
import com.example.mygallery.models.MediaFile;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class RecycleBinActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private TextView tvEmpty;
    private List<MediaFile> trashedMedia;
    private ActivityResultLauncher<IntentSenderRequest> recycleLauncher;
    private MyImageAdapter adapter;
    private ActionMode actionMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Recycle Bin");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        recyclerView = findViewById(R.id.recyclerView);
        tvEmpty = findViewById(R.id.tvEmpty);
        
        GridLayoutManager layoutManager = new GridLayoutManager(this, 3);
        layoutManager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                if (adapter != null && adapter.getItemViewType(position) == GalleryItem.TYPE_HEADER) {
                    return 3;
                }
                return 1;
            }
        });
        recyclerView.setLayoutManager(layoutManager);

        recycleLauncher = registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        loadTrashedMedia();
                    }
                }
        );

        loadTrashedMedia();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void loadTrashedMedia() {
        trashedMedia = getTrashedMediaFiles();
        
        if (trashedMedia == null || trashedMedia.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            tvEmpty.setText("Recycle Bin is empty");
            recyclerView.setVisibility(View.GONE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
            
            trashedMedia.sort((a, b) -> Long.compare(b.getDateAdded(), a.getDateAdded()));
            List<GalleryItem> groupedItems = groupMediaItems(trashedMedia);
            
            adapter = new MyImageAdapter(this, groupedItems, trashedMedia, MainActivity.MODE_RECYCLE);
            adapter.setSelectionChangeListener(count -> {
                if (count > 0) {
                    if (actionMode == null) {
                        actionMode = startSupportActionMode(actionModeCallback);
                    }
                    if (actionMode != null) {
                        actionMode.setTitle(count + " selected");
                    }
                } else if (actionMode != null) {
                    actionMode.finish();
                }
            });
            recyclerView.setAdapter(adapter);
        }
    }

    private List<GalleryItem> groupMediaItems(List<MediaFile> mediaList) {
        List<GalleryItem> grouped = new ArrayList<>();
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
        String lastDate = "";

        for (MediaFile media : mediaList) {
            long timestamp = media.getDateAdded() * 1000L;
            String dateStr;

            if (timestamp <= 0) {
                dateStr = "Unknown Date";
            } else if (DateUtils.isToday(timestamp)) {
                dateStr = "Today";
            } else if (DateUtils.isToday(timestamp + DateUtils.DAY_IN_MILLIS)) {
                dateStr = "Yesterday";
            } else {
                dateStr = sdf.format(new Date(timestamp));
            }

            if (!dateStr.equals(lastDate)) {
                grouped.add(new GalleryItem(dateStr));
                lastDate = dateStr;
            }
            grouped.add(new GalleryItem(media));
        }
        return grouped;
    }

    private final ActionMode.Callback actionModeCallback = new ActionMode.Callback() {
        @Override
        public boolean onCreateActionMode(ActionMode mode, Menu menu) {
            mode.getMenuInflater().inflate(R.menu.recycle_selection_menu, menu);
            return true;
        }

        @Override
        public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
            return false;
        }

        @Override
        public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
            int id = item.getItemId();
            List<MediaFile> selected = adapter.getSelectedItems();
            if (id == R.id.action_restore) {
                restoreMultiple(selected);
                mode.finish();
                return true;
            } else if (id == R.id.action_delete_permanently) {
                showDeleteConfirmation(selected, mode);
                return true;
            }
            return false;
        }

        @Override
        public void onDestroyActionMode(ActionMode mode) {
            if (adapter != null) {
                adapter.clearSelection();
            }
            actionMode = null;
        }
    };

    private void showDeleteConfirmation(List<MediaFile> selected, ActionMode mode) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Permanently?")
                .setMessage("These items will be deleted forever from your device.")
                .setPositiveButton("Delete", (dialog, which) -> {
                    deleteMultiplePermanently(selected);
                    if (mode != null) mode.finish();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public void showRecycleOptions(MediaFile media) {
        String[] options = {"Restore", "Delete Permanently"};
        new AlertDialog.Builder(this)
                .setTitle("Options")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        restoreMultiple(Collections.singletonList(media));
                    } else {
                        showDeleteConfirmation(Collections.singletonList(media), null);
                    }
                })
                .show();
    }

    private void restoreMultiple(List<MediaFile> selected) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            List<Uri> uris = selected.stream().map(MediaFile::getUri).collect(Collectors.toList());
            PendingIntent pendingIntent = MediaStore.createTrashRequest(getContentResolver(), uris, false);
            try {
                recycleLauncher.launch(new IntentSenderRequest.Builder(pendingIntent.getIntentSender()).build());
            } catch (Exception e) { e.printStackTrace(); }
        }
    }

    private void deleteMultiplePermanently(List<MediaFile> selected) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            List<Uri> uris = selected.stream().map(MediaFile::getUri).collect(Collectors.toList());
            PendingIntent pendingIntent = MediaStore.createDeleteRequest(getContentResolver(), uris);
            try {
                recycleLauncher.launch(new IntentSenderRequest.Builder(pendingIntent.getIntentSender()).build());
            } catch (Exception e) { e.printStackTrace(); }
        }
    }

    private List<MediaFile> getTrashedMediaFiles() {
        List<MediaFile> list = new ArrayList<>();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return list;

        Uri imageCollection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {
                MediaStore.Images.Media._ID, 
                MediaStore.Images.Media.DISPLAY_NAME, 
                MediaStore.Images.Media.DATA,
                MediaStore.Images.Media.DATE_ADDED
        };
        Bundle queryArgs = new Bundle();
        queryArgs.putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY);

        try (Cursor cursor = getContentResolver().query(imageCollection, projection, queryArgs, null)) {
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME);
                int pathCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATA);
                int dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED);
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idCol);
                    String name = cursor.getString(nameCol);
                    String path = cursor.getString(pathCol);
                    long dateAdded = cursor.getLong(dateCol);
                    Uri uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
                    list.add(new MediaFile(id, name, path, uri, 0, dateAdded, "", false, null, ""));
                }
            }
        }

        Uri videoCollection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        try (Cursor cursor = getContentResolver().query(videoCollection, projection, queryArgs, null)) {
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
                int pathCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA);
                int dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED);
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idCol);
                    String name = cursor.getString(nameCol);
                    String path = cursor.getString(pathCol);
                    long dateAdded = cursor.getLong(dateCol);
                    Uri uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id);
                    list.add(new MediaFile(id, name, path, uri, 0, dateAdded, "", true, null, ""));
                }
            }
        }
        
        return list;
    }
}
