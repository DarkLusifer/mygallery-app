package com.example.mygallery.activities;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.example.mygallery.R;
import com.example.mygallery.adapters.ViewPagerAdapter;
import com.example.mygallery.databinding.ActivityImageViewerBinding;
import com.example.mygallery.models.MediaFile;
import com.example.mygallery.repositories.MediaRepository;
import com.example.mygallery.utils.MediaDataHolder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ImageViewerActivity extends AppCompatActivity implements ViewPagerAdapter.OnItemClickListener {

    private ActivityImageViewerBinding binding;
    private List<MediaFile> mediaList;
    private int currentPosition;
    private ViewPagerAdapter adapter;
    private ActivityResultLauncher<IntentSenderRequest> recycleLauncher;
    private boolean areControlsVisible = true;
    private int mode;
    private MediaRepository mediaRepository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityImageViewerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        mediaRepository = new MediaRepository(this);

        recycleLauncher = registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        refreshAfterRecycle();
                    }
                }
        );

        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;

        String action = intent.getAction();
        if (Intent.ACTION_VIEW.equals(action) ||
            Intent.ACTION_EDIT.equals(action) ||
            "com.android.camera.action.REVIEW".equals(action) ||
            "android.provider.MediaStore.ACTION_REVIEW".equals(action)) {

            Uri uri = intent.getData();
            if (uri != null) {
                loadAllMediaAndSetPosition(uri);
            } else {
                finish();
            }
        } else {
            mediaList = MediaDataHolder.getInstance().getMediaList();
            currentPosition = intent.getIntExtra("position", 0);
            mode = intent.getIntExtra("mode", MainActivity.MODE_PHOTOS);
            initializeUI();
        }
    }

    private void loadAllMediaAndSetPosition(Uri targetUri) {
        mediaRepository.getAllMedia(allMedia -> {
            runOnUiThread(() -> {
                mediaList = allMedia;
                currentPosition = -1;

                if (mediaList != null) {
                    for (int i = 0; i < mediaList.size(); i++) {
                        if (mediaList.get(i).getUri().equals(targetUri)) {
                            currentPosition = i;
                            break;
                        }
                    }
                }

                if (currentPosition == -1) {
                    MediaFile externalFile = getMediaFileFromUri(targetUri);
                    if (mediaList == null) mediaList = new ArrayList<>();
                    mediaList.add(0, externalFile);
                    currentPosition = 0;
                }

                mode = MainActivity.MODE_PHOTOS;
                initializeUI();
            });
        });
    }

    private void initializeUI() {
        if (mediaList == null || mediaList.isEmpty()) {
            Toast.makeText(this, "Could not load media", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        MediaDataHolder.getInstance().setMediaList(mediaList);

        setupViewPager();
        setupToolbar();
        setupButtons();
        updateUIForMode();
    }

    private MediaFile getMediaFileFromUri(Uri uri) {
        long id = -1; String name = "Media"; String path = ""; long size = 0;
        long dateAdded = System.currentTimeMillis() / 1000;
        String mimeType = getContentResolver().getType(uri);
        boolean isVideo = mimeType != null && mimeType.startsWith("video/");
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idIndex = cursor.getColumnIndex(MediaStore.MediaColumns._ID);
                if (idIndex != -1) id = cursor.getLong(idIndex);
                int nameIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
                if (nameIndex != -1) name = cursor.getString(nameIndex);
                int pathIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DATA);
                if (pathIndex != -1) path = cursor.getString(pathIndex);
                int sizeIndex = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE);
                if (sizeIndex != -1) size = cursor.getLong(sizeIndex);
                int dateIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED);
                if (dateIndex != -1) dateAdded = cursor.getLong(dateIndex);
            }
        } catch (Exception e) { e.printStackTrace(); }
        return new MediaFile(id, name, path, uri, size, dateAdded, mimeType, isVideo, "", "");
    }

    private void setupViewPager() {
        adapter = new ViewPagerAdapter(mediaList, this);
        binding.viewPager.setAdapter(adapter);
        binding.viewPager.setCurrentItem(currentPosition, false);

        binding.viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                currentPosition = position;
                updateToolbarTitle();
            }
        });
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            updateToolbarTitle();
        }
        binding.toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void updateToolbarTitle() {
        if (getSupportActionBar() != null && mediaList != null && currentPosition >= 0 && currentPosition < mediaList.size()) {
            getSupportActionBar().setTitle(mediaList.get(currentPosition).getName());
        }
    }

    private void setupButtons() {
        binding.bottomControls.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.btnShare) { shareMedia(); return true; }
            else if (itemId == R.id.btnEdit) { editMedia(); return true; }
            else if (itemId == R.id.btnRotate) { rotateMedia(); return true; }
            else if (itemId == R.id.btnDelete) {
                if (mode == MainActivity.MODE_RECYCLE) confirmDeletePermanently();
                else confirmDelete();
                return true;
            } else if (itemId == R.id.btnInfo) {
                if (mode == MainActivity.MODE_RECYCLE) restoreMedia();
                else showDetails();
                return true;
            }
            return false;
        });
    }

    private void rotateMedia() { if (adapter != null) adapter.rotateImage(currentPosition); }

    private void shareMedia() {
        MediaFile media = mediaList.get(currentPosition);
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType(media.isVideo() ? "video/*" : "image/*");
        shareIntent.putExtra(Intent.EXTRA_STREAM, media.getUri());
        shareIntent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(shareIntent, "Share Media"));
    }

    private void editMedia() {
        MediaFile currentMedia = mediaList.get(currentPosition);
        Intent intent = new Intent(this, EditMediaActivity.class);
        intent.putExtra("mediaUri", currentMedia.getUri());
        intent.putExtra("isVideo", currentMedia.isVideo());
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(intent);
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Move to Recycle Bin")
                .setMessage("Are you sure you want to move this to recycle bin?")
                .setPositiveButton("Move", (dialog, which) -> deleteMedia())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteMedia() {
        MediaFile media = mediaList.get(currentPosition);
        List<Uri> uriList = Collections.singletonList(media.getUri());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            PendingIntent pendingIntent = MediaStore.createTrashRequest(getContentResolver(), uriList, true);
            try { recycleLauncher.launch(new IntentSenderRequest.Builder(pendingIntent.getIntentSender()).build()); }
            catch (Exception e) { e.printStackTrace(); }
        } else {
            getContentResolver().delete(media.getUri(), null, null);
            refreshAfterRecycle();
        }
    }

    private void confirmDeletePermanently() {
        new AlertDialog.Builder(this)
                .setTitle("Delete Permanently?")
                .setMessage("This item will be deleted forever.")
                .setPositiveButton("Delete", (dialog, which) -> deletePermanently())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deletePermanently() {
        MediaFile media = mediaList.get(currentPosition);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            List<Uri> uris = Collections.singletonList(media.getUri());
            PendingIntent pendingIntent = MediaStore.createDeleteRequest(getContentResolver(), uris);
            try { recycleLauncher.launch(new IntentSenderRequest.Builder(pendingIntent.getIntentSender()).build()); }
            catch (Exception e) { e.printStackTrace(); }
        }
    }

    private void restoreMedia() {
        MediaFile media = mediaList.get(currentPosition);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            List<Uri> uris = Collections.singletonList(media.getUri());
            PendingIntent pendingIntent = MediaStore.createTrashRequest(getContentResolver(), uris, false);
            try { recycleLauncher.launch(new IntentSenderRequest.Builder(pendingIntent.getIntentSender()).build()); }
            catch (Exception e) { e.printStackTrace(); }
        }
    }

    private void showDetails() {
        MediaFile media = mediaList.get(currentPosition);
        String details = "Name: " + media.getName() + "\nPath: " + media.getPath() + "\nSize: " + (media.getSize() / 1024) + " KB\nDate: " + new java.util.Date(media.getDateAdded() * 1000);
        new AlertDialog.Builder(this).setTitle("Details").setMessage(details).setPositiveButton("OK", null).show();
    }

    private void refreshAfterRecycle() {
        mediaList.remove(currentPosition);
        if (mediaList.isEmpty()) finish();
        else {
            if (currentPosition >= mediaList.size()) currentPosition = mediaList.size() - 1;
            adapter.notifyDataSetChanged();
            updateToolbarTitle();
        }
    }

    private void updateUIForMode() {
        if (mode == MainActivity.MODE_RECYCLE) {
            binding.bottomControls.getMenu().findItem(R.id.btnEdit).setVisible(false);
            binding.bottomControls.getMenu().findItem(R.id.btnRotate).setVisible(false);
            binding.bottomControls.getMenu().findItem(R.id.btnShare).setVisible(false);
            binding.bottomControls.getMenu().findItem(R.id.btnDelete).setIcon(R.drawable.ic_delete);
            binding.bottomControls.getMenu().findItem(R.id.btnInfo).setIcon(R.drawable.ic_restore);
            binding.bottomControls.getMenu().findItem(R.id.btnInfo).setTitle("Restore");
        }
    }

    @Override public void onItemClick() { if (areControlsVisible) hideControls(); else showControls(); }

    @Override
    public void onPlayClick(int position) {
        Intent intent = new Intent(this, VideoPlayerActivity.class);
        intent.putExtra("position", position);
        startActivity(intent);
    }

    private void hideControls() {
        binding.appBar.animate().translationY(-binding.appBar.getHeight()).setDuration(300).start();
        binding.bottomControls.animate().translationY(binding.bottomControls.getHeight()).setDuration(300).start();
        
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.hide(WindowInsetsCompat.Type.systemBars());
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        
        areControlsVisible = false;
    }

    private void showControls() {
        binding.appBar.animate().translationY(0).setDuration(300).start();
        binding.bottomControls.animate().translationY(0).setDuration(300).start();
        
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.show(WindowInsetsCompat.Type.systemBars());

        areControlsVisible = true;
    }
}
