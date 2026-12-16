package cn.toside.music.mobile.utils;

import androidx.annotation.Nullable;

import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.WritableMap;
import com.facebook.react.modules.core.DeviceEventManagerModule;

import java.util.ArrayDeque;

public class UtilsEvent {
  public static final String SCREEN_STATE = "screen-state";
  public static final String SCREEN_SIZE_CHANGED = "screen-size-changed";
  public static final String TV_REMOTE_EVENT = "tv-remote-event";
  public static final String LAN_SOURCE_EVENT = "lan-source-event";
  public static final String IME_EXIT_EVENT = "ime-exit";
  public static final String TV_VOICE_EVENT = "tv-voice-event";
  public static final String XIAO_AI_BRIDGE_STATUS = "xiaoai-bridge-status";

  private static final int MAX_PENDING_VOICE_EVENTS = 20;
  private static final ArrayDeque<WritableMap> pendingVoiceEvents = new ArrayDeque<>();
  private static boolean tvVoiceListenerReady = false;

  private static ReactApplicationContext sharedReactContext;

  private final ReactApplicationContext reactContext;
  UtilsEvent(ReactApplicationContext reactContext) {
    this.reactContext = reactContext;
    sharedReactContext = reactContext;
  }

  public void sendEvent(String eventName, @Nullable WritableMap params) {
    reactContext
      .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
      .emit(eventName, params);
  }

  public static void sendTVRemoteEvent(String eventType, int eventKeyAction, int repeatCount, int keyCode) {
    if (sharedReactContext == null || !sharedReactContext.hasActiveCatalystInstance()) return;

    WritableMap params = Arguments.createMap();
    params.putString("eventType", eventType);
    params.putInt("eventKeyAction", eventKeyAction);
    params.putInt("repeatCount", repeatCount);
    params.putInt("keyCode", keyCode);

    sharedReactContext
      .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
      .emit(TV_REMOTE_EVENT, params);
  }

  public static void sendLanSourceEvent(String action, String payload) {
    if (sharedReactContext == null || !sharedReactContext.hasActiveCatalystInstance()) return;

    WritableMap params = Arguments.createMap();
    params.putString("action", action);
    params.putString("payload", payload == null ? "" : payload);

    sharedReactContext
      .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
      .emit(LAN_SOURCE_EVENT, params);
  }

  public static void sendImeExit() {
    if (sharedReactContext == null || !sharedReactContext.hasActiveCatalystInstance()) return;

    sharedReactContext
      .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
      .emit(IME_EXIT_EVENT, Arguments.createMap());
  }

  /**
   * 语音命令：JS 监听器尚未就绪时先排队，避免冷启动丢“打开婳婳音乐/搜索”命令。
   */
  public static synchronized void sendTVVoiceEvent(WritableMap params) {
    if (params == null) return;
    if (sharedReactContext != null
      && sharedReactContext.hasActiveCatalystInstance()
      && tvVoiceListenerReady) {
      emitTVVoiceEvent(params);
      return;
    }
    while (pendingVoiceEvents.size() >= MAX_PENDING_VOICE_EVENTS) {
      pendingVoiceEvents.removeFirst();
    }
    pendingVoiceEvents.addLast(params);
  }

  public static synchronized void setTVVoiceListenerReady(boolean ready) {
    tvVoiceListenerReady = ready;
    if (!ready || sharedReactContext == null || !sharedReactContext.hasActiveCatalystInstance()) return;
    while (!pendingVoiceEvents.isEmpty()) {
      WritableMap event = pendingVoiceEvents.removeFirst();
      if (event != null) emitTVVoiceEvent(event);
    }
  }

  private static void emitTVVoiceEvent(WritableMap params) {
    sharedReactContext
      .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
      .emit(TV_VOICE_EVENT, params);
  }
  public static void sendXiaoAiBridgeStatus(String status) {
    try {
      if (sharedReactContext == null || !sharedReactContext.hasActiveCatalystInstance()) return;
      WritableMap params = Arguments.createMap();
      params.putString("status", status == null ? "" : status);
      params.putDouble("timestamp", System.currentTimeMillis());
      sharedReactContext
        .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
        .emit(XIAO_AI_BRIDGE_STATUS, params);
    } catch (Throwable ignored) { }
  }

}
