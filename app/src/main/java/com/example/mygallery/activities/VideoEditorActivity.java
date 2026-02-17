package com.example.mygallery.activities;

import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.SeekBar;
import android.widget.Toast;

import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.Effect;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.HslAdjustment;
import androidx.media3.effect.Presentation;
import androidx.media3.effect.RgbAdjustment;
import androidx.media3.effect.ScaleAndRotateTransformation;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.Transformer;

import com.example.mygallery.databinding.ActivityVideoEditorBinding;
import com.google.common.collect.ImmutableList;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

@OptIn(markerClass = UnstableApi.class)
public class VideoEditorActivity extends AppCompatActivity {

    private ActivityVideoEditorBinding binding;
    private ExoPlayer player;
    private Uri videoUri;
    private final List<Effect> videoEffects = new ArrayList<>();
    private float rotationDegrees = 0f;
    private long startTimeMs = 0;
    private long endTimeMs = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityVideoEditorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        videoUri = getIntent().getParcelableExtra("videoUri");
        if (videoUri == null) {
            finish();
            return;
        }

        initializePlayer();
        setupButtons();
        setupTrimSeekBars();
    }

    private void initializePlayer() {
        player = new ExoPlayer.Builder(this).build();
        binding.playerView.setPlayer(player);
        
        MediaItem mediaItem = MediaItem.fromUri(videoUri);
        player.setMediaItem(mediaItem);
        player.prepare();
        player.addListener(new androidx.media3.common.Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int state) {
                if (state == ExoPlayer.STATE_READY && endTimeMs == 0) {
                    endTimeMs = player.getDuration();
                    binding.sbStart.setMax((int) endTimeMs);
                    binding.sbEnd.setMax((int) endTimeMs);
                    binding.sbEnd.setProgress((int) endTimeMs);
                }
            }
        });
        player.play();
    }

    private void setupButtons() {
        binding.btnNormal.setOnClickListener(v -> applyEffect(null));
        binding.btnGrayscale.setOnClickListener(v -> applyEffect(new HslAdjustment.Builder().adjustSaturation(-1.0f).build()));
        binding.btnSepia.setOnClickListener(v -> applyEffect(new RgbAdjustment.Builder().setRedScale(1.2f).setGreenScale(1.0f).setBlueScale(0.8f).build()));
        
        binding.btnRotate.setOnClickListener(v -> {
            rotationDegrees = (rotationDegrees + 90f) % 360f;
            applyEffect(null); // Triggers re-apply of all effects including rotation
        });

        binding.btnCancel.setOnClickListener(v -> finish());
        binding.btnSave.setOnClickListener(v -> saveVideo());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupTrimSeekBars() {
        binding.sbStart.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    startTimeMs = progress;
                    if (startTimeMs >= endTimeMs) {
                        startTimeMs = endTimeMs - 100;
                        seekBar.setProgress((int) startTimeMs);
                    }
                    player.seekTo(startTimeMs);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        binding.sbEnd.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    endTimeMs = progress;
                    if (endTimeMs <= startTimeMs) {
                        endTimeMs = startTimeMs + 100;
                        seekBar.setProgress((int) endTimeMs);
                    }
                    player.seekTo(endTimeMs);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void applyEffect(Effect effect) {
        videoEffects.clear();
        if (effect != null) {
            videoEffects.add(effect);
        }
        if (rotationDegrees != 0) {
            videoEffects.add(new ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(rotationDegrees)
                    .build());
        }
        
        if (player != null) {
            player.setVideoEffects(videoEffects);
        }
    }

    private void saveVideo() {
        binding.progressBar.setVisibility(View.VISIBLE);
        binding.btnSave.setEnabled(false);

        File outputDir = new File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "MyGallery_Edits");
        if (!outputDir.exists()) outputDir.mkdirs();
        File outputFile = new File(outputDir, "edit_" + System.currentTimeMillis() + ".mp4");

        Transformer transformer = new Transformer.Builder(this)
                .addListener(new Transformer.Listener() {
                    @Override
                    public void onCompleted(Composition composition, ExportResult exportResult) {
                        runOnUiThread(() -> {
                            binding.progressBar.setVisibility(View.GONE);
                            Toast.makeText(VideoEditorActivity.this, "Video saved successfully", Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    }
                    @Override
                    public void onError(Composition composition, ExportResult exportResult, ExportException exportException) {
                        runOnUiThread(() -> {
                            binding.progressBar.setVisibility(View.GONE);
                            binding.btnSave.setEnabled(true);
                            Toast.makeText(VideoEditorActivity.this, "Export failed: " + exportException.getMessage(), Toast.LENGTH_SHORT).show();
                        });
                    }
                })
                .build();

        MediaItem mediaItem = new MediaItem.Builder()
                .setUri(videoUri)
                .setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(startTimeMs)
                        .setEndPositionMs(endTimeMs)
                        .build())
                .build();

        EditedMediaItem editedMediaItem = new EditedMediaItem.Builder(mediaItem)
                .setEffects(new Effects(ImmutableList.of(), ImmutableList.copyOf(videoEffects)))
                .build();

        transformer.start(editedMediaItem, outputFile.getAbsolutePath());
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
