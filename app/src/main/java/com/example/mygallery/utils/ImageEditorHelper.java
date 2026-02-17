package com.example.mygallery.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import jp.co.cyberagent.android.gpuimage.filter.*;

public class ImageEditorHelper {
    
    public static GPUImageFilter getFilterByType(String type) {
        switch (type) {
            case "Grayscale": return new GPUImageGrayscaleFilter();
            case "Sepia": return new GPUImageSepiaToneFilter();
            case "Sketch": return new GPUImageSketchFilter();
            case "Vignette": return new GPUImageVignetteFilter();
            case "Invert": return new GPUImageColorInvertFilter();
            case "Posterize": return new GPUImagePosterizeFilter();
            default: return new GPUImageFilter();
        }
    }

    public static GPUImageFilterGroup createFilterGroup(
            GPUImageFilter baseFilter,
            GPUImageBrightnessFilter brightness,
            GPUImageContrastFilter contrast,
            GPUImageSaturationFilter saturation,
            GPUImageWhiteBalanceFilter whiteBalance,
            GPUImageSharpenFilter sharpen,
            GPUImageGaussianBlurFilter blur) {
        
        GPUImageFilterGroup group = new GPUImageFilterGroup();
        group.addFilter(baseFilter);
        group.addFilter(brightness);
        group.addFilter(contrast);
        group.addFilter(saturation);
        group.addFilter(whiteBalance);
        group.addFilter(sharpen);
        group.addFilter(blur);
        return group;
    }
}
