package cn.toside.music.mobile.utils;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.Handler;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 超级小爱 → 婳婳音乐 无障碍桥接。
 *
 * 小米电视的超级小爱并不调用通用 MediaBrowserService。开启本服务后，婳婳音乐会读取
 * com.xiaomi.voicecontrol / com.mitv.tvhome 的语音查询和播放器曲目节点，然后把查询转成
 * hhmusic://voice/search?q=... 或 hhmusic://voice/play?q=...，由婳婳音乐自己的搜索/播放链路完成。
 * 服务是可选增强：未启用无障碍时不影响应用任何原有功能。
 */
public class XiaoAiAccessibilityService extends AccessibilityService {
  private static final String TAG = "HHMusicXiaoAi";
  private static final String PREFS = "hh_music_xiaoai_bridge";
  private static final long QUERY_WINDOW_MS = 10000L;
  private static final long DEDUP_MS = 4500L;
  private static final long DEBOUNCE_MS = 350L;

  private final Handler handler = new Handler();
  private final List<String> voiceTexts = new ArrayList<>();
  private final List<String> playerTexts = new ArrayList<>();
  private long voiceTimestamp = 0L;
  private String rawVoiceQuery = "";
  private long lastQueryTimestamp = 0L;
  private String lastQuery = "";
  private long lastBridgeAt = 0L;
  private boolean pendingScan = false;
  private TextView overlay;
  private WindowManager windowManager;

  private final Runnable scanRunnable = new Runnable() {
    @Override public void run() {
      try {
        pendingScan = false;
        scanPlayerAndBridge();
      } catch (Throwable error) {
        Log.e(TAG, "scan failed", error);
      }
    }
  };

  @Override protected void onServiceConnected() {
    try {
      super.onServiceConnected();
      windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
      Log.i(TAG, "accessibility service connected");
      sendStatus("无障碍服务已连接，等待超级小爱语音");
    } catch (Throwable error) {
      Log.e(TAG, "onServiceConnected failed", error);
    }
  }

  @Override public void onAccessibilityEvent(AccessibilityEvent event) {
    try {
      if (event == null || event.getPackageName() == null) return;
      String pkg = event.getPackageName().toString();
      if ("com.xiaomi.voicecontrol".equals(pkg)) {
        captureVoiceTexts(event);
        return;
      }
      if ("com.mitv.tvhome".equals(pkg)
        || "com.kugou.android".equals(pkg)
        || "com.tencent.qqmusic".equals(pkg)
        || "com.netease.cloudmusic".equals(pkg)
        || "com.netease.cloudmusic.tv".equals(pkg)) {
        // 超级小爱的音乐请求会先拉起小米电视桌面/内置音乐插件的播放器窗口。
        // 以短时间窗口捕获窗口变化，再定时扫描当前播放器节点。
        capturePlayerTexts(event, pkg);
        scheduleScan();
      }
    } catch (Throwable error) {
      Log.e(TAG, "onAccessibilityEvent failed", error);
    }
  }

  @Override public void onInterrupt() {
    try {
      handler.removeCallbacks(scanRunnable);
      pendingScan = false;
      hideOverlay();
      Log.i(TAG, "accessibility service interrupted");
    } catch (Throwable error) {
      Log.e(TAG, "onInterrupt failed", error);
    }
  }

  @Override public void onDestroy() {
    try {
      handler.removeCallbacks(scanRunnable);
      hideOverlay();
      Log.i(TAG, "accessibility service destroyed");
    } catch (Throwable error) {
      Log.e(TAG, "onDestroy failed", error);
    }
    try { super.onDestroy(); } catch (Throwable ignored) {}
  }

  private void captureVoiceTexts(AccessibilityEvent event) {
    try {
      if (event.getText() != null) {
        for (CharSequence text : event.getText()) addVoiceText(text);
      }
      AccessibilityNodeInfo root = getRootInActiveWindow();
      if (root != null) {
        try { collectTexts(root, 0); } finally { root.recycle(); }
      }
    } catch (Throwable error) {
      Log.e(TAG, "captureVoiceTexts failed", error);
    }
  }

  private void addVoiceText(CharSequence text) {
    if (text == null) return;
    String value = text.toString().trim();
    if (value.length() < 2 || value.length() > 160) return;
    String lower = value.toLowerCase(Locale.ROOT);
    if (lower.equals("关闭") || lower.equals("取消") || lower.equals("返回") || lower.equals("暂停")
      || lower.equals("继续") || lower.equals("下一首") || lower.equals("上一首")) {
      // 媒体控制走 MediaSession/TrackPlayer，不覆盖为搜索 query。
      return;
    }
    // 只保留像语音点歌/搜索意图的文本，过滤音量、时间、状态提示等系统 UI 文案。
    boolean looksLikeRequest = value.contains("播放") || value.contains("我想听") || value.contains("想听")
      || value.contains("搜索") || value.contains("搜一下") || value.contains("查一下")
      || value.contains("点歌") || value.contains("来一首") || value.contains("放一首")
      || value.contains("的歌") || value.contains("的");
    if (!looksLikeRequest) return;
    if (!voiceTexts.contains(value)) voiceTexts.add(value);
    while (voiceTexts.size() > 8) voiceTexts.remove(0);
    rawVoiceQuery = value;
    voiceTimestamp = SystemClock.elapsedRealtime();
    if (value.length() <= 100) Log.i(TAG, "voice_text=" + value);
  }

  private void collectTexts(AccessibilityNodeInfo node, int depth) {
    if (node == null || depth > 7) return;
    for (int i = 0; i < node.getChildCount(); i++) {
      AccessibilityNodeInfo child = null;
      try {
        child = node.getChild(i);
        if (child == null) continue;
        CharSequence text = child.getText();
        if (text == null) text = child.getContentDescription();
        if (text != null && text.length() > 0) addVoiceText(text);
        collectTexts(child, depth + 1);
      } finally {
        if (child != null) child.recycle();
      }
    }
  }

  private void capturePlayerTexts(AccessibilityEvent event, String pkg) {
    try {
      if (event.getText() != null) {
        for (CharSequence text : event.getText()) {
          String value = text == null ? "" : text.toString().trim();
          if (value.length() < 2 || value.length() > 160) continue;
          if (value.contains("播放") || value.contains("搜索") || value.contains("小爱")) continue;
          if ("com.mitv.tvhome".equals(pkg)) playerTexts.add(value);
        }
        while (playerTexts.size() > 30) playerTexts.remove(0);
      }
    } catch (Throwable error) {
      Log.e(TAG, "capturePlayerTexts failed", error);
    }
  }

  private void collectPlayerTexts(AccessibilityNodeInfo node, int depth) {
    if (node == null || depth > 8) return;
    for (int i = 0; i < node.getChildCount(); i++) {
      AccessibilityNodeInfo child = null;
      try {
        child = node.getChild(i);
        if (child == null) continue;
        CharSequence text = child.getText();
        if (text == null) text = child.getContentDescription();
        if (text != null) {
          String value = text.toString().trim();
          if (value.length() >= 2 && value.length() <= 120
            && child.isVisibleToUser()
            && !value.contains("播放") && !value.contains("搜索")
            && !value.contains("小爱") && !value.contains("确定")
            && !value.contains("取消") && !value.contains("返回")) {
            playerTexts.add(value);
          }
        }
        collectPlayerTexts(child, depth + 1);
      } finally {
        if (child != null) child.recycle();
      }
    }
    while (playerTexts.size() > 30) playerTexts.remove(0);
  }

  private void scheduleScan() {
    if (pendingScan) return;
    pendingScan = true;
    handler.removeCallbacks(scanRunnable);
    handler.postDelayed(scanRunnable, DEBOUNCE_MS);
  }

  private void scanPlayerAndBridge() {
    AccessibilityNodeInfo root = getRootInActiveWindow();
    if (root == null) return;
    try {
      collectPlayerTexts(root, 0);
      String title = findPlayerText(root, new String[] {
        "com.mitv.tvhome:id/player_song_name",
        "com.mitv.tvhome:id/player_title",
        "com.mitv.tvhome:id/music_title",
        "com.mitv.tvhome:id/song_name",
        "com.mitv.tvhome:id/tv_song_name"
      }, new String[] {"歌名", "歌曲名", "当前播放", "song", "title"});

      String artist = findPlayerText(root, new String[] {
        "com.mitv.tvhome:id/player_singer_name",
        "com.mitv.tvhome:id/player_artist_name",
        "com.mitv.tvhome:id/music_artist",
        "com.mitv.tvhome:id/singer_name",
        "com.mitv.tvhome:id/tv_singer_name"
      }, new String[] {"歌手", "演唱", "artist", "singer"});

      long now = SystemClock.elapsedRealtime();
      String query = buildQuery(title, artist, now);
      if (TextUtils.isEmpty(query)) return;
      if (query.equals(lastQuery) && now - lastQueryTimestamp < DEDUP_MS) return;
      if (now - lastBridgeAt < DEDUP_MS) return;

      lastQuery = query;
      lastQueryTimestamp = now;
      lastBridgeAt = now;
      Log.i(TAG, "bridge player query=" + query + " title=" + title + " artist=" + artist + " rawVoice=" + rawVoiceQuery);
      showOverlay("正在用婳婳音乐搜索: " + query);
      sendToHhMusic(query, true);
    } finally {
      root.recycle();
    }
  }

  private String buildQuery(String title, String artist, long now) {
    String voice = "";
    if (!voiceTexts.isEmpty() && now - voiceTimestamp <= QUERY_WINDOW_MS) {
      voice = cleanVoiceQuery(rawVoiceQuery.isEmpty() ? voiceTexts.get(voiceTexts.size() - 1) : rawVoiceQuery);
    }
    // 超级小爱的原始语音是最可靠的意图来源；系统音乐插件窗口文本经常混入推荐、广告或串歌信息。
    // 只有语音为空时，才把系统曲名/歌手作为兜底。
    if (!TextUtils.isEmpty(voice)) return voice;
    if (!TextUtils.isEmpty(title)) {
      if (!TextUtils.isEmpty(artist) && !title.contains(artist)) return (title + " " + artist).trim();
      return title.trim();
    }
    // 固件变化兜底：从当前可见节点里寻找类似“歌名 / 歌手”的成对文本。
    if (!playerTexts.isEmpty()) {
      for (int i = playerTexts.size() - 1; i >= 0; i--) {
        String candidate = playerTexts.get(i);
        if (candidate.length() >= 2 && candidate.length() <= 80
          && !candidate.contains("：") && !candidate.contains(":")
          && !candidate.matches("^[0-9: /-]+$")) {
          return candidate;
        }
      }
    }
    return "";
  }

  private String cleanVoiceQuery(String raw) {
    String q = raw == null ? "" : raw.trim();
    // 常见小爱指令前缀/后缀清理，保留歌名与歌手作为搜索词。
    q = q.replaceFirst("^(小爱同学|小爱)[,，:：\\s]*", "");
    q = q.replaceFirst("^(请|帮我|给我|我想听|想听|我要听|播放|搜索|搜一下|搜搜|找一下|找找|来一首|点一首|点播)", "");
    q = q.replaceFirst("(这首歌|的音乐|的歌曲|吧|好吗|谢谢|一下)$", "");
    return q.trim();
  }

  private String findPlayerText(AccessibilityNodeInfo root, String[] ids, String[] hints) {
    if (root == null) return "";
    try {
      for (String id : ids) {
        List<AccessibilityNodeInfo> nodes = root.findAccessibilityNodeInfosByViewId(id);
        if (nodes == null) continue;
        for (AccessibilityNodeInfo node : nodes) {
          if (node == null) continue;
          try {
            if (!node.isVisibleToUser()) continue;
            CharSequence value = node.getText();
            if (value == null) value = node.getContentDescription();
            if (value != null && !TextUtils.isEmpty(value.toString().trim())) {
              return value.toString().trim();
            }
          } finally {
            try { node.recycle(); } catch (Throwable ignored) {}
          }
        }
      }
    } catch (Throwable error) {
      Log.e(TAG, "findPlayerText failed", error);
    }
    return "";
  }

  private void sendToHhMusic(String query, boolean play) {
    try {
      Uri uri = new Uri.Builder()
        .scheme("hhmusic")
        .authority("voice")
        .path(play ? "/play" : "/search")
        .appendQueryParameter("q", query)
        .build();
      Intent intent = new Intent(Intent.ACTION_VIEW, uri);
      intent.setPackage(getPackageName());
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
      startActivity(intent);
      sendStatus("已转发小爱请求: " + query);
    } catch (Exception error) {
      Log.e(TAG, "send hhmusic intent failed", error);
      sendStatus("转发失败: " + error.getClass().getSimpleName());
    }
  }

  private void showOverlay(String text) {
    try {
      hideOverlay();
      if (windowManager == null) return;
      overlay = new TextView(this);
      overlay.setText(text);
      overlay.setTextColor(Color.WHITE);
      overlay.setTextSize(26f);
      overlay.setGravity(Gravity.CENTER);
      overlay.setBackgroundColor(Color.rgb(5, 10, 18));
      WindowManager.LayoutParams params = new WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
          | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
          | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
      );
      params.gravity = Gravity.BOTTOM;
      params.y = 72;
      windowManager.addView(overlay, params);
      handler.postDelayed(this::hideOverlay, 1800L);
    } catch (Exception ignored) {
      overlay = null;
    }
  }

  private void hideOverlay() {
    if (overlay != null && windowManager != null) {
      try { windowManager.removeView(overlay); } catch (Exception ignored) { }
    }
    overlay = null;
  }

  private void sendStatus(String status) {
    Log.i(TAG, status);
    UtilsEvent.sendXiaoAiBridgeStatus(status);
  }
}
