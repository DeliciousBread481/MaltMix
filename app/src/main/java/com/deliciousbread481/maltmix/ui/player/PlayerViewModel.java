package com.deliciousbread481.maltmix.ui.player;

import android.app.Application;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.util.Log;

import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.media3.common.Player;

import com.deliciousbread481.maltmix.api.BiliApi;
import com.deliciousbread481.maltmix.api.BiliAuthManager;
import com.deliciousbread481.maltmix.api.NeteaseApiClient;
import com.deliciousbread481.maltmix.api.NeteaseAuthManager;
import com.deliciousbread481.maltmix.model.Song;
import com.deliciousbread481.maltmix.player.PlayerManager;
import com.deliciousbread481.maltmix.util.PlaylistStore;
import com.deliciousbread481.maltmix.util.VolumeStore;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class PlayerViewModel extends AndroidViewModel {

    private static PlayerViewModel instance;

    public static synchronized PlayerViewModel getInstance(Application app) {
        if (instance == null) {
            instance = new PlayerViewModel(app);
        }
        return instance;
    }

    public static class BiliAddPending {
        public final String bvid;
        public final String title;
        public final String cover;
        public final List<BiliApi.Page> pages;

        public BiliAddPending(String bvid, String title, String cover,
                              List<BiliApi.Page> pages) {
            this.bvid = bvid;
            this.title = title;
            this.cover = cover;
            this.pages = pages;
        }
    }

    private final MutableLiveData<BiliAddPending> biliAddPending = new MutableLiveData<>();
    public LiveData<BiliAddPending> getBiliAddPending() { return biliAddPending; }

    public static final int MODE_SEQUENTIAL = 0;
    public static final int MODE_SHUFFLE = 1;
    public static final int MODE_REPEAT_ONE = 2;

    private final MutableLiveData<Song> currentSong = new MutableLiveData<>();
    private final MutableLiveData<List<Song>> playlist = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> isPlaying = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> playMode = new MutableLiveData<>(MODE_SEQUENTIAL);
    public LiveData<Boolean> getBeatPulse() { return beatPulse; }
    public LiveData<Integer> getDetectedBpm() { return detectedBpm; }

    private PowerManager.WakeLock fetchWakeLock;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final PlayerManager playerManager;
    private final Random random = new Random();
    private int currentIndex = -1;
    private final MutableLiveData<Boolean> beatPulse = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> detectedBpm = new MutableLiveData<>(118);
    private boolean neteaseRefetched;

    public PlayerManager getPlayerManager() { return playerManager; }

    public PlayerViewModel(@NonNull Application application) {
        super(application);
        playerManager = PlayerManager.getInstance(application);

        NeteaseAuthManager na = new NeteaseAuthManager(application);
        if (na.isLoggedIn()) {
            NeteaseApiClient.setCookie(na.getCookie());
        }

        playerManager.getPlayer().addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean playing) {
                isPlaying.setValue(playing);
            }

            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_READY) {
                    releaseFetchWakeLock();
                }
                if (playbackState == Player.STATE_ENDED) {
                    playNextInternal(true);
                }
            }
        });

        playerManager.setErrorListener(message -> {
            Song cur = currentSong.getValue();
            if (cur != null && message != null && message.contains("403")) {
                cur.setPlayUrl(null);
                if ("bilibili".equals(cur.getSource())) {
                    fetchBiliAndPlay(cur);
                    return;
                }
                if ("netease".equals(cur.getSource())) {
                    fetchNeteaseAndPlay(cur);
                    return;
                }
            }
            errorMessage.postValue(message);
        });

        playMode.setValue(PlaylistStore.loadMode(application));
        List<Song> saved = PlaylistStore.loadList(application);
        if (!saved.isEmpty()) {
            playlist.setValue(saved);
            int idx = PlaylistStore.loadIndex(application);
            currentIndex = (idx >= 0 && idx < saved.size()) ? idx : 0;
            currentSong.setValue(saved.get(currentIndex));
        }
    }

    public LiveData<Song> getCurrentSong() { return currentSong; }
    public LiveData<List<Song>> getPlaylist() { return playlist; }
    public LiveData<Boolean> getIsPlaying() { return isPlaying; }
    public LiveData<String> getErrorMessage() { return errorMessage; }
    public LiveData<Boolean> getIsLoading() { return isLoading; }

    public void togglePlayPause() {
        if (!playerManager.hasMedia()) {
            Song current = currentSong.getValue();
            if (current != null) {
                playSong(current);
            } else {
                errorMessage.setValue("播放列表为空，请先添加歌曲");
            }
            return;
        }
        playerManager.togglePlayPause();
    }

    public void playNext() {
        playNextInternal(false);
    }

    private void playNextInternal(boolean autoAdvance) {
        List<Song> list = playlist.getValue();
        if (list == null || list.isEmpty()) return;

        Integer mode = playMode.getValue();
        if (mode != null && mode == MODE_REPEAT_ONE && autoAdvance) {
            playSong(list.get(Math.max(currentIndex, 0)));
            return;
        }
        if (mode != null && mode == MODE_SHUFFLE) {
            if (list.size() == 1) {
                playSong(list.get(0));
            } else {
                int next;
                do {
                    next = random.nextInt(list.size());
                } while (next == currentIndex);
                currentIndex = next;
                playSong(list.get(currentIndex));
            }
            return;
        }
        currentIndex = (currentIndex + 1) % list.size();
        playSong(list.get(currentIndex));
    }

    public void playPrevious() {
        List<Song> list = playlist.getValue();
        if (list == null || list.isEmpty()) return;
        Integer mode = playMode.getValue();
        if (mode != null && mode == MODE_SHUFFLE && list.size() > 1) {
            int prev;
            do {
                prev = random.nextInt(list.size());
            } while (prev == currentIndex);
            currentIndex = prev;
        } else {
            currentIndex = (currentIndex - 1 + list.size()) % list.size();
        }
        playSong(list.get(currentIndex));
    }

    public LiveData<Integer> getPlayMode() { return playMode; }

    public void cyclePlayMode() {
        Integer mode = playMode.getValue();
        int next = ((mode != null ? mode : MODE_SEQUENTIAL) + 1) % 3;
        playMode.setValue(next);
        PlaylistStore.saveMode(getApplication(), next);
    }

    public void playSong(Song song) {
        List<Song> list = playlist.getValue();
        if (list != null) {
            currentIndex = list.indexOf(song);
            PlaylistStore.saveIndex(getApplication(), currentIndex);
        }
        currentSong.setValue(song);

        if (song.getPlayUrl() != null && !song.getPlayUrl().isEmpty()) {
            playerManager.playUrl(song.getPlayUrl());
            playerManager.setSongVolume(
                    VolumeStore.getVolume(getApplication(), song.getId()));
            loadCoverForNotification(song);
            return;
        }

        playerManager.stop();
        loadCoverForNotification(song);

        if ("bilibili".equals(song.getSource())) {
            fetchBiliAndPlay(song);
        } else if ("netease".equals(song.getSource())) {
            fetchNeteaseAndPlay(song);
        } else {
            errorMessage.setValue("暂不支持的音源：" + song.getSource());
        }
    }

    private void loadCoverForNotification(Song song) {
        try {
            playerManager.setMetadata(song.getTitle(), song.getArtist(), song.getSource());
            String coverUrl = song.getCoverUrl();
            if (coverUrl == null || coverUrl.isEmpty()) {
                return;
            }
            String httpsUrl = coverUrl.replace("http://", "https://");
            GlideUrl glideUrl = new GlideUrl(httpsUrl,
                    new LazyHeaders.Builder()
                            .addHeader("Referer", "https://www.bilibili.com/")
                            .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                                    + "AppleWebKit/537.36 (KHTML, like Gecko) "
                                    + "Chrome/120.0.0.0 Safari/537.36")
                            .build());
            Glide.with(getApplication())
                    .asBitmap()
                    .load(glideUrl)
                    .into(new CustomTarget<Bitmap>() {
                        @Override
                        public void onResourceReady(@NonNull Bitmap resource,
                                @Nullable Transition<? super Bitmap> transition) {
                            playerManager.setCover(resource);
                        }

                        @Override
                        public void onLoadCleared(@Nullable Drawable placeholder) {
                        }
                    });
        } catch (Exception e) {
            Log.e("PlayerViewModel", "loadCoverForNotification failed", e);
        }
    }

    private void playWithMetadata(Song song, String url) {
        playerManager.setMetadata(song.getTitle(), song.getArtist(), song.getSource());
        playerManager.playUrl(url);
        playerManager.setSongVolume(
                VolumeStore.getVolume(getApplication(), song.getId()));

        String coverUrl = song.getCoverUrl();
        if (coverUrl == null || coverUrl.isEmpty()) {
            return;
        }
        String httpsUrl = coverUrl.replace("http://", "https://");
        GlideUrl glideUrl = new GlideUrl(httpsUrl,
                new LazyHeaders.Builder()
                        .addHeader("Referer", "https://www.bilibili.com/")
                        .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                                + "AppleWebKit/537.36 (KHTML, like Gecko) "
                                + "Chrome/120.0.0.0 Safari/537.36")
                        .build());
        Glide.with(getApplication())
                .asBitmap()
                .load(glideUrl)
                .into(new CustomTarget<Bitmap>() {
                    @Override
                    public void onResourceReady(@NonNull Bitmap resource,
                            @Nullable Transition<? super Bitmap> transition) {
                        playerManager.setCover(resource);
                    }

                    @Override
                    public void onLoadFailed(@Nullable Drawable errorDrawable) {
                    }

                    @Override
                    public void onLoadCleared(@Nullable Drawable placeholder) {
                    }
                });
    }

    private void acquireFetchWakeLock() {
        releaseFetchWakeLock();
        PowerManager pm = (PowerManager) getApplication()
                .getSystemService(Context.POWER_SERVICE);
        fetchWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
                "maltmix:fetchUrl");
        fetchWakeLock.acquire(60_000);
    }

    private void releaseFetchWakeLock() {
        if (fetchWakeLock != null) {
            if (fetchWakeLock.isHeld()) {
                fetchWakeLock.release();
            }
            fetchWakeLock = null;
        }
    }

    // ---------- 网易云 ----------

    private void fetchNeteaseAndPlay(Song song) {
        isLoading.setValue(true);
        acquireFetchWakeLock();
        NeteaseApiClient.getSongUrl(song.getId(), new NeteaseApiClient.SongUrlCallback() {
            @Override
            public void onSuccess(String url) {
                mainHandler.post(() -> {
                    releaseFetchWakeLock();
                    isLoading.setValue(false);
                    song.setPlayUrl(url);
                    playWithMetadata(song, url);
                });
            }

            @Override
            public void onFailure(String error) {
                mainHandler.post(() -> {
                    releaseFetchWakeLock();
                    isLoading.setValue(false);
                    errorMessage.setValue(error);
                });
            }
        });
    }

    // ---------- B站 ----------

    private void fetchBiliAndPlay(Song song) {
        String id = song.getId();
        if (id == null || id.isEmpty()) {
            errorMessage.setValue("歌曲 ID 为空");
            return;
        }

        String bvid;
        long cid = 0;
        int colonIdx = id.indexOf(':');
        if (colonIdx >= 0) {
            bvid = id.substring(0, colonIdx);
            try {
                cid = Long.parseLong(id.substring(colonIdx + 1));
            } catch (NumberFormatException ignored) {
                cid = 0;
            }
        } else {
            bvid = id;
        }

        if (bvid.isEmpty()) {
            errorMessage.setValue("歌曲 ID 格式错误：" + id);
            return;
        }

        isLoading.setValue(true);
        acquireFetchWakeLock();
        BiliAuthManager auth = new BiliAuthManager(getApplication());

        if (cid > 0) {
            doFetchBiliAudio(song, bvid, cid, auth);
        } else {
            BiliApi.fetchVideoInfo(bvid,
                    auth.getSessdata(), auth.getImgKey(), auth.getSubKey(),
                    new BiliApi.VideoInfoCallback() {
               public void onSuccess(String title, String cover,
                                      long fetchedCid, List<BiliApi.Page> pages) {
                    mainHandler.post(() -> {
                        if (fetchedCid <= 0) {
                            releaseFetchWakeLock();
                            isLoading.setValue(false);
                            errorMessage.setValue("无法获取视频 cid：" + bvid);
                            return;
                        }
                        doFetchBiliAudio(song, bvid, fetchedCid, auth);
                    });
                }

                @Override
                public void onFailure(String error) {
                    mainHandler.post(() -> {
                        releaseFetchWakeLock();
                        isLoading.setValue(false);
                        errorMessage.setValue(error);
                    });
                }
            });
        }
    }

    private void doFetchBiliAudio(Song song, String bvid, long cid,
                                  BiliAuthManager auth) {
        acquireFetchWakeLock();
        BiliApi.fetchAudioUrl(bvid, cid,
                auth.getSessdata(), auth.getImgKey(), auth.getSubKey(),
                auth.getBuvid3(),
                new BiliApi.AudioUrlCallback() {
            @Override
            public void onSuccess(String audioUrl) {
                mainHandler.post(() -> {
                    releaseFetchWakeLock();
                    isLoading.setValue(false);
                    song.setPlayUrl(audioUrl);
                    playWithMetadata(song, audioUrl);
                });
            }

            @Override
            public void onFailure(String error) {
                mainHandler.post(() -> {
                    releaseFetchWakeLock();
                    isLoading.setValue(false);
                    errorMessage.setValue(error);
                });
            }
        });
    }

    public void addBiliSong(String bvid) {
        isLoading.setValue(true);

        BiliAuthManager auth = new BiliAuthManager(getApplication());

        BiliApi.fetchVideoInfo(bvid,
                auth.getSessdata(), auth.getImgKey(), auth.getSubKey(),
                new BiliApi.VideoInfoCallback() {
           public void onSuccess(String title, String cover, long cid,
                                  List<BiliApi.Page> pages) {
                isLoading.setValue(false);
                if (pages.size() > 1) {
                    biliAddPending.setValue(
                            new BiliAddPending(bvid, title, cover, pages));
                    return;
                }
                if (cid <= 0) {
                    errorMessage.setValue("无法获取 cid，video info 返回 cid=0"
                            + "\n\n标题：" + title
                            + "\n封面：" + cover);
                    return;
                }
                addBiliPage(new BiliAddPending(bvid, title, cover, pages),
                        new BiliApi.Page(1, cid, ""));
            }

            @Override
            public void onFailure(String error) {
                isLoading.setValue(false);
                errorMessage.setValue(error);
            }
        });
    }

    public void addBiliPage(BiliAddPending pending, BiliApi.Page page) {
        String id = pending.bvid + ":" + page.cid;
        List<Song> list = playlist.getValue();
        if (list != null) {
            for (Song s : list) {
                if (s.getId().equals(id)) {
                    errorMessage.setValue("列表中已存在该歌曲");
                    biliAddPending.setValue(null);
                    return;
                }
            }
        }
        String partTitle = (page.part != null && !page.part.isEmpty())
                ? pending.title + " - " + page.part
                : pending.title + " P" + page.page;
        addSong(new Song(id, partTitle, "B站UP主", pending.cover, null, "bilibili"));
        biliAddPending.setValue(null);
    }

    public void addSong(Song song) {
        List<Song> list = new ArrayList<>(playlist.getValue());
        list.add(song);
        playlist.setValue(list);
        PlaylistStore.saveList(getApplication(), list);
        if (list.size() == 1) {
            currentSong.setValue(song);
        }
    }

    public void removeSong(Song song) {
        List<Song> list = new ArrayList<>(playlist.getValue());
        list.remove(song);
        playlist.setValue(list);
        PlaylistStore.saveList(getApplication(), list);

        Song current = currentSong.getValue();
        if (current != null && current.equals(song)) {
            if (list.isEmpty()) {
                currentSong.setValue(null);
                playerManager.stop();
            } else {
                playNext();
            }
        }
    }

    public void setPlaylist(List<Song> songs) {
        List<Song> list = new ArrayList<>(songs);
        playlist.setValue(list);
        PlaylistStore.saveList(getApplication(), list);
        if (!list.isEmpty()) {
            currentIndex = 0;
            currentSong.setValue(list.get(0));
        } else {
            currentIndex = -1;
            currentSong.setValue(null);
        }
        playerManager.stop();
    }

    public int getCurrentSongVolume() {
        Song cur = currentSong.getValue();
        if (cur == null) return VolumeStore.DEFAULT_VOLUME;
        return VolumeStore.getVolume(getApplication(), cur.getId());
    }

    public void setCurrentSongVolume(int percent) {
        Song cur = currentSong.getValue();
        if (cur == null) return;
        VolumeStore.setVolume(getApplication(), cur.getId(), percent);
        playerManager.setSongVolume(percent);
    }
}