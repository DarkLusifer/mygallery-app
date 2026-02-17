package com.example.mygallery.viewmodels;

import android.app.Application;
import android.text.format.DateUtils;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mygallery.activities.MainActivity;
import com.example.mygallery.models.Album;
import com.example.mygallery.models.GalleryItem;
import com.example.mygallery.models.MediaFile;
import com.example.mygallery.repositories.MediaRepository;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class MainViewModel extends AndroidViewModel {
    private final MediaRepository repository;
    private final MutableLiveData<List<GalleryItem>> groupedMediaList = new MutableLiveData<>();
    private final MutableLiveData<List<MediaFile>> rawMediaList = new MutableLiveData<>();
    private final MutableLiveData<List<Album>> albums = new MutableLiveData<>();
    private int currentMode = MainActivity.MODE_PHOTOS;

    public MainViewModel(@NonNull Application application) {
        super(application);
        repository = new MediaRepository(application);
    }

    public LiveData<List<GalleryItem>> getGroupedMediaList() {
        return groupedMediaList;
    }

    public LiveData<List<MediaFile>> getRawMediaList() {
        return rawMediaList;
    }

    public LiveData<List<Album>> getAlbums() {
        return albums;
    }

    public void setCurrentMode(int mode) {
        this.currentMode = mode;
        refreshMedia();
    }

    public void refreshMedia() {
        if (currentMode == MainActivity.MODE_ALBUMS) {
            repository.getAlbums(albums::postValue);
        } else if (currentMode == MainActivity.MODE_RECYCLE) {
            repository.getTrashedMedia(list -> {
                if (list != null) {
                    list.sort((a, b) -> Long.compare(b.getDateAdded(), a.getDateAdded()));
                }
                rawMediaList.postValue(list);
                processGroupedMedia(list);
            });
        } else {
            repository.getAllMedia(allMedia -> {
                if (allMedia == null) {
                    groupedMediaList.postValue(null);
                    rawMediaList.postValue(null);
                    return;
                }

                List<MediaFile> filtered;
                if (currentMode == MainActivity.MODE_VIDEOS) {
                    filtered = allMedia.stream().filter(MediaFile::isVideo).collect(Collectors.toList());
                } else {
                    filtered = new ArrayList<>(allMedia);
                }

                filtered.sort((a, b) -> Long.compare(b.getDateAdded(), a.getDateAdded()));
                rawMediaList.postValue(filtered);
                processGroupedMedia(filtered);
            });
        }
    }

    private void processGroupedMedia(List<MediaFile> mediaList) {
        if (mediaList == null) {
            groupedMediaList.postValue(null);
            return;
        }

        // Grouping logic moved to background thread (via repository's executor if needed,
        // but here it's already in the callback of getAllMedia which is off-main)
        List<GalleryItem> grouped = new ArrayList<>();
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
        String lastDate = "";

        for (MediaFile media : mediaList) {
            long timestamp = media.getDateAdded() * 1000L;
            String dateStr;

            if (DateUtils.isToday(timestamp)) {
                dateStr = "Today";
            } else if (DateUtils.isToday(timestamp + DateUtils.DAY_IN_MILLIS)) {
                dateStr = "Yesterday";
            } else {
                dateStr = sdf.format(new Date(timestamp));
            }

            if (!dateStr.equals(lastDate)) {
                grouped.add(new GalleryItem(dateStr));
                lastDate = dateStr;
            }
            grouped.add(new GalleryItem(media));
        }
        groupedMediaList.postValue(grouped);
    }

    public void copyMedia(List<MediaFile> files, String targetAlbum) {
        repository.copyMedia(files, targetAlbum, success -> refreshMedia());
    }

    public void moveMedia(List<MediaFile> files, String targetAlbum) {
        repository.moveMedia(files, targetAlbum, success -> refreshMedia());
    }
}
