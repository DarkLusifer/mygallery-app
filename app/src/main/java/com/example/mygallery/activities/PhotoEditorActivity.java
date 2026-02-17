package com.example.mygallery.activities;

import android.net.Uri;
import android.os.Bundle;
import android.widget.SeekBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.mygallery.databinding.ActivityPhotoEditorBinding;

import jp.co.cyberagent.android.gpuimage.filter.GPUImageBrightnessFilter;
import jp.co.cyberagent.android.gpuimage.filter.GPUImageContrastFilter;
import jp.co.cyberagent.android.gpuimage.filter.GPUImageFilter;
import jp.co.cyberagent.android.gpuimage.filter.GPUImageFilterGroup;
import jp.co.cyberagent.android.gpuimage.filter.GPUImageGrayscaleFilter;
import jp.co.cyberagent.android.gpuimage.filter.GPUImageSaturationFilter;
import jp.co.cyberagent.android.gpuimage.filter.GPUImageSepiaToneFilter;
import jp.co.cyberagent.android.gpuimage.filter.GPUImageSharpenFilter;
import jp.co.cyberagent.android.gpuimage.filter.GPUImageSketchFilter;
import jp.co.cyberagent.android.gpuimage.filter.GPUImageWhiteBalanceFilter;

public class PhotoEditorActivity extends AppCompatActivity {

    private ActivityPhotoEditorBinding binding;
    private Uri imageUri;
    private final GPUImageBrightnessFilter brightnessFilter = new GPUImageBrightnessFilter(0.0f);
    private final GPUImageContrastFilter contrastFilter = new GPUImageContrastFilter(1.0f);
    private final GPUImageSaturationFilter saturationFilter = new GPUImageSaturationFilter(1.0f);
    private final GPUImageWhiteBalanceFilter whiteBalanceFilter = new GPUImageWhiteBalanceFilter(5000f, 0f);
    private final GPUImageSharpenFilter sharpenFilter = new GPUImageSharpenFilter(0.0f);
    private GPUImageFilter currentBaseFilter = new GPUImageFilter();
    private int rotation = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPhotoEditorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        imageUri = getIntent().getParcelableExtra("imageUri");
        if (imageUri == null) {
            finish();
            return;
        }

        binding.gpuImageView.setImage(imageUri);
        updateFilters();
        setupButtons();
        setupSeekBars();
    }

    private void updateFilters() {
        GPUImageFilterGroup group = new GPUImageFilterGroup();
        group.addFilter(currentBaseFilter);
        group.addFilter(brightnessFilter);
        group.addFilter(contrastFilter);
        group.addFilter(saturationFilter);
        group.addFilter(whiteBalanceFilter);
        group.addFilter(sharpenFilter);
        binding.gpuImageView.setFilter(group);
    }

    private void setupButtons() {
        binding.btnNormal.setOnClickListener(v -> {
            currentBaseFilter = new GPUImageFilter();
            updateFilters();
        });
        binding.btnGrayscale.setOnClickListener(v -> {
            currentBaseFilter = new GPUImageGrayscaleFilter();
            updateFilters();
        });
        binding.btnSepia.setOnClickListener(v -> {
            currentBaseFilter = new GPUImageSepiaToneFilter();
            updateFilters();
        });
        binding.btnSketch.setOnClickListener(v -> {
            currentBaseFilter = new GPUImageSketchFilter();
            updateFilters();
        });

        binding.btnRotate.setOnClickListener(v -> {
            rotation = (rotation + 90) % 360;
            binding.gpuImageView.getGPUImage().setRotation(jp.co.cyberagent.android.gpuimage.util.Rotation.fromInt(rotation));
            binding.gpuImageView.requestRender();
        });

        binding.btnCancel.setOnClickListener(v -> finish());
        binding.btnSave.setOnClickListener(v -> saveImage());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupSeekBars() {
        binding.sbBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float value = (progress - 50) / 50.0f; // Range -1.0 to 1.0
                brightnessFilter.setBrightness(value);
                binding.gpuImageView.requestRender();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        binding.sbContrast.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float value = progress / 50.0f; // Range 0.0 to 2.0
                contrastFilter.setContrast(value);
                binding.gpuImageView.requestRender();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        binding.sbSaturation.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float value = progress / 50.0f; // Range 0.0 to 2.0
                saturationFilter.setSaturation(value);
                binding.gpuImageView.requestRender();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        binding.sbWarmth.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float value = 2000f + (progress * 60f); // Range 2000 to 8000
                whiteBalanceFilter.setTemperature(value);
                binding.gpuImageView.requestRender();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        binding.sbSharpness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float value = (progress - 50) / 12.5f; // Range -4.0 to 4.0
                sharpenFilter.setSharpness(value);
                binding.gpuImageView.requestRender();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void saveImage() {
        try {
            binding.gpuImageView.saveToPictures("MyGallery_Edits", "edit_" + System.currentTimeMillis() + ".jpg", (uri) -> {
                runOnUiThread(() -> {
                    Toast.makeText(this, "Image saved to Gallery", Toast.LENGTH_SHORT).show();
                    finish();
                });
            });
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Failed to save image", Toast.LENGTH_SHORT).show();
        }
    }
}
