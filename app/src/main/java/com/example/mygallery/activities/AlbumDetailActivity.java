package com.example.mygallery.activities;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.format.DateUtils;
import android.text.format.Formatter;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.view.ActionMode;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mygallery.R;
import com.example.mygallery.adapters.MyImageAdapter;
import com.example.mygallery.models.GalleryItem;
import com.example.mygallery.models.MediaFile;
import com.example.mygallery.repositories.MediaRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class AlbumDetailActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private TextView tvEmpty;
    private MyImageAdapter adapter;
    private String albumName;
    private MediaRepository mediaRepository;
    private ActionMode actionMode;
    private ActivityResultLauncher<IntentSenderRequest> recycleLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_album_detail);

        albumName = getIntent().getStringExtra("album_name");
        mediaRepository = new MediaRepository(this);
        
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(albumName);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        recyclerView = findViewById(R.id.recyclerView);
        tvEmpty = findViewById(R.id.tvEmpty);
        recyclerView.setHasFixedSize(true);

        GridLayoutManager layoutManager = new GridLayoutManager(this, 3);
        layoutManager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                if (adapter != null && adapter.getItemViewType(position) == 0) { // TYPE_HEADER = 0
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
                        loadAlbumMedia();
                    }
                }
        );

        loadAlbumMedia();
    }

    private void loadAlbumMedia() {
        mediaRepository.getAllMedia(allMedia -> {
            List<MediaFile> albumMedia = new ArrayList<>();
            for (MediaFile file : allMedia) {
                if (albumName.equals(file.getBucketName())) {
                    albumMedia.add(file);
                }
            }

            // Sort by date added descending
            albumMedia.sort((a, b) -> Long.compare(b.getDateAdded(), a.getDateAdded()));
            
            List<GalleryItem> groupedItems = groupMediaItems(albumMedia);

            runOnUiThread(() -> {
                if (albumMedia.isEmpty()) {
                    tvEmpty.setVisibility(View.VISIBLE);
                    recyclerView.setVisibility(View.GONE);
                } else {
                    tvEmpty.setVisibility(View.GONE);
                    recyclerView.setVisibility(View.VISIBLE);
                    adapter = new MyImageAdapter(this, groupedItems, albumMedia, MainActivity.MODE_PHOTOS);
                    adapter.setSelectionChangeListener(count -> {
                        if (count > 0) {
                            if (actionMode == null) {
                                actionMode = startSupportActionMode(actionModeCallback);
                            }
                            if (actionMode != null) {
                                actionMode.setTitle(count + " selected");
                                Menu menu = actionMode.getMenu();
                                MenuItem infoItem = menu.findItem(R.id.action_info);
                                if (infoItem != null) {
                                    infoItem.setVisible(count == 1);
                                }
                            }
                        } else if (actionMode != null) {
                            actionMode.finish();
                        }
                    });
                    recyclerView.setAdapter(adapter);
                }
            });
        });
    }

    private List<GalleryItem> groupMediaItems(List<MediaFile> mediaList) {
        List<GalleryItem> grouped = new ArrayList<>();
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
        String lastDate = "";

        for (MediaFile media : mediaList) {
            long timestamp = media.getDateAdded() * 1000L;
            String dateStr;

            if (DateUtils.isToday(timestamp)) {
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
            mode.getMenuInflater().inflate(R.menu.selection_menu, menu);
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

            if (id == R.id.action_select_all) {
                adapter.selectAll();
                return true;
            } else if (id == R.id.action_share) {
                shareMultiple(selected);
                mode.finish();
                return true;
            } else if (id == R.id.action_info) {
                if (!selected.isEmpty()) {
                    showDetailsDialog(selected.get(0));
                }
                return true;
            } else if (id == R.id.action_delete) {
                deleteMultiple(selected);
                mode.finish();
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

    private void showDetailsDialog(MediaFile media) {
        String size = Formatter.formatShortFileSize(this, media.getSize());
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault());
        String date = sdf.format(new Date(media.getDateAdded() * 1000));

        String details = "Name: " + media.getName() + "\n\n" +
                "Path: " + media.getPath() + "\n\n" +
                "Size: " + size + "\n\n" +
                "Date: " + date;

        new MaterialAlertDialogBuilder(this)
                .setTitle("Details")
                .setMessage(details)
                .setPositiveButton("OK", null)
                .show();
    }

    private void showAlbumSelectionDialog(List<MediaFile> files, boolean isMove) {
        mediaRepository.getAlbums(albums -> {
            String[] albumNames = new String[albums.size()];
            for (int i = 0; i < albums.size(); i++) {
                albumNames[i] = albums.get(i).getName();
            }

            runOnUiThread(() -> {
                new MaterialAlertDialogBuilder(this)
                        .setTitle(isMove ? "Move to" : "Copy to")
                        .setItems(albumNames, (dialog, which) -> {
                            String target = albumNames[which];
                            if (isMove) {
                                mediaRepository.moveMedia(files, target, success -> {
                                    runOnUiThread(() -> {
                                        if (success) Toast.makeText(this, "Moved successfully", Toast.LENGTH_SHORT).show();
                                        loadAlbumMedia();
                                    });
                                });
                            } else {
                                mediaRepository.copyMedia(files, target, success -> {
                                    runOnUiThread(() -> {
                                        if (success) Toast.makeText(this, "Copied successfully", Toast.LENGTH_SHORT).show();
                                        loadAlbumMedia();
                                    });
                                });
                            }
                        })
                        .show();
            });
        });
    }

    private void shareMultiple(List<MediaFile> selected) {
        ArrayList<Uri> uris = new ArrayList<>();
        for (MediaFile m : selected) uris.add(m.getUri());
        
        Intent intent = new Intent(Intent.ACTION_SEND_MULTIPLE);
        intent.setType("*/*");
        intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(intent, "Share Media"));
    }

    private void deleteMultiple(List<MediaFile> selected) {
        List<Uri> uris = selected.stream().map(MediaFile::getUri).collect(Collectors.toList());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            PendingIntent pendingIntent = MediaStore.createTrashRequest(getContentResolver(), uris, true);
            try {
                recycleLauncher.launch(new IntentSenderRequest.Builder(pendingIntent.getIntentSender()).build());
            } catch (Exception e) { e.printStackTrace(); }
        } else {
            for (Uri uri : uris) getContentResolver().delete(uri, null, null);
            loadAlbumMedia();
        }
    }
}
