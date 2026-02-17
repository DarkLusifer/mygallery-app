package com.example.mygallery.activities;

import android.Manifest;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.InputFilter;
import android.text.InputType;
import android.text.format.Formatter;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.view.ActionMode;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;

import com.example.mygallery.R;
import com.example.mygallery.adapters.AlbumAdapter;
import com.example.mygallery.adapters.MyImageAdapter;
import com.example.mygallery.databinding.ActivityMainBinding;
import com.example.mygallery.models.Album;
import com.example.mygallery.models.MediaFile;
import com.example.mygallery.viewmodels.MainViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_CODE_PERMISSIONS = 123;
    private ActivityMainBinding binding;
    private MyImageAdapter myImageAdapter;
    private AlbumAdapter albumAdapter;
    private MainViewModel viewModel;

    public static final int MODE_PHOTOS = 0;
    public static final int MODE_VIDEOS = 1;
    public static final int MODE_ALBUMS = 2;
    public static final int MODE_RECYCLE = 3;
    private int currentMode = MODE_PHOTOS;

    private ActivityResultLauncher<IntentSenderRequest> recycleLauncher;
    private ActionMode actionMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setSupportActionBar(binding.toolbar);

        viewModel = new ViewModelProvider(this).get(MainViewModel.class);

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            return insets;
        });

        setupRecyclerView();
        setupBottomNavigation();
        observeViewModel();

        recycleLauncher = registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        viewModel.refreshMedia();
                    }
                }
        );

        checkAndRequestPermissions();
    }

    private void setupRecyclerView() {
        binding.recyclerView.setHasFixedSize(true);
        GridLayoutManager layoutManager = new GridLayoutManager(this, 3);
        layoutManager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                if (currentMode != MODE_ALBUMS && myImageAdapter != null) {
                    try {
                        if (myImageAdapter.getItemViewType(position) == 0) { // TYPE_HEADER
                            return 3;
                        }
                    } catch (Exception e) {
                        return 1;
                    }
                }
                return 1;
            }
        });
        binding.recyclerView.setLayoutManager(layoutManager);
    }

    private void setupBottomNavigation() {
        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_photos) {
                currentMode = MODE_PHOTOS;
            } else if (id == R.id.nav_videos) {
                currentMode = MODE_VIDEOS;
            } else if (id == R.id.nav_albums) {
                currentMode = MODE_ALBUMS;
            } else if (id == R.id.nav_recycle) {
                currentMode = MODE_RECYCLE;
            }
            if (actionMode != null) actionMode.finish();
            invalidateOptionsMenu();
            viewModel.setCurrentMode(currentMode);
            updateTitle();
            return true;
        });
    }

    private void observeViewModel() {
        viewModel.getGroupedMediaList().observe(this, groupedItems -> {
            if (currentMode != MODE_ALBUMS) {
                List<MediaFile> rawList = viewModel.getRawMediaList().getValue();
                if (groupedItems == null || groupedItems.isEmpty()) {
                    binding.tvEmpty.setVisibility(View.VISIBLE);
                    binding.tvEmpty.setText(currentMode == MODE_VIDEOS ? "No Videos found" : 
                            (currentMode == MODE_RECYCLE ? "Recycle Bin is empty" : "No Media found"));
                    binding.recyclerView.setVisibility(View.GONE);
                } else {
                    binding.tvEmpty.setVisibility(View.GONE);
                    binding.recyclerView.setVisibility(View.VISIBLE);
                    myImageAdapter = new MyImageAdapter(this, groupedItems, rawList != null ? rawList : new ArrayList<>(), currentMode);
                    myImageAdapter.setSelectionChangeListener(count -> updateActionMode(count));
                    binding.recyclerView.setAdapter(myImageAdapter);
                }
            }
        });

        viewModel.getAlbums().observe(this, albums -> {
            if (currentMode == MODE_ALBUMS) {
                if (albums == null || albums.isEmpty()) {
                    binding.tvEmpty.setVisibility(View.VISIBLE);
                    binding.tvEmpty.setText("No Albums found");
                    binding.recyclerView.setVisibility(View.GONE);
                } else {
                    binding.tvEmpty.setVisibility(View.GONE);
                    binding.recyclerView.setVisibility(View.VISIBLE);
                    albumAdapter = new AlbumAdapter(this, albums);
                    albumAdapter.setSelectionChangeListener(count -> updateActionMode(count));
                    binding.recyclerView.setAdapter(albumAdapter);
                }
            }
        });
    }

    private void updateActionMode(int count) {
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
    }

    private void updateTitle() {
        if (getSupportActionBar() != null) {
            if (currentMode == MODE_PHOTOS) getSupportActionBar().setTitle("Photos");
            else if (currentMode == MODE_VIDEOS) getSupportActionBar().setTitle("Videos");
            else if (currentMode == MODE_ALBUMS) getSupportActionBar().setTitle("Albums");
            else getSupportActionBar().setTitle("Recycle Bin");
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        if (currentMode == MODE_ALBUMS) {
            getMenuInflater().inflate(R.menu.main_menu, menu);
            return true;
        }
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_add_album) {
            showCreateAlbumDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showCreateAlbumDialog() {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
        builder.setTitle("New Album");

        final EditText input = new EditText(this);
        input.setHint("Please enter the album name");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(20)});

        FrameLayout container = new FrameLayout(this);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        int margin = (int) (16 * getResources().getDisplayMetrics().density);
        params.leftMargin = margin;
        params.rightMargin = margin;
        params.topMargin = margin / 2;
        input.setLayoutParams(params);
        container.addView(input);

        builder.setView(container);

        builder.setPositiveButton("Done", (dialog, which) -> {
            String albumName = input.getText().toString().trim();
            if (!albumName.isEmpty()) {
                createNewAlbum(albumName);
            } else {
                Toast.makeText(this, "Album name cannot be empty", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());

        builder.show();
    }

    private void createNewAlbum(String albumName) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + File.separator + albumName);
            values.put(MediaStore.Images.Media.IS_PENDING, 1);

            Uri collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            Uri albumUri = getContentResolver().insert(collection, values);

            if (albumUri != null) {
                Toast.makeText(this, "Album created: " + albumName, Toast.LENGTH_SHORT).show();
                viewModel.refreshMedia();
            } else {
                Toast.makeText(this, "Failed to create album", Toast.LENGTH_SHORT).show();
            }
        } else {
            File file = new File(Environment.getExternalStorageDirectory() + File.separator + Environment.DIRECTORY_PICTURES + File.separator + albumName);
            if (!file.exists()) {
                if (file.mkdirs()) {
                    Toast.makeText(this, "Album created: " + albumName, Toast.LENGTH_SHORT).show();
                    viewModel.refreshMedia();
                } else {
                    Toast.makeText(this, "Failed to create album", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(this, "Album already exists", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasPermissions()) {
            viewModel.refreshMedia();
        } else {
            checkAndRequestPermissions();
        }
    }

    private final ActionMode.Callback actionModeCallback = new ActionMode.Callback() {
        @Override
        public boolean onCreateActionMode(ActionMode mode, Menu menu) {
            if (currentMode == MODE_ALBUMS) {
                mode.getMenuInflater().inflate(R.menu.album_selection_menu, menu);
            } else if (currentMode == MODE_RECYCLE) {
                mode.getMenuInflater().inflate(R.menu.recycle_selection_menu, menu);
            } else {
                mode.getMenuInflater().inflate(R.menu.selection_menu, menu);
            }
            return true;
        }

        @Override
        public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
            return false;
        }

        @Override
        public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
            int id = item.getItemId();

            if (currentMode == MODE_ALBUMS) {
                List<Album> selected = albumAdapter.getSelectedItems();
                if (id == R.id.action_select_all) {
                    albumAdapter.selectAll();
                    return true;
                } else if (id == R.id.action_delete) {
                    deleteMultipleAlbums(selected);
                    mode.finish();
                    return true;
                }
            } else {
                List<MediaFile> selected = myImageAdapter.getSelectedItems();
                if (id == R.id.action_select_all) {
                    myImageAdapter.selectAll();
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
                } else if (id == R.id.action_copy) {
                    showAlbumSelectionDialog(selected, false);
                    mode.finish();
                    return true;
                } else if (id == R.id.action_move) {
                    showAlbumSelectionDialog(selected, true);
                    mode.finish();
                    return true;
                } else if (id == R.id.action_delete) {
                    deleteMultiple(selected);
                    mode.finish();
                    return true;
                } else if (id == R.id.action_restore) {
                    restoreMultiple(selected);
                    mode.finish();
                    return true;
                } else if (id == R.id.action_delete_permanently) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Delete Permanently?")
                            .setMessage("Items will be deleted forever.")
                            .setPositiveButton("Delete", (d, w) -> {
                                deleteMultiplePermanently(selected);
                                mode.finish();
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                    return true;
                }
            }
            return false;
        }

        @Override
        public void onDestroyActionMode(ActionMode mode) {
            if (myImageAdapter != null) {
                myImageAdapter.clearSelection();
            }
            if (albumAdapter != null) {
                albumAdapter.clearSelection();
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

    private void deleteMultipleAlbums(List<Album> selected) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Albums")
                .setMessage("Are you sure you want to delete these albums and all their contents?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    for (Album album : selected) {
                        Toast.makeText(this, "Deleting: " + album.getName(), Toast.LENGTH_SHORT).show();
                    }
                    viewModel.refreshMedia();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showAlbumSelectionDialog(List<MediaFile> files, boolean isMove) {
        viewModel.getAlbums().observe(this, albums -> {
            if (albums == null) return;
            String[] albumNames = new String[albums.size()];
            for (int i = 0; i < albums.size(); i++) {
                albumNames[i] = albums.get(i).getName();
            }

            new MaterialAlertDialogBuilder(this)
                    .setTitle(isMove ? "Move to" : "Copy to")
                    .setItems(albumNames, (dialog, which) -> {
                        String target = albumNames[which];
                        if (isMove) {
                            viewModel.moveMedia(files, target);
                        } else {
                            viewModel.copyMedia(files, target);
                        }
                    })
                    .setNeutralButton("+ New Album", (dialog, which) -> {
                        showCreateAlbumDialog();
                    })
                    .show();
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

    private void deleteMultiple(List<MediaFile> selected) {
        List<Uri> uris = selected.stream().map(MediaFile::getUri).collect(Collectors.toList());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            PendingIntent pendingIntent = MediaStore.createTrashRequest(getContentResolver(), uris, true);
            try {
                recycleLauncher.launch(new IntentSenderRequest.Builder(pendingIntent.getIntentSender()).build());
            } catch (Exception e) { e.printStackTrace(); }
        } else {
            for (Uri uri : uris) getContentResolver().delete(uri, null, null);
            viewModel.refreshMedia();
        }
    }

    private boolean hasPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED;
        } else {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }
    }

    private void checkAndRequestPermissions() {
        String[] permissions;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions = new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO};
        } else {
            permissions = new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
        }

        if (!hasPermissions()) {
            ActivityCompat.requestPermissions(this, permissions, REQUEST_CODE_PERMISSIONS);
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(this, permissions, REQUEST_CODE_PERMISSIONS);
                } else {
                    viewModel.refreshMedia();
                }
            } else {
                viewModel.refreshMedia();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CODE_PERMISSIONS) {
            if (hasPermissions()) {
                viewModel.refreshMedia();
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, "Showing selected media. For full access, allow in settings.", Toast.LENGTH_LONG).show();
                    viewModel.refreshMedia();
                } else {
                    Toast.makeText(this, "Permissions denied. Cannot load media.", Toast.LENGTH_SHORT).show();
                    binding.tvEmpty.setVisibility(View.VISIBLE);
                    binding.tvEmpty.setText("Permission required. Please grant access in settings.");
                    binding.recyclerView.setVisibility(View.GONE);
                }
            }
        }
    }
}
