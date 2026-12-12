package cn.toside.music.mobile.utils;

import android.app.SearchManager;
import android.content.Intent;
import android.os.Bundle;
import android.support.v4.media.MediaBrowserCompat;
import android.support.v4.media.MediaDescriptionCompat;
import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media.MediaBrowserServiceCompat;

import java.util.Collections;
import java.util.List;

import cn.toside.music.mobile.MainActivity;
import cn.toside.music.mobile.R;

/**
 * Standard Android MediaBrowserService adapter for TV voice assistants.
 *
 * 超级小爱/Google Assistant 通过 MediaBrowserService 发现“画画音乐”媒体源，
 * 并通过 MediaSession 回调发送搜索、播放、暂停、上一首、下一首命令。
 * 实际播放仍由现有 React Native TrackPlayer 负责。
 */
public class HHMusicMediaBrowserService extends MediaBrowserServiceCompat {
  private static final String ROOT_ID = "hh_music_voice_root";
  private static final String SEARCH_ID = "hh_music_voice_search";
  private static final String SESSION_TAG = "HHMusicMediaSession";
  private MediaSessionCompat mediaSession;

  @Override
  public void onCreate() {
    super.onCreate();
    mediaSession = new MediaSessionCompat(this, SESSION_TAG);
    mediaSession.setFlags(
      MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS |
      MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS
    );
    mediaSession.setMetadata(new MediaMetadataCompat.Builder()
      .putString(MediaMetadataCompat.METADATA_KEY_TITLE, getString(R.string.voice_source_name))
      .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, getString(R.string.app_name))
      .build());
    mediaSession.setPlaybackState(new PlaybackStateCompat.Builder()
      .setActions(
        PlaybackStateCompat.ACTION_PLAY |
        PlaybackStateCompat.ACTION_PAUSE |
        PlaybackStateCompat.ACTION_PLAY_PAUSE |
        PlaybackStateCompat.ACTION_SKIP_TO_NEXT |
        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS |
        PlaybackStateCompat.ACTION_STOP
      )
      .setState(PlaybackStateCompat.STATE_NONE, 0, 1.0f)
      .build());
    mediaSession.setCallback(new MediaSessionCompat.Callback() {
      @Override
      public void onPlay() {
        if (!openActivity(Intent.ACTION_VOICE_COMMAND, "play", null)) {
          VoiceCommandBridge.sendVoiceCommand("play", "", "media-browser");
        }
      }

      @Override
      public void onPause() {
        VoiceCommandBridge.sendVoiceCommand("pause", "", "media-browser");
      }

      @Override
      public void onSkipToNext() {
        VoiceCommandBridge.sendVoiceCommand("next", "", "media-browser");
      }

      @Override
      public void onSkipToPrevious() {
        VoiceCommandBridge.sendVoiceCommand("previous", "", "media-browser");
      }

      @Override
      public void onStop() {
        VoiceCommandBridge.sendVoiceCommand("stop", "", "media-browser");
      }

      @Override
      public void onPlayFromSearch(String query, Bundle extras) {
        String safeQuery = query == null ? "" : query.trim();
        if (!openActivity(Intent.ACTION_SEARCH, "search", safeQuery)) {
          VoiceCommandBridge.sendVoiceCommand("search", safeQuery, "media-browser");
        }
      }

      @Override
      public void onPlayFromMediaId(String mediaId, Bundle extras) {
        if (SEARCH_ID.equals(mediaId)) {
          openActivity(Intent.ACTION_SEARCH, "openSearch", null);
        }
      }
    });
    setSessionToken(mediaSession.getSessionToken());
    mediaSession.setActive(true);
  }

  @Nullable
  @Override
  public BrowserRoot onGetRoot(
    @NonNull String clientPackageName,
    int clientUid,
    @Nullable Bundle rootHints
  ) {
    return new BrowserRoot(ROOT_ID, null);
  }

  @Override
  public void onLoadChildren(
    @NonNull String parentMediaId,
    @NonNull Result<List<MediaBrowserCompat.MediaItem>> result
  ) {
    if (!ROOT_ID.equals(parentMediaId)) {
      result.sendResult(Collections.emptyList());
      return;
    }

    Bundle extras = new Bundle();
    extras.putString("source", "hh_music");
    MediaDescriptionCompat description = new MediaDescriptionCompat.Builder()
      .setMediaId(SEARCH_ID)
      .setTitle(getString(R.string.voice_source_name))
      .setSubtitle(getString(R.string.app_name))
      .setExtras(extras)
      .build();
    MediaBrowserCompat.MediaItem item = new MediaBrowserCompat.MediaItem(
      description,
      MediaBrowserCompat.MediaItem.FLAG_BROWSABLE
    );
    result.sendResult(Collections.singletonList(item));
  }

  private boolean openActivity(String action, String command, String query) {
    try {
      Intent intent = new Intent(this, MainActivity.class);
      intent.setAction(action);
      if (query != null) intent.putExtra(SearchManager.QUERY, query);
      if (command != null) intent.putExtra("voice_command", command);
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
      startActivity(intent);
      return true;
    } catch (Exception ignored) {
      // 后台启动限制由媒体助理处理；命令由调用方进入原生队列。
      return false;
    }
  }

  @Override
  public void onDestroy() {
    if (mediaSession != null) {
      mediaSession.setActive(false);
      mediaSession.release();
      mediaSession = null;
    }
    super.onDestroy();
  }
}
