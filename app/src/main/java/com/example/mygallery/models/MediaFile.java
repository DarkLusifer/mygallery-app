package com.example.mygallery.models;

import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;

import java.util.Objects;

public class MediaFile implements Parcelable {
    private final long id;
    private final String name;
    private final String path;
    private final Uri uri;
    private final long size;
    private final long dateAdded;
    private final String mimeType;
    private final boolean isVideo;
    private final String duration;
    private final String bucketName;

    public MediaFile(long id, String name, String path, Uri uri, long size, long dateAdded, String mimeType, boolean isVideo, String duration, String bucketName) {
        this.id = id;
        this.name = name;
        this.path = path;
        this.uri = uri;
        this.size = size;
        this.dateAdded = dateAdded;
        this.mimeType = mimeType;
        this.isVideo = isVideo;
        this.duration = duration;
        this.bucketName = bucketName;
    }

    protected MediaFile(Parcel in) {
        id = in.readLong();
        name = in.readString();
        path = in.readString();
        uri = in.readParcelable(Uri.class.getClassLoader());
        size = in.readLong();
        dateAdded = in.readLong();
        mimeType = in.readString();
        isVideo = in.readByte() != 0;
        duration = in.readString();
        bucketName = in.readString();
    }

    public static final Creator<MediaFile> CREATOR = new Creator<MediaFile>() {
        @Override
        public MediaFile createFromParcel(Parcel in) {
            return new MediaFile(in);
        }

        @Override
        public MediaFile[] newArray(int size) {
            return new MediaFile[size];
        }
    };

    public long getId() { return id; }
    public String getName() { return name; }
    public String getPath() { return path; }
    public Uri getUri() { return uri; }
    public long getSize() { return size; }
    public long getDateAdded() { return dateAdded; }
    public String getMimeType() { return mimeType; }
    public boolean isVideo() { return isVideo; }
    public String getDuration() { return duration; }
    public String getBucketName() { return bucketName; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MediaFile mediaFile = (MediaFile) o;
        if (id != -1 && mediaFile.id != -1) return id == mediaFile.id;
        return Objects.equals(uri, mediaFile.uri);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, uri);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeLong(id);
        dest.writeString(name);
        dest.writeString(path);
        dest.writeParcelable(uri, flags);
        dest.writeLong(size);
        dest.writeLong(dateAdded);
        dest.writeString(mimeType);
        dest.writeByte((byte) (isVideo ? 1 : 0));
        dest.writeString(duration);
        dest.writeString(bucketName);
    }
}
