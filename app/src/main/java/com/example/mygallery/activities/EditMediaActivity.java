package com.example.mygallery.activities;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.Transformer;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.example.mygallery.R;
import com.example.mygallery.adapters.ToolsAdapter;
import com.example.mygallery.databinding.ActivityEditMediaBinding;
import com.yalantis.ucrop.UCrop;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import ja.burhanrashid52.photoeditor.PhotoEditor;

@OptIn(markerClass = UnstableApi.class)
public class EditMediaActivity extends AppCompatActivity implements ToolsAdapter.OnToolSelected {

    private static final String TAG = "EditMediaActivity";
    private ActivityEditMediaBinding binding;
    private Uri mediaUri;
    private boolean isVideo;
    private ExoPlayer player;
    private PhotoEditor photoEditor;
    private Bitmap currentBitmap;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Video editing state
    private final long startTimeMs = 0;
    private long endTimeMs = 0;
    private float videoRotation = 0f;
    private int photoRotationDegrees = 0;
    private boolean isMuted = false;
    private String compressionQuality = "Medium";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityEditMediaBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        mediaUri = getIntent().getParcelableExtra("mediaUri");
        isVideo = getIntent().getBooleanExtra("isVideo", false);

        if (mediaUri == null) {
            Toast.makeText(this, "No media to edit", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setupUI();
        setupTools();
        loadMedia();
    }

    private void setupUI() {
        if (isVideo) {
            binding.playerView.setVisibility(View.VISIBLE);
            binding.photoEditorView.setVisibility(View.GONE);
            binding.gpuImageView.setVisibility(View.GONE);
            initializeVideoPlayer();
        } else {
            binding.photoEditorView.setVisibility(View.VISIBLE);
            binding.gpuImageView.setVisibility(View.GONE);
            binding.playerView.setVisibility(View.GONE);
            binding.photoEditorView.getSource().setScaleType(ImageView.ScaleType.FIT_CENTER);
        }

        binding.btnCancel.setOnClickListener(v -> finish());
        binding.btnSave.setOnClickListener(v -> saveMedia());
        binding.btnUndo.setOnClickListener(v -> { if (photoEditor != null) photoEditor.undo(); });
        binding.btnRedo.setOnClickListener(v -> { if (photoEditor != null) photoEditor.redo(); });

        binding.sbVideoTrim.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && player != null) {
                    endTimeMs = progress;
                    player.seekTo(endTimeMs);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void loadMedia() {
        if (isVideo) return;

        binding.progressBar.setVisibility(View.VISIBLE);
        Glide.with(this)
                .asBitmap()
                .load(mediaUri)
                .override(1280)
                .diskCacheStrategy(DiskCacheStrategy.NONE)
                .skipMemoryCache(true)
                .into(new CustomTarget<Bitmap>() {
                    @Override
                    public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                        currentBitmap = resource;
                        binding.photoEditorView.getSource().setImageBitmap(currentBitmap);
                        photoEditor = new PhotoEditor.Builder(EditMediaActivity.this, binding.photoEditorView)
                                .setPinchTextScalable(true)
                                .build();
                        binding.progressBar.setVisibility(View.GONE);
                    }

                    @Override
                    public void onLoadCleared(@Nullable android.graphics.drawable.Drawable placeholder) {}

                    @Override
                    public void onLoadFailed(@Nullable android.graphics.drawable.Drawable errorDrawable) {
                        loadMediaManual();
                    }
                });
    }

    private void loadMediaManual() {
        new Thread(() -> {
            try {
                InputStream is = getContentResolver().openInputStream(mediaUri);
                Bitmap bitmap = BitmapFactory.decodeStream(is);
                if (is != null) is.close();
                if (bitmap != null) {
                    final Bitmap finalBitmap = bitmap;
                    runOnUiThread(() -> {
                        currentBitmap = finalBitmap;
                        binding.photoEditorView.getSource().setImageBitmap(currentBitmap);
                        photoEditor = new PhotoEditor.Builder(EditMediaActivity.this, binding.photoEditorView)
                                .setPinchTextScalable(true)
                                .build();
                        binding.progressBar.setVisibility(View.GONE);
                    });
                }
            } catch (Exception e) {
                runOnUiThread(() -> binding.progressBar.setVisibility(View.GONE));
            }
        }).start();
    }

    private void setupTools() {
        ToolsAdapter toolsAdapter = new ToolsAdapter(this);
        binding.toolsRecycler.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        binding.toolsRecycler.setAdapter(toolsAdapter);

        List<ToolsAdapter.ToolModel> tools = new ArrayList<>();
        if (isVideo) {
            tools.add(new ToolsAdapter.ToolModel("Trim", R.drawable.ic_trim, ToolsAdapter.ToolType.TRIM));
            tools.add(new ToolsAdapter.ToolModel("Mute", R.drawable.ic_tune, ToolsAdapter.ToolType.MUTE));
            tools.add(new ToolsAdapter.ToolModel("Rotate", R.drawable.ic_rotate, ToolsAdapter.ToolType.ROTATE));
            tools.add(new ToolsAdapter.ToolModel("Compress", R.drawable.ic_edit, ToolsAdapter.ToolType.COMPRESS));
            tools.add(new ToolsAdapter.ToolModel("Frame", R.drawable.ic_photo, ToolsAdapter.ToolType.EXTRACT_FRAME));
        } else {
            tools.add(new ToolsAdapter.ToolModel("Crop", R.drawable.ic_crop, ToolsAdapter.ToolType.CROP));
            tools.add(new ToolsAdapter.ToolModel("Rotate", R.drawable.ic_rotate, ToolsAdapter.ToolType.ROTATE));
            tools.add(new ToolsAdapter.ToolModel("Draw", R.drawable.ic_brush, ToolsAdapter.ToolType.DRAW));
            tools.add(new ToolsAdapter.ToolModel("Text", R.drawable.ic_text, ToolsAdapter.ToolType.TEXT));
            tools.add(new ToolsAdapter.ToolModel("Sticker", R.drawable.ic_add, ToolsAdapter.ToolType.STICKER));
        }
        toolsAdapter.setTools(tools);
    }

    private void initializeVideoPlayer() {
        player = new ExoPlayer.Builder(this).build();
        binding.playerView.setPlayer(player);
        MediaItem mediaItem = MediaItem.fromUri(mediaUri);
        player.setMediaItem(mediaItem);
        player.prepare();
        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int state) {
                if (state == ExoPlayer.STATE_READY) {
                    if (endTimeMs == 0) {
                        endTimeMs = player.getDuration();
                        binding.sbVideoTrim.setMax((int) endTimeMs);
                        binding.sbVideoTrim.setProgress((int) endTimeMs);
                    }
                }
            }
        });
        player.play();
    }

    @Override
    public void onToolSelected(ToolsAdapter.ToolType toolType) {
        binding.adjustmentPanel.setVisibility(View.GONE);
        binding.videoTrimPanel.setVisibility(View.GONE);

        switch (toolType) {
            case CROP:
                startCrop();
                break;
            case ROTATE:
                rotateMedia();
                break;
            case DRAW:
                photoEditor.setBrushDrawingMode(true);
                Toast.makeText(this, "Drawing enabled", Toast.LENGTH_SHORT).show();
                break;
            case TEXT:
                photoEditor.addText("Edit me", R.color.white);
                break;
            case STICKER:
                Toast.makeText(this, "Stickers coming soon", Toast.LENGTH_SHORT).show();
                break;
            case TRIM:
                binding.videoTrimPanel.setVisibility(View.VISIBLE);
                break;
            case MUTE:
                isMuted = !isMuted;
                if (player != null) player.setVolume(isMuted ? 0f : 1f);
                Toast.makeText(this, isMuted ? "Muted" : "Unmuted", Toast.LENGTH_SHORT).show();
                break;
            case EXTRACT_FRAME:
                extractFrame();
                break;
            case COMPRESS:
                cycleCompression();
                break;
        }
    }

    private void startCrop() {
        if (currentBitmap == null) return;
        File editedDir = new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Edited");
        if (!editedDir.exists()) editedDir.mkdirs();
        Uri destUri = Uri.fromFile(new File(editedDir, "crop_" + System.currentTimeMillis() + ".jpg"));
        UCrop.Options options = new UCrop.Options();
        options.setFreeStyleCropEnabled(true);
        UCrop.of(mediaUri, destUri).withOptions(options).start(this);
    }

    private void rotateMedia() {
        if (isVideo) {
            videoRotation = (videoRotation + 90f) % 360f;
            Toast.makeText(this, "Rotation: " + videoRotation + "°", Toast.LENGTH_SHORT).show();
        } else {
            photoRotationDegrees = (photoRotationDegrees + 90) % 360;
            binding.photoEditorView.getSource().setRotation(photoRotationDegrees);
        }
    }

    private void saveMedia() {
        if (isVideo) exportVideo();
        else saveImage();
    }

    private void saveImage() {
        binding.progressBar.setVisibility(View.VISIBLE);
        binding.btnSave.setEnabled(false);
        File editedDir = new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Edited");
        if (!editedDir.exists()) editedDir.mkdirs();
        File file = new File(editedDir, "edit_" + System.currentTimeMillis() + ".jpg");

        photoEditor.saveAsFile(file.getAbsolutePath(), new PhotoEditor.OnSaveListener() {
            @Override
            public void onSuccess(@NonNull String imagePath) {
                runOnUiThread(() -> {
                    binding.progressBar.setVisibility(View.GONE);
                    binding.btnSave.setEnabled(true);
                    Toast.makeText(EditMediaActivity.this, "Image saved", Toast.LENGTH_SHORT).show();
                    finish();
                });
            }
            @Override
            public void onFailure(@NonNull Exception exception) {
                runOnUiThread(() -> {
                    binding.progressBar.setVisibility(View.GONE);
                    binding.btnSave.setEnabled(true);
                    Toast.makeText(EditMediaActivity.this, "Save failed", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void exportVideo() {
        binding.progressBar.setVisibility(View.VISIBLE);
        binding.btnSave.setEnabled(false);
        File moviesDir = getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        File outputDir = new File(moviesDir, "Edited Videos");
        if (!outputDir.exists()) outputDir.mkdirs();
        File outputFile = new File(outputDir, "edit_" + System.currentTimeMillis() + ".mp4");

        try {
            Transformer transformer = new Transformer.Builder(this)
                    .addListener(new Transformer.Listener() {
                        @Override
                        public void onCompleted(@NonNull Composition composition, @NonNull ExportResult exportResult) {
                            runOnUiThread(() -> {
                                binding.progressBar.setVisibility(View.GONE);
                                Toast.makeText(EditMediaActivity.this, "Video saved", Toast.LENGTH_SHORT).show();
                                finish();
                            });
                        }
                        @Override
                        public void onError(@NonNull Composition composition, @NonNull ExportResult exportResult, @NonNull ExportException exportException) {
                            runOnUiThread(() -> {
                                binding.progressBar.setVisibility(View.GONE);
                                binding.btnSave.setEnabled(true);
                                Toast.makeText(EditMediaActivity.this, "Export failed", Toast.LENGTH_SHORT).show();
                            });
                        }
                    })
                    .build();

            MediaItem.Builder mediaItemBuilder = new MediaItem.Builder().setUri(mediaUri);
            mediaItemBuilder.setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startTimeMs)
                    .setEndPositionMs(endTimeMs)
                    .build());

            EditedMediaItem editedMediaItem = new EditedMediaItem.Builder(mediaItemBuilder.build())
                    .setRemoveAudio(isMuted)
                    .build();

            transformer.start(editedMediaItem, outputFile.getAbsolutePath());
        } catch (Exception e) {
            binding.progressBar.setVisibility(View.GONE);
            binding.btnSave.setEnabled(true);
            Toast.makeText(this, "Video export setup failed", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK && requestCode == UCrop.REQUEST_CROP && data != null) {
            final Uri resultUri = UCrop.getOutput(data);
            if (resultUri != null) {
                mediaUri = resultUri;
                loadMedia();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (player != null) player.release();
    }

    private void extractFrame() {
        if (player == null) return;
        try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
            retriever.setDataSource(this, mediaUri);
            Bitmap bitmap = retriever.getFrameAtTime(player.getCurrentPosition() * 1000, MediaMetadataRetriever.OPTION_CLOSEST);
            if (bitmap != null) {
                saveBitmapToEdited(bitmap);
                Toast.makeText(this, "Frame saved to Edited", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Frame extraction failed", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveBitmapToEdited(Bitmap bitmap) {
        File editedDir = new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Edited");
        if (!editedDir.exists()) editedDir.mkdirs();
        File file = new File(editedDir, "frame_" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
        } catch (Exception e) { Log.e(TAG, "Save bitmap failed", e); }
    }

    private void cycleCompression() {
        if (compressionQuality.equals("Low")) compressionQuality = "Medium";
        else if (compressionQuality.equals("Medium")) compressionQuality = "High";
        else compressionQuality = "Low";
        Toast.makeText(this, "Quality set to: " + compressionQuality, Toast.LENGTH_SHORT).show();
    }
}
