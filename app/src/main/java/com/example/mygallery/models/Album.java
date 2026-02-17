package com.example.mygallery.models;

import android.net.Uri;

public class Album {
    private final String name;
    private final Uri coverUri;
    private int count;

    public Album(String name, Uri coverUri, int count) {
        this.name = name;
        this.coverUri = coverUri;
        this.count = count;
    }

    public String getName() {
        return name;
    }

    public Uri getCoverUri() {
        return coverUri;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }
}
