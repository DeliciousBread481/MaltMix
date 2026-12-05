package com.deliciousbread481.maltmix.player;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.audiofx.LoudnessEnhancer;
import android.net.Uri;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.ResolvingDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class PlayerManager {
    public interface PlaybackErrorListener {
        void onError(String message);
    }

    public interface MetadataListener {
        void onMetadataChanged();
    }

    private static PlayerManager instance;
    private final ExoPlayer player;
    private final Context appContext;
    private PlaybackErrorListener errorListener;

    private MetadataListener metadataListener;
    private String currentTitle = "MaltMix";
    private String currentArtist = "正在播放";
    private Bitmap currentCover;
    private String currentSource = "";

    private LoudnessEnhancer loudnessEnhancer;
    private int enhancerSessionId = C.AUDIO_SESSION_ID_UNSET;
    private float currentVolume = 1.0f;

    private PlayerManager(Context context) {
        appContext = context.getApplicationContext();
        Map<String, String> headers = new HashMap<>();
        headers.put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                + "AppleWebKit/537.36 (KHTML, like Gecko) "
                + "Chrome/120.0.0.0 Safari/537.36");

        DefaultHttpDataSource.Factory httpFactory = new DefaultHttpDataSource.Factory()
                .setDefaultRequestProperties(headers)
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(10000)
                .setReadTimeoutMs(15000);

        ResolvingDataSource.Factory resolvingFactory =
                new ResolvingDataSource.Factory(httpFactory, dataSpec -> {
                    String host = dataSpec.uri.getHost();
                    String referer = (host != null
                            && (host.contains("126.net") || host.contains("163")))
                            ? "https://music.163.com/"
                            : "https://www.bilibili.com/";
                    return dataSpec.withRequestHeaders(
                            Collections.singletonMap("Referer", referer));
                });

        player = new ExoPlayer.Builder(context.getApplicationContext())
                .setMediaSourceFactory(new ProgressiveMediaSource.Factory(resolvingFactory))
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(), true)
                .setHandleAudioBecomingNoisy(true)
                .build();

        player.setWakeMode(C.WAKE_MODE_NETWORK);

        player.addListener(new Player.Listener() {
            private int retryCount = 0;

            @Override
            public void onPlayWhenReadyChanged(boolean playWhenReady, int reason) {
                Log.d("PlayerManager", "playWhenReady=" + playWhenReady
                        + " reason=" + reason);
            }

            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_READY) {
                    retryCount = 0;
                    applyVolume();
                }
            }

            @Override
            public void onAudioSessionIdChanged(int audioSessionId) {
                releaseEnhancer();
                applyVolume();
            }

            @Override
            public void onPlayerError(@NonNull PlaybackException error) {
                if (error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                        || error.errorCode == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE
                        || error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
                    if (retryCount < 1 && player.getMediaItemCount() > 0) {
                        retryCount++;
                        player.prepare();
                        player.play();
                        return;
                    }
                }
                if (errorListener != null) {
                    errorListener.onError("ExoPlayer 播放错误\n"
                            + "错误码: " + error.errorCode + "\n"
                            + "信息: " + error.getMessage() + "\n"
                            + "原因: " + error.getCause());
                }
            }
        });
    }

    public static synchronized PlayerManager getInstance(Context context) {
        if (instance == null) {
            instance = new PlayerManager(context);
        }
        return instance;
    }

    public ExoPlayer getPlayer() {
        return player;
    }

    public void setErrorListener(PlaybackErrorListener listener) {
        this.errorListener = listener;
    }

    public void setMetadataListener(MetadataListener listener) {
        this.metadataListener = listener;
    }

    public void setMetadata(String title, String artist, String source) {
        this.currentTitle = (title != null && !title.isEmpty()) ? title : "MaltMix";
        this.currentArtist = (artist != null) ? artist : "";
        this.currentSource = (source != null) ? source : "";
        this.currentCover = null;
        notifyMetadataChanged();
    }

    public String getCurrentSource() {
        return currentSource;
    }

    public void setCover(Bitmap cover) {
        this.currentCover = cover;
        notifyMetadataChanged();
    }

    private void notifyMetadataChanged() {
        if (metadataListener != null) {
            try {
                metadataListener.onMetadataChanged();
            } catch (Exception e) {
                Log.e("PlayerManager", "metadata listener failed", e);
            }
        }
    }

    public String getCurrentTitle() {
        return currentTitle;
    }

    public String getCurrentArtist() {
        return currentArtist;
    }

    public Bitmap getCurrentCover() {
        return currentCover;
    }

    public boolean hasMedia() {
        return player.getMediaItemCount() > 0;
    }

    public void playUrl(String url) {
        ContextCompat.startForegroundService(appContext,
                new Intent(appContext, PlaybackService.class));
        MediaItem item = MediaItem.fromUri(Uri.parse(url));
        player.setMediaItem(item);
        player.prepare();
        player.play();
    }

    public void setSongVolume(int percent) {
        currentVolume = Math.max(0, Math.min(percent, 200)) / 100.0f;
        applyVolume();
    }

    private void applyVolume() {
        float linear = Math.min(currentVolume, 1.0f);
        player.setVolume(linear);
        int sessionId = player.getAudioSessionId();
        if (sessionId == C.AUDIO_SESSION_ID_UNSET) {
            return;
        }
        if (currentVolume > 1.0f) {
            try {
                if (loudnessEnhancer == null || enhancerSessionId != sessionId) {
                    releaseEnhancer();
                    loudnessEnhancer = new LoudnessEnhancer(sessionId);
                    enhancerSessionId = sessionId;
                }
                int gainmB = (int) (2000.0 * Math.log10(currentVolume));
                loudnessEnhancer.setTargetGain(gainmB);
                loudnessEnhancer.setEnabled(true);
            } catch (Exception e) {
                Log.e("PlayerManager", "LoudnessEnhancer unavailable", e);
                releaseEnhancer();
            }
        } else {
            releaseEnhancer();
        }
    }

    private void releaseEnhancer() {
        if (loudnessEnhancer != null) {
            try {
                loudnessEnhancer.setEnabled(false);
                loudnessEnhancer.release();
            } catch (Exception ignored) {}
            loudnessEnhancer = null;
            enhancerSessionId = C.AUDIO_SESSION_ID_UNSET;
        }
    }

    public void togglePlayPause() {
        if (player.isPlaying()) {
            player.pause();
        } else {
            player.play();
        }
    }

    public void stop() {
        player.stop();
        player.clearMediaItems();
    }

    public void release() {
        releaseEnhancer();
        if (player != null) {
            player.release();
        }
        instance = null;
    }
}