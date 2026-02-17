package com.example.mygallery.utils;

import com.example.mygallery.models.MediaFile;
import java.util.List;

public class MediaDataHolder {
    private static List<MediaFile> mediaList;
    private static MediaDataHolder instance;

    private MediaDataHolder() {}

    public static MediaDataHolder getInstance() {
        if (instance == null) {
            instance = new MediaDataHolder();
        }
        return instance;
    }

    public List<MediaFile> getMediaList() {
        return mediaList;
    }

    public void setMediaList(List<MediaFile> list) {
        mediaList = list;
    }
}
