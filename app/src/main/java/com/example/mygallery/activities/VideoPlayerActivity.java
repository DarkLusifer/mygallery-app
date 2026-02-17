package com.example.mygallery.activities;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;

import com.example.mygallery.R;
import com.example.mygallery.databinding.ActivityModernPlayerBinding;
import com.example.mygallery.models.MediaFile;
import com.example.mygallery.utils.MediaDataHolder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@OptIn(markerClass = UnstableApi.class)
public class VideoPlayerActivity extends AppCompatActivity {

    private ActivityModernPlayerBinding binding;
    private ExoPlayer player;
    private GestureDetector gestureDetector;
    private boolean isLocked = false;
    private int currentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT;
    private final List<MediaFile> videoPlaylist = new ArrayList<>();
    private ActivityResultLauncher<IntentSenderRequest> recycleLauncher;
    private int mode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityModernPlayerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Fullscreen mode
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);

        recycleLauncher = registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        removeCurrentVideoFromPlaylist();
                    }
                }
        );

        initializePlayer();
        setupGestures();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (player != null) {
            player.stop();
            player.release();
            player = null;
        }
        videoPlaylist.clear();
        initializePlayer();
    }

    private void initializePlayer() {
        player = new ExoPlayer.Builder(this).build();
        binding.playerView.setPlayer(player);
        binding.playerView.setControllerShowTimeoutMs(3000);

        int initialPosition = getIntent().getIntExtra("position", -1);
        mode = getIntent().getIntExtra("mode", MainActivity.MODE_VIDEOS);
        List<MediaFile> mediaList = MediaDataHolder.getInstance().getMediaList();

        int playlistIndex = 0;
        if (mediaList != null && !mediaList.isEmpty()) {
            MediaFile initialMedia = (initialPosition >= 0 && initialPosition < mediaList.size()) ? mediaList.get(initialPosition) : null;
            
            for (MediaFile media : mediaList) {
                if (media.isVideo()) {
                    videoPlaylist.add(media);
                    player.addMediaItem(MediaItem.fromUri(media.getUri()));
                    if (initialMedia != null && media.getUri().equals(initialMedia.getUri())) {
                        playlistIndex = videoPlaylist.size() - 1;
                    }
                }
            }
        } else if (getIntent().getData() != null) {
            Uri videoUri = getIntent().getData();
            player.setMediaItem(MediaItem.fromUri(videoUri));
        }

        if (player.getMediaItemCount() > 0) {
            player.seekTo(playlistIndex, 0);
            player.prepare();
            player.play();
            
            player.addListener(new Player.Listener() {
                @Override
                public void onMediaItemTransition(MediaItem mediaItem, int reason) {
                    updateTitle();
                }
            });
            
            updateTitle();
            setupControllerButtons();
        } else {
            Toast.makeText(this, "Error: Video not found", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void updateTitle() {
        int index = player.getCurrentMediaItemIndex();
        String title = "Video Player";
        if (index >= 0 && index < videoPlaylist.size()) {
            title = videoPlaylist.get(index).getName();
        }
        TextView tvTitle = binding.playerView.findViewById(R.id.video_title);
        if (tvTitle != null) tvTitle.setText(title);
    }

    private void setupControllerButtons() {
        ImageButton btnBack = binding.playerView.findViewById(R.id.btnBack);
        ImageButton btnLock = binding.playerView.findViewById(R.id.btnLock);
        ImageButton btnSpeed = binding.playerView.findViewById(R.id.btnSpeed);
        ImageButton btnPip = binding.playerView.findViewById(R.id.btnPip);
        ImageButton btnAspect = binding.playerView.findViewById(R.id.btnAspectRatio);
        ImageButton btnShare = binding.playerView.findViewById(R.id.btnShare);
        ImageButton btnEdit = binding.playerView.findViewById(R.id.btnEdit);
        ImageButton btnDelete = binding.playerView.findViewById(R.id.btnDelete);
        TextView tvSpeed = binding.playerView.findViewById(R.id.tvSpeed);

        if (btnBack != null) btnBack.setOnClickListener(v -> finish());

        if (btnLock != null) {
            btnLock.setOnClickListener(v -> {
                isLocked = true;
                binding.playerView.hideController();
                binding.playerView.setUseController(false);
                binding.btnUnlock.setVisibility(View.VISIBLE);
            });
        }

        binding.btnUnlock.setOnClickListener(v -> {
            isLocked = false;
            binding.btnUnlock.setVisibility(View.GONE);
            binding.playerView.setUseController(true);
            binding.playerView.showController();
        });

        if (btnSpeed != null) {
            btnSpeed.setOnClickListener(v -> {
                float speed = player.getPlaybackParameters().speed;
                if (speed == 1f) speed = 1.25f;
                else if (speed == 1.25f) speed = 1.5f;
                else if (speed == 1.5f) speed = 2f;
                else speed = 1f;

                player.setPlaybackSpeed(speed);
                if (tvSpeed != null) tvSpeed.setText(speed + "x");
            });
        }

        if (btnPip != null) btnPip.setOnClickListener(v -> enterPIPMode());

        if (btnAspect != null) {
            btnAspect.setOnClickListener(v -> {
                if (currentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
                    currentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL;
                    Toast.makeText(this, "Stretch", Toast.LENGTH_SHORT).show();
                } else if (currentResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FILL) {
                    currentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM;
                    Toast.makeText(this, "Zoom", Toast.LENGTH_SHORT).show();
                } else {
                    currentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT;
                    Toast.makeText(this, "Fit", Toast.LENGTH_SHORT).show();
                }
                binding.playerView.setResizeMode(currentResizeMode);
            });
        }

        if (btnShare != null) {
            if (mode == MainActivity.MODE_RECYCLE) btnShare.setVisibility(View.GONE);
            btnShare.setOnClickListener(v -> shareCurrentVideo());
        }
        
        if (btnEdit != null) {
            if (mode == MainActivity.MODE_RECYCLE) {
                btnEdit.setImageResource(R.drawable.ic_restore);
                btnEdit.setOnClickListener(v -> restoreCurrentVideo());
            } else {
                btnEdit.setOnClickListener(v -> editCurrentVideo());
            }
        }
        
        if (btnDelete != null) {
            btnDelete.setOnClickListener(v -> {
                if (mode == MainActivity.MODE_RECYCLE) confirmDeletePermanently();
                else confirmDelete();
            });
        }
    }

    private void shareCurrentVideo() {
        int index = player.getCurrentMediaItemIndex();
        if (index >= 0 && index < videoPlaylist.size()) {
            MediaFile media = videoPlaylist.get(index);
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("video/*");
            shareIntent.putExtra(Intent.EXTRA_STREAM, media.getUri());
            shareIntent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, "Share Video"));
        }
    }

    private void editCurrentVideo() {
        int index = player.getCurrentMediaItemIndex();
        if (index >= 0 && index < videoPlaylist.size()) {
            MediaFile media = videoPlaylist.get(index);
            Intent editIntent = new Intent(this, VideoEditorActivity.class);
            editIntent.putExtra("videoUri", media.getUri());
            startActivity(editIntent);
        }
    }

    private void restoreCurrentVideo() {
        int index = player.getCurrentMediaItemIndex();
        if (index >= 0 && index < videoPlaylist.size()) {
            MediaFile media = videoPlaylist.get(index);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                List<Uri> uris = Collections.singletonList(media.getUri());
                PendingIntent pendingIntent = MediaStore.createTrashRequest(getContentResolver(), uris, false);
                try {
                    recycleLauncher.launch(new IntentSenderRequest.Builder(pendingIntent.getIntentSender()).build());
                } catch (Exception e) { e.printStackTrace(); }
            }
        }
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Move to Recycle Bin")
                .setMessage("Are you sure you want to move this video to recycle bin?")
                .setPositiveButton("Move", (dialog, which) -> deleteCurrentVideo())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDeletePermanently() {
        new AlertDialog.Builder(this)
                .setTitle("Delete Permanently?")
                .setMessage("This video will be deleted forever.")
                .setPositiveButton("Delete", (dialog, which) -> deleteCurrentVideoPermanently())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteCurrentVideo() {
        int index = player.getCurrentMediaItemIndex();
        if (index >= 0 && index < videoPlaylist.size()) {
            MediaFile media = videoPlaylist.get(index);
            List<Uri> uriList = Collections.singletonList(media.getUri());
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                PendingIntent pendingIntent = MediaStore.createTrashRequest(getContentResolver(), uriList, true);
                try {
                    recycleLauncher.launch(new IntentSenderRequest.Builder(pendingIntent.getIntentSender()).build());
                } catch (Exception e) {
                    e.printStackTrace();
                }
            } else {
                getContentResolver().delete(media.getUri(), null, null);
                removeCurrentVideoFromPlaylist();
            }
        }
    }

    private void deleteCurrentVideoPermanently() {
        int index = player.getCurrentMediaItemIndex();
        if (index >= 0 && index < videoPlaylist.size()) {
            MediaFile media = videoPlaylist.get(index);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                List<Uri> uris = Collections.singletonList(media.getUri());
                PendingIntent pendingIntent = MediaStore.createDeleteRequest(getContentResolver(), uris);
                try {
                    recycleLauncher.launch(new IntentSenderRequest.Builder(pendingIntent.getIntentSender()).build());
                } catch (Exception e) { e.printStackTrace(); }
            }
        }
    }

    private void removeCurrentVideoFromPlaylist() {
        int index = player.getCurrentMediaItemIndex();
        if (index >= 0 && index < videoPlaylist.size()) {
            videoPlaylist.remove(index);
            player.removeMediaItem(index);
            if (videoPlaylist.isEmpty()) {
                finish();
            } else {
                updateTitle();
            }
        }
    }

    private void setupGestures() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(@NonNull MotionEvent e) {
                if (isLocked) return false;
                
                float viewWidth = binding.playerView.getWidth();
                if (e.getX() > viewWidth / 2) {
                    player.seekTo(player.getCurrentPosition() + 10000);
                    Toast.makeText(VideoPlayerActivity.this, "+10 sec", Toast.LENGTH_SHORT).show();
                } else {
                    player.seekTo(player.getCurrentPosition() - 10000);
                    Toast.makeText(VideoPlayerActivity.this, "-10 sec", Toast.LENGTH_SHORT).show();
                }
                return true;
            }
            
            @Override
            public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                if (!isLocked) {
                    if (binding.playerView.isControllerFullyVisible()) {
                        binding.playerView.hideController();
                    } else {
                        binding.playerView.showController();
                    }
                }
                return true;
            }
        });

        binding.playerView.setOnTouchListener((v, event) -> {
            gestureDetector.onTouchEvent(event);
            return true;
        });
    }

    private void enterPIPMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Rational aspectRatio;
            VideoSize videoSize = player.getVideoSize();
            if (videoSize.width > 0 && videoSize.height > 0) {
                aspectRatio = new Rational(videoSize.width, videoSize.height);
                // Rational aspect ratio must be between 0.4184 and 2.3875
                float ratio = aspectRatio.floatValue();
                if (ratio < 0.4184f) aspectRatio = new Rational(4184, 10000);
                else if (ratio > 2.3875f) aspectRatio = new Rational(23875, 10000);
            } else {
                aspectRatio = new Rational(16, 9);
            }
            
            PictureInPictureParams params = new PictureInPictureParams.Builder()
                    .setAspectRatio(aspectRatio)
                    .build();
            enterPictureInPictureMode(params);
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (!isLocked && player != null && player.isPlaying()) enterPIPMode();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
