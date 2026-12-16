# 婳婳音乐 TV

> 基于 [kaosZL/ZL_Musicos](https://github.com/kaosZL/ZL_Musicos) 持续更新的 Android TV 大屏音乐播放器。

- 新仓库：[Yugongzi666/hh_music](https://github.com/Yugongzi666/hh_music)
- 当前版本：`1.9.38`
- 默认音源：杰翔聚合音源 `v2.4.8`
- 下载：[Releases](https://github.com/Yugongzi666/hh_music/releases)

![平台](https://img.shields.io/badge/platform-Android_TV_%7C_盒子_%7C_平板-111113?style=flat-square)
![语音](https://img.shields.io/badge/小爱同学-语音控制-1F6FEB?style=flat-square)
![License](https://img.shields.io/badge/license-Apache--2.0-green?style=flat-square)

---

## 项目简介

婳婳音乐 TV 是在 ZL-Musicos 基础上更新的 Android TV 音乐播放器，保留原有的大屏焦点导航、音乐馆、歌单、逐字歌词和手机扫码控制，并针对小爱同学、默认音源和品牌信息做了增强。

### 基于 ZL-Musicos 的更新

- App 名称改为：`hh_music`
- 中文显示名：**婳婳音乐**
- 全新深色薄荷青音乐 logo、启动页、TV 横幅、桌面图标、手机遥控页和语言资源同步更新
- 默认音乐源改为：**杰翔聚合音源 v2.4.8**
- 增加 Android 标准 `MediaBrowserService`
- 增加系统媒体源名称：**画画音乐**
- 增加小爱同学语音搜索和播放控制入口
- 修复语音命令中 `play` 被误判为打开搜索页的问题
- GitHub Actions 自动构建 APK 和更新清单

---

## 小爱同学语音控制

本项目同时使用：

- Android `MediaSession`：处理播放、暂停、上一首、下一首
- Android `MediaBrowserService`：向系统媒体源暴露“画画音乐”
- Android 语音 Intent：接收搜索词和语音命令
- 冷启动命令队列：App 未启动时不丢失语音命令

> 实际可用能力取决于小米电视的系统版本、超级小爱版本和 Xiaomi 媒体源策略。建议使用超级小爱 V5.10 及以上版本。

### 超级小爱无障碍桥接（推荐）

由于小米电视的超级小爱不会自动把第三方 `MediaBrowserService` 加入“音乐播放源”，从 `1.9.37` 起婳婳音乐内置可选的无障碍桥接：

1. 打开 **设置 → 偏好设置 → 超级小爱无障碍桥接**（默认开启）。
2. 点击 **打开无障碍设置**，在系统无障碍列表中找到“婳婳音乐”并开启。
3. 电视上唤醒超级小爱，说出“播放周杰伦的晴天”或“搜索周杰伦”。
4. 婳婳音乐会捕获小爱的语音/播放器歌曲信息，自动打开搜索并播放第一名结果（或仅展示搜索结果）。

示例：

```text
小爱同学，打开婳婳音乐
小爱同学，播放周杰伦的晴天
小爱同学，我想听林俊杰
小爱同学，搜索陈奕迅
小爱同学，下一首
小爱同学，暂停
```

> 说明：不同小米电视固件对小爱语音的解析和播放器节点不同；如果超级小爱仍只启动系统音乐源，请打开婳婳音乐的无障碍服务后再试。

桥接是可选增强：未开启无障碍权限时，不影响婳婳音乐正常使用。小米系统升级后如果控件布局变化，可在“运行日志”中查看 `HHMusicXiaoAi` 记录并继续适配。

### 支持指令示例

启动或切回 App：

```text
小爱同学，打开婳婳音乐
小爱同学，打开画画音乐
```

播放控制：

```text
小爱同学，暂停
小爱同学，继续播放
小爱同学，下一首
小爱同学，上一首
小爱同学，停止播放
```

搜索与点歌：

```text
小爱同学，搜索周杰伦
小爱同学，播放周杰伦
小爱同学，我想听周杰伦
小爱同学，播放晴天
```

搜索类命令会优先打开电视端搜索页并填入选中的关键词。为了避免误播翻唱、Live 或错误版本，默认不会自动播放搜索结果第一条；可以在播放器中手动选择。

### 语音源显示名称

系统媒体源名称已经配置为：

```text
画画音乐
```

这样即使“婳”字被语音识别成“画”，也能通过“画画音乐”作为媒体源名称进行匹配。

如果超级小爱的音乐播放源列表中仍然没有“画画音乐”，通常不是 App 内缺少实现，而是电视系统对第三方媒体源有白名单或版本限制。本项目已经提供标准 `MediaBrowserService`，但无法绕过小米系统级白名单。

---

## 默认音源

首次启动优先加载：

**杰翔聚合音源 v2.4.8**

- 来源：[Gitee 音源脚本](https://gitee.com/yygitee118/jiexiang-Music-Source/raw/main/%E6%9D%B0%E7%BF%94%E9%9F%B3%E4%B9%90%E6%BA%90.js)
- 许可：MIT
- 打包位置：`android/app/src/main/assets/script/tv-default-user-api-jiexiang.js`
- 音源脚本由第三方作者维护，本项目不存储或分发音频文件

原有预置音源“聚合 API”和“野草”继续保留，作为默认音源失效时的后备。

在设置中可以：

- 切换音源
- 删除当前音源
- 导入自定义音源
- 通过手机扫码管理音源

---

## 安装

推荐大多数 64 位电视或盒子：

[下载 arm64-v8a APK](https://github.com/Yugongzi666/hh_music/releases/latest)

不确定电视架构时：

[下载 universal APK](https://github.com/Yugongzi666/hh_music/releases/latest)

安装后第一次启动建议：

1. 打开一次婳婳音乐，让系统注册媒体服务
2. 确认桌面名称为“婳婳音乐”
3. 在超级小爱中尝试“打开婳婳音乐”
4. 播放一首歌后尝试“暂停”“下一首”
5. 如果音乐播放源列表没有刷新，重启电视后再查看

---

## 常见问题

### 小爱无法打开婳婳音乐

确认电视机型支持第三方应用语音启动，并尝试：

```text
小爱同学，打开画画音乐
```

“婳”是生僻字，部分电视会把它识别成“画”。

### 小爱可以打开，但不能播控

确认：

- 电视超级小爱版本较新
- 婳婳音乐正在后台播放
- 系统没有限制后台媒体服务
- 安装的是 `1.9.35` 或更新版本

### 音乐播放源里没有画画音乐

本项目已经注册：

```xml
<action android:name="android.media.browse.MediaBrowserService" />
```

并提供媒体源名称“画画音乐”。如果仍然不显示，通常是小米电视系统没有开放第三方媒体源，属于系统白名单限制，不是普通 App 代码可以强制添加的。

---

## 遥控器和手机控制

即使小爱语音不可用，仍可使用：

- 电视遥控器方向键 / OK / 返回键
- 媒体播放键
- 手机扫码进入手机互联控制台
- 手机端远程搜歌、导入音源和歌单
- 手机端查看运行日志

---

## 构建

本地只做代码修改，APK 通过 GitHub Actions 构建：

[查看构建工作流](https://github.com/Yugongzi666/hh_music/actions/workflows/build-apk.yml)

构建流程：

```text
npm ci
→ TypeScript 类型检查
→ 单元测试
→ React Native Bundle
→ Gradle assembleRelease
→ 上传 APK
→ 创建/更新 Release
→ 更新 publish/tv-version.json
```

---

## 致谢与许可

本项目基于以下开源项目继续开发：

- [LX Music](https://github.com/lyswhut/lx-music-mobile)
- [ZL-Musicos](https://github.com/kaosZL/ZL_Musicos)
- [lx-music-mobile-lulu](https://github.com/pdone/lx-music-mobile-lulu)

默认音源：杰翔聚合音源，MIT License。

本项目仅用于学习、研究和个人设备体验，不内置任何版权音乐音频，不提供付费分发服务。请遵守当地法律法规及音乐平台版权要求。
