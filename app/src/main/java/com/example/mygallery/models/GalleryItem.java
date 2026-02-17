package com.example.mygallery.models;

public class GalleryItem {
    public static final int TYPE_HEADER = 0;
    public static final int TYPE_MEDIA = 1;

    private final int type;
    private final String date;
    private final MediaFile mediaFile;

    public GalleryItem(String date) {
        this.type = TYPE_HEADER;
        this.date = date;
        this.mediaFile = null;
    }

    public GalleryItem(MediaFile mediaFile) {
        this.type = TYPE_MEDIA;
        this.mediaFile = mediaFile;
        this.date = null;
    }

    public int getType() {
        return type;
    }

    public String getDate() {
        return date;
    }

    public MediaFile getMediaFile() {
        return mediaFile;
    }
}
