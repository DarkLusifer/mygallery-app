package com.example.mygallery.repositories;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;

import com.example.mygallery.models.Album;
import com.example.mygallery.models.MediaFile;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MediaRepository {
    private final Context context;
    private final ExecutorService executorService;

    public MediaRepository(Context context) {
        this.context = context.getApplicationContext();
        this.executorService = Executors.newFixedThreadPool(4);
    }

    public interface Callback<T> {
        void onComplete(T result);
    }

    public void getAllMedia(Callback<List<MediaFile>> callback) {
        fetchMedia(false, callback);
    }

    public void getTrashedMedia(Callback<List<MediaFile>> callback) {
        fetchMedia(true, callback);
    }

    private void fetchMedia(boolean isTrashed, Callback<List<MediaFile>> callback) {
        executorService.execute(() -> {
            List<MediaFile> mediaFiles = new ArrayList<>();
            Uri collection = MediaStore.Files.getContentUri("external");

            String[] projection = new String[]{
                    MediaStore.Files.FileColumns._ID,
                    MediaStore.Files.FileColumns.DISPLAY_NAME,
                    MediaStore.Files.FileColumns.DATA,
                    MediaStore.Files.FileColumns.SIZE,
                    MediaStore.Files.FileColumns.DATE_ADDED,
                    MediaStore.Files.FileColumns.DATE_MODIFIED,
                    MediaStore.Files.FileColumns.MIME_TYPE,
                    MediaStore.Files.FileColumns.MEDIA_TYPE,
                    MediaStore.Video.Media.DURATION,
                    MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? MediaStore.Images.Media.DATE_TAKEN : MediaStore.Files.FileColumns.DATE_ADDED
            };

            String selection = "(" + MediaStore.Files.FileColumns.MEDIA_TYPE + "="
                    + MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
                    + " OR "
                    + MediaStore.Files.FileColumns.MEDIA_TYPE + "="
                    + MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO + ")";

            // Using DATE_MODIFIED or DATE_TAKEN for better date sorting
            String sortOrder = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? MediaStore.Images.Media.DATE_TAKEN : MediaStore.Files.FileColumns.DATE_MODIFIED) + " DESC";

            Cursor cursor = null;
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bundle queryArgs = new Bundle();
                    if (isTrashed) {
                        queryArgs.putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY);
                    } else {
                        queryArgs.putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_EXCLUDE);
                    }
                    queryArgs.putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection);
                    queryArgs.putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, sortOrder);
                    cursor = context.getContentResolver().query(collection, projection, queryArgs, null);
                } else {
                    if (!isTrashed) {
                        cursor = context.getContentResolver().query(collection, projection, selection, null, sortOrder);
                    }
                }

                if (cursor != null && cursor.moveToFirst()) {
                    int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID);
                    int nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME);
                    int pathColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA);
                    int sizeColumn = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE);
                    int dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED);
                    int dateModifiedColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED);
                    int mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE);
                    int typeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE);
                    int durationColumn = cursor.getColumnIndex(MediaStore.Video.Media.DURATION);
                    int bucketColumn = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME);
                    int dateTakenColumn = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN) : -1;

                    do {
                        long id = cursor.getLong(idColumn);
                        String name = cursor.getString(nameColumn);
                        String path = cursor.getString(pathColumn);
                        long size = sizeColumn != -1 ? cursor.getLong(sizeColumn) : 0;
                        
                        long dateToUse;
                        if (dateTakenColumn != -1) {
                            dateToUse = cursor.getLong(dateTakenColumn) / 1000; // Convert ms to s
                            if (dateToUse == 0) dateToUse = cursor.getLong(dateModifiedColumn);
                        } else {
                            dateToUse = cursor.getLong(dateModifiedColumn);
                        }
                        if (dateToUse == 0) dateToUse = cursor.getLong(dateAddedColumn);

                        String mimeType = cursor.getString(mimeColumn);
                        int mediaType = cursor.getInt(typeColumn);
                        long durationMs = durationColumn != -1 ? cursor.getLong(durationColumn) : 0;
                        String bucketName = bucketColumn != -1 ? cursor.getString(bucketColumn) : "Unknown";

                        boolean isVideo = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO;
                        
                        // FIX: Ensure we use the correct mimeType to identify videos if mediaType is not enough
                        if (!isVideo && mimeType != null && mimeType.startsWith("video/")) {
                            isVideo = true;
                        }

                        Uri contentUri;
                        if (isVideo) {
                            contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id);
                        } else {
                            contentUri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
                        }

                        String duration = "";
                        if (isVideo) {
                            duration = formatDuration(durationMs);
                        }

                        mediaFiles.add(new MediaFile(id, name, path, contentUri, size, dateToUse, mimeType, isVideo, duration, bucketName));
                    } while (cursor.moveToNext());
                }
            } catch (Exception e) {
                Log.e("MediaRepository", "Error fetching media", e);
            } finally {
                if (cursor != null) cursor.close();
            }
            callback.onComplete(mediaFiles);
        });
    }

    public void getAlbums(Callback<List<Album>> callback) {
        getAllMedia(mediaFiles -> {
            Map<String, Album> albumMap = new HashMap<>();
            for (MediaFile file : mediaFiles) {
                String bucketName = file.getBucketName() != null ? file.getBucketName() : "Unknown";
                if (albumMap.containsKey(bucketName)) {
                    Album album = albumMap.get(bucketName);
                    if (album != null) {
                        album.setCount(album.getCount() + 1);
                    }
                } else {
                    albumMap.put(bucketName, new Album(bucketName, file.getUri(), 1));
                }
            }
            callback.onComplete(new ArrayList<>(albumMap.values()));
        });
    }

    private String formatDuration(long durationMs) {
        long seconds = durationMs / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds);
    }

    public void copyMedia(List<MediaFile> files, String targetAlbum, Callback<Boolean> callback) {
        executorService.execute(() -> {
            boolean allSuccess = true;
            for (MediaFile file : files) {
                if (!copySingleFile(file, targetAlbum)) {
                    allSuccess = false;
                }
            }
            callback.onComplete(allSuccess);
        });
    }

    public void moveMedia(List<MediaFile> files, String targetAlbum, Callback<Boolean> callback) {
        executorService.execute(() -> {
            boolean allSuccess = true;
            for (MediaFile file : files) {
                if (!moveSingleFile(file, targetAlbum)) {
                    allSuccess = false;
                }
            }
            callback.onComplete(allSuccess);
        });
    }

    private boolean copySingleFile(MediaFile file, String targetAlbum) {
        try {
            ContentResolver resolver = context.getContentResolver();
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, file.getName());
            values.put(MediaStore.MediaColumns.MIME_TYPE, file.getMimeType());
            
            String relativePath;
            if (file.isVideo()) {
                relativePath = Environment.DIRECTORY_MOVIES + File.separator + targetAlbum;
            } else {
                relativePath = Environment.DIRECTORY_PICTURES + File.separator + targetAlbum;
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath);
                values.put(MediaStore.MediaColumns.IS_PENDING, 1);
            }

            Uri collection = file.isVideo() ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            Uri newUri = resolver.insert(collection, values);

            if (newUri != null) {
                try (InputStream is = resolver.openInputStream(file.getUri());
                     OutputStream os = resolver.openOutputStream(newUri)) {
                    if (is != null && os != null) {
                        byte[] buffer = new byte[8192];
                        int read;
                        while ((read = is.read(buffer)) != -1) {
                            os.write(buffer, 0, read);
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear();
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    resolver.update(newUri, values, null, null);
                }
                return true;
            }
        } catch (Exception e) {
            Log.e("MediaRepository", "Error copying file", e);
        }
        return false;
    }

    private boolean moveSingleFile(MediaFile file, String targetAlbum) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                ContentValues values = new ContentValues();
                String relativePath;
                if (file.isVideo()) {
                    relativePath = Environment.DIRECTORY_MOVIES + File.separator + targetAlbum;
                } else {
                    relativePath = Environment.DIRECTORY_PICTURES + File.separator + targetAlbum;
                }
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath);
                context.getContentResolver().update(file.getUri(), values, null, null);
                return true;
            } catch (Exception e) {
                Log.e("MediaRepository", "Error moving file via MediaStore", e);
            }
        }
        
        if (copySingleFile(file, targetAlbum)) {
            try {
                context.getContentResolver().delete(file.getUri(), null, null);
                return true;
            } catch (Exception e) {
                Log.e("MediaRepository", "Error deleting original after move", e);
            }
        }
        return false;
    }
}
