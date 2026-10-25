package com.deliciousbread481.maltmix.player;  
  
import android.app.Notification;  
import android.app.NotificationChannel;  
import android.app.NotificationManager;  
import android.app.PendingIntent;  
import android.content.Intent;  
import android.content.pm.ServiceInfo;  
import android.graphics.Bitmap;  
import android.os.Build;  
import android.util.Log;  
import android.view.KeyEvent;  
  
import androidx.annotation.OptIn;  
import androidx.core.app.NotificationCompat;  
import androidx.media3.common.Player;  
import androidx.media3.common.util.UnstableApi;  
import androidx.media3.session.MediaSession;  
import androidx.media3.session.MediaSessionService;  
import androidx.media3.session.MediaStyleNotificationHelper;  
import androidx.media3.session.SessionResult;  
  
import com.deliciousbread481.maltmix.R;  
import com.deliciousbread481.maltmix.ui.player.PlayerViewModel;  
  
@OptIn(markerClass = UnstableApi.class)  
public class PlaybackService extends MediaSessionService {  
  
    private static final String CHANNEL_ID = "playback";  
    private static final int NOTIFICATION_ID = 1;  
    private static final String ACTION_PREVIOUS = "com.deliciousbread481.maltmix.action.PREVIOUS";  
    private static final String ACTION_PLAY_PAUSE = "com.deliciousbread481.maltmix.action.PLAY_PAUSE";  
    private static final String ACTION_NEXT = "com.deliciousbread481.maltmix.action.NEXT";  
    private static final String ACTION_EXIT = "com.deliciousbread481.maltmix.action.EXIT";  
  
    private MediaSession session;  
    private NotificationManager notificationManager;  
  
    @Override  
    public void onCreate() {  
        super.onCreate();  
        notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);  
        createChannel();  
        Player player = PlayerManager.getInstance(this).getPlayer();  
        session = new MediaSession.Builder(this, player)  
                .setCallback(new MediaSession.Callback() {  
                    @Override  
                    public int onPlayerCommandRequest(MediaSession session,  
                            MediaSession.ControllerInfo controller,  
                            @Player.Command int playerCommand) {  
                        PlayerViewModel viewModel =  
                                PlayerViewModel.getInstance(getApplication());  
  
                        if (playerCommand == Player.COMMAND_PLAY_PAUSE) {  
                            viewModel.togglePlayPause();  
                            return SessionResult.RESULT_ERROR_NOT_SUPPORTED;  
                        }  
  
                        if (playerCommand == Player.COMMAND_SEEK_TO_NEXT  
                                || playerCommand == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) {  
                            viewModel.playNext();  
                            return SessionResult.RESULT_ERROR_NOT_SUPPORTED;  
                        }  
  
                        if (playerCommand == Player.COMMAND_SEEK_TO_PREVIOUS  
                                || playerCommand == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM) {  
                            viewModel.playPrevious();  
                            return SessionResult.RESULT_ERROR_NOT_SUPPORTED;  
                        }  
  
                        return SessionResult.RESULT_SUCCESS;  
                    }  
                    @Override  
                    public boolean onMediaButtonEvent(MediaSession session,  
                            MediaSession.ControllerInfo controllerInfo,  
                            Intent mediaButtonIntent) {  
                        if (!Intent.ACTION_MEDIA_BUTTON.equals(  
                                mediaButtonIntent.getAction())) {  
                            return false;  
                        }  
                        KeyEvent event = mediaButtonIntent.getParcelableExtra(  
                                Intent.EXTRA_KEY_EVENT);  
                        if (event == null  
                                || event.getAction() != KeyEvent.ACTION_DOWN) {  
                            return true;  
                        }  
                        PlayerViewModel viewModel =  
                                PlayerViewModel.getInstance(getApplication());  
                        switch (event.getKeyCode()) {  
                            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:  
                            case KeyEvent.KEYCODE_HEADSETHOOK:  
                            case KeyEvent.KEYCODE_MEDIA_PLAY:  
                            case KeyEvent.KEYCODE_MEDIA_PAUSE:  
                                viewModel.togglePlayPause();  
                                return true;  
                            case KeyEvent.KEYCODE_MEDIA_NEXT:  
                            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:  
                                viewModel.playNext();  
                                return true;  
                            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:  
                            case KeyEvent.KEYCODE_MEDIA_REWIND:  
                                viewModel.playPrevious();  
                                return true;  
                            default:  
                                return false;  
                        }  
                    }  
                })  
                .build();  
        player.addListener(new Player.Listener() {  
            @Override  
            public void onIsPlayingChanged(boolean isPlaying) {  
                updatePlaybackNotification();  
            }  
        });  
        PlayerManager.getInstance(this).setMetadataListener(this::updatePlaybackNotification);  
        startForegroundCompat();  
    }  
  
    private void createChannel() {  
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {  
            NotificationChannel channel = new NotificationChannel(  
                    CHANNEL_ID, "正在播放",  
                    NotificationManager.IMPORTANCE_LOW);  
            channel.setSound(null, null);  
            notificationManager.createNotificationChannel(channel);  
        }  
    }  
  
    private void startForegroundCompat() {  
        Notification notification = buildPlaybackNotification();  
  
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {  
            startForeground(NOTIFICATION_ID, notification,  
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);  
        } else {  
            startForeground(NOTIFICATION_ID, notification);  
        }  
    }  
  
    private Notification buildPlaybackNotification() {  
        Intent intent = getPackageManager()  
                .getLaunchIntentForPackage(getPackageName());  
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent,  
                PendingIntent.FLAG_IMMUTABLE);  
  
        PlayerManager pm = PlayerManager.getInstance(this);  
        Player player = pm.getPlayer();  
        int playPauseIcon = player.isPlaying()  
                ? R.drawable.ic_pause  
                : R.drawable.ic_play;  
        Bitmap cover = pm.getCurrentCover();  
  
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)  
                .setSmallIcon(R.drawable.ic_music_note)  
                .setContentTitle(pm.getCurrentTitle())  
                .setContentText(pm.getCurrentArtist())  
                .setContentIntent(pi)  
                .setOngoing(true)  
                .setSilent(true)  
                .setOnlyAlertOnce(true)  
                .addAction(R.drawable.ic_skip_previous, "上一首",  
                        actionPendingIntent(ACTION_PREVIOUS, 1))  
                .addAction(playPauseIcon, "播放/暂停",  
                        actionPendingIntent(ACTION_PLAY_PAUSE, 2))  
                .addAction(R.drawable.ic_skip_next, "下一首",  
                        actionPendingIntent(ACTION_NEXT, 3))  
                .addAction(R.drawable.ic_close, "退出",  
                        actionPendingIntent(ACTION_EXIT, 4))  
                .setStyle(new MediaStyleNotificationHelper.MediaStyle(session)  
                        .setShowActionsInCompactView(0, 1, 2));  
  
        if (cover != null) {  
            builder.setLargeIcon(cover);  
        }  
        return builder.build();  
    }  
  
    private PendingIntent actionPendingIntent(String action, int requestCode) {  
        Intent intent = new Intent(this, PlaybackService.class);  
        intent.setAction(action);  
        return PendingIntent.getService(this, requestCode, intent,  
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);  
    }  
  
    private void updatePlaybackNotification() {  
        try {  
            notificationManager.notify(NOTIFICATION_ID, buildPlaybackNotification());  
        } catch (Exception e) {  
            Log.e("PlaybackService", "updatePlaybackNotification failed", e);  
        }  
    }  
  
    @Override  
    public int onStartCommand(Intent intent, int flags, int startId) {  
        if (intent != null && intent.getAction() != null) {  
            PlayerViewModel playerViewModel = PlayerViewModel.getInstance(getApplication());  
            String action = intent.getAction();  
            if (ACTION_PREVIOUS.equals(action)) {  
                playerViewModel.playPrevious();  
            } else if (ACTION_PLAY_PAUSE.equals(action)) {  
                playerViewModel.togglePlayPause();  
            } else if (ACTION_NEXT.equals(action)) {  
                playerViewModel.playNext();  
            } else if (ACTION_EXIT.equals(action)) {  
                PlayerManager.getInstance(this).stop();  
                PlayerManager.getInstance(this).release();  
                notificationManager.cancel(NOTIFICATION_ID);  
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {  
                    stopForeground(STOP_FOREGROUND_REMOVE);  
                } else {  
                    stopForeground(true);  
                }  
                stopSelf();  
                android.os.Process.killProcess(android.os.Process.myPid());  
                return START_NOT_STICKY;  
            }  
        }  
        return super.onStartCommand(intent, flags, startId);  
    }  
  
    @Override  
    public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {  
        return session;  
    }  
  
    @Override  
    public void onDestroy() {  
        if (session != null) {  
            session.release();  
            session = null;  
        }  
        super.onDestroy();  
    }  
}