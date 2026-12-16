package cn.toside.music.mobile.utils;

import android.app.SearchManager;
import android.content.Intent;
import android.net.Uri;
import android.provider.MediaStore;
import android.speech.RecognizerIntent;
import android.text.TextUtils;
import android.util.Log;

import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.WritableMap;

import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 将系统/小爱发来的语音类 Intent 归一化成 React Native 可消费的命令。
 *
 * 只解析搜索和播放控制，不执行任何脚本，也不读取用户文件。
 */
public final class VoiceCommandBridge {
  private static final String TAG = "HHMusicVoice";
  private static final String ACTION_HHMUSIC_VOICE = "com.gongziyu.hhmusic.action.VOICE_COMMAND";
  private static final AtomicInteger SEQUENCE = new AtomicInteger();

  private VoiceCommandBridge() {}

  public static void handleIntent(Intent intent) {
    if (intent == null || intent.getAction() == null) return;

    String action = intent.getAction();
    ArrayList<String> speechResults = intent.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
    String query = firstNonEmpty(
      intent.getStringExtra(SearchManager.QUERY),
      intent.getStringExtra(Intent.EXTRA_TEXT),
      intent.getStringExtra("android.intent.extra.QUERY"),
      intent.getStringExtra("query"),
      intent.getStringExtra("keyword"),
      intent.getStringExtra("text"),
      intent.getStringExtra("q"),
      speechResults == null || speechResults.isEmpty() ? null : speechResults.get(0)
    );
    String explicitCommand = firstNonEmpty(
      intent.getStringExtra("voice_command"),
      intent.getStringExtra("command"),
      intent.getStringExtra("cmd")
    );

    Uri data = intent.getData();
    if (data != null) {
      String scheme = data.getScheme();
      if ("hhmusic".equalsIgnoreCase(scheme) || "lxmusic".equalsIgnoreCase(scheme)) {
        String host = data.getHost();
        if ("voice".equalsIgnoreCase(host)) {
          query = firstNonEmpty(
            data.getQueryParameter("q"),
            data.getQueryParameter("query"),
            data.getQueryParameter("keyword"),
            query
          );
          String voicePath = data.getPath() == null ? "" : data.getPath().toLowerCase(Locale.ROOT);
          if (voicePath.contains("play")) {
            explicitCommand = TextUtils.isEmpty(query) ? "openSearch" : "voicePlay";
          } else if (voicePath.contains("command")) {
            explicitCommand = firstNonEmpty(data.getQueryParameter("action"), data.getQueryParameter("command"), explicitCommand);
          } else {
            explicitCommand = TextUtils.isEmpty(query) ? "openSearch" : "search";
          }
        } else if ("search".equalsIgnoreCase(host)) {
          query = firstNonEmpty(
            data.getQueryParameter("q"),
            data.getQueryParameter("query"),
            data.getQueryParameter("keyword"),
            query
          );
          explicitCommand = TextUtils.isEmpty(query) ? "openSearch" : "search";
        } else if ("command".equalsIgnoreCase(host)) {
          explicitCommand = firstNonEmpty(data.getQueryParameter("action"), data.getQueryParameter("command"), explicitCommand);
          query = firstNonEmpty(data.getQueryParameter("q"), data.getQueryParameter("query"), query);
        }
      }
    }

    String command = null;
    if (Intent.ACTION_VOICE_COMMAND.equals(action) && !TextUtils.isEmpty(explicitCommand)) {
      command = explicitCommand;
    } else if (Intent.ACTION_SEARCH.equals(action)
      || Intent.ACTION_ASSIST.equals(action)
      || Intent.ACTION_VOICE_COMMAND.equals(action)) {
      command = TextUtils.isEmpty(query) ? "openSearch" : "search";
    } else if (MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH.equals(action)) {
      command = TextUtils.isEmpty(query) ? "openSearch" : "search";
    } else if (ACTION_HHMUSIC_VOICE.equals(action)) {
      command = explicitCommand;
    } else if (Intent.ACTION_VIEW.equals(action)) {
      command = explicitCommand;
    }

    if (command == null) command = explicitCommand;
    command = normalizeCommand(command, query);
    if (command == null) return;

    emitVoiceEvent(command, query, action, intent);
  }

  /** Used by MediaBrowserServiceCompat callbacks when the system assistant invokes media controls. */
  public static void sendVoiceCommand(String command, String query, String rawAction) {
    String normalized = normalizeCommand(command, query);
    if (normalized == null) return;
    emitVoiceEvent(normalized, query, rawAction, null);
  }

  private static void emitVoiceEvent(String command, String query, String action, Intent intent) {
    String safeQuery = query == null ? "" : query.trim();
    WritableMap event = Arguments.createMap();
    event.putString("id", "voice-" + System.currentTimeMillis() + "-" + SEQUENCE.incrementAndGet());
    event.putString("action", command);
    event.putString("query", safeQuery);
    event.putString("rawAction", action == null ? "" : action);
    String sourcePackage = intent == null
      ? "media-browser"
      : firstNonEmpty(intent.getPackage(), intent.getComponent() == null ? null : intent.getComponent().getPackageName());
    event.putString("sourcePackage", sourcePackage == null ? "media-browser" : sourcePackage);
    event.putDouble("timestamp", System.currentTimeMillis());

    Log.i(TAG, "intent action=" + action + " command=" + command + " query=" + safeQuery);
    UtilsEvent.sendTVVoiceEvent(event);
  }

  private static String normalizeCommand(String command, String query) {
    if (command == null) return null;
    String normalized = command.trim().toLowerCase(Locale.ROOT);
    if (normalized.isEmpty()) return null;

    switch (normalized) {
      case "search":
        return TextUtils.isEmpty(query) ? "openSearch" : "search";
      case "open_search":
      case "opensearch":
        return "openSearch";
      case "search_play":
      case "searchplay":
        return "search";
      case "voice_play":
      case "voiceplay":
        return TextUtils.isEmpty(query) ? "openSearch" : "voicePlay";
      case "play":
        return TextUtils.isEmpty(query) ? "play" : "search";
      case "pause":
        return "pause";
      case "resume":
      case "continue":
        return "play";
      case "toggle":
      case "play_pause":
      case "toggle_play":
        return "toggle";
      case "next":
      case "skip_next":
        return "next";
      case "prev":
      case "previous":
      case "skip_previous":
        return "previous";
      case "stop":
        return "stop";
      default:
        return null;
    }
  }

  private static String firstNonEmpty(String... values) {
    for (String value : values) {
      if (value != null && !value.trim().isEmpty()) return value.trim();
    }
    return null;
  }
}
