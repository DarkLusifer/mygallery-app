package com.example.mygallery.viewmodels;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mygallery.models.Album;
import com.example.mygallery.models.MediaFile;
import com.example.mygallery.repositories.MediaRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class MediaViewModel extends AndroidViewModel {
    private final MediaRepository repository;
    private final MutableLiveData<List<MediaFile>> allMedia = new MutableLiveData<>();
    private final MutableLiveData<List<Album>> albums = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);

    public MediaViewModel(@NonNull Application application) {
        super(application);
        repository = new MediaRepository(application);
    }

    public LiveData<List<MediaFile>> getAllMedia() {
        return allMedia;
    }

    public LiveData<List<Album>> getAlbums() {
        return albums;
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public void loadMedia() {
        isLoading.setValue(true);
        repository.getAllMedia(result -> {
            allMedia.postValue(result);
            isLoading.postValue(false);
        });
    }

    public void loadAlbums() {
        isLoading.setValue(true);
        repository.getAlbums(result -> {
            albums.postValue(result);
            isLoading.postValue(false);
        });
    }

    public List<MediaFile> getMediaByAlbum(String albumName) {
        List<MediaFile> currentMedia = allMedia.getValue();
        if (currentMedia == null) return new ArrayList<>();
        return currentMedia.stream()
                .filter(m -> albumName.equals(m.getBucketName()))
                .collect(Collectors.toList());
    }

    public List<MediaFile> getVideosOnly() {
        List<MediaFile> currentMedia = allMedia.getValue();
        if (currentMedia == null) return new ArrayList<>();
        return currentMedia.stream()
                .filter(MediaFile::isVideo)
                .collect(Collectors.toList());
    }
}