# Malena（Kotlin 版）

Malena 是一款专为 [Subsonic 兼容](http://www.subsonic.org/pages/api.jsp)服务器（[Subsonic](http://www.subsonic.org/pages/index.jsp)、[Navidrome](https://www.navidrome.org/)、[Airsonic](https://airsonic.github.io/) 等）设计的 Android 开源音乐流媒体应用，以现代媒体播放器的风格提供整洁便捷的音乐访问体验。包名 `com.malena`，当前版本 `1.3.0-kotlin`。

这是 Malena 的**原生 Kotlin / Jetpack Compose 版**：由 Flutter 版 Malena 重写而来，Flutter 版基于开源应用 **Subtracks**（fork 后改名 Malena）。本版保持与 Flutter 版相同的外观与功能集，播放层使用 Media3/ExoPlayer。

> Malena is an Android open source music streaming app for Subsonic-API-compatible servers (Subsonic, Navidrome, Airsonic, and more). This is the native Kotlin/Jetpack Compose edition, rewritten from the Flutter edition of Malena, which is based on the open source Subtracks app.

## 功能

- 专辑与艺术家封面（详情/正在播放为全分辨率），歌曲行歌手前音质徽章（如 `FLAC 900K`，含收藏页）
- 无缝播放；队列管理（拖拽排序、清空）；循环/随机；电台模式（相似歌曲续播）
- 服务器公网 / 局域网 / 混合三模式，混合模式自动选路切换
- 首页随心听轮播、播放最多/最近播放/已收藏分区，下拉刷新
- 媒体库歌曲（全量分页）/专辑/播放列表/艺术家，可排序；播放列表新建/删除/加歌/移除
- 搜索艺术家、专辑、歌曲，每类「查看更多」分页；流派白名单卡片浏览
- 收藏（歌曲/专辑/艺术家）、长按上下文菜单（收藏/电台/下载/加歌单/查看歌手专辑）
- 歌手简介与相似歌手；歌词（服务器 / LRCLIB）；Scrobble 上报
- 离线下载与下载管理（队列、进度、失败重试、已下载离线播放）
- 最大比特率 Wi-Fi / 移动网络分别设置；流媒体格式、主题、歌词源设置
- 各列表页统一加载 / 空 / 错误三态提示，错误可重试
- 分享调试日志；支持开发者捐赠弹窗；中英文界面（另含多语言字符串资源）

## 构建

需要 JDK 17 与 Android SDK（compileSdk/targetSdk 36，minSdk 26）。

```bash
# 配置 Android SDK 路径（二选一）
export ANDROID_HOME="$HOME/Android/Sdk"
# 或在 local.properties 写 sdk.dir=/path/to/Android/Sdk

./gradlew assembleDebug
# APK 输出：app/build/outputs/apk/debug/app-debug.apk

./gradlew assembleRelease
# APK 输出：app/build/outputs/apk/release/
```

技术栈：Kotlin、Jetpack Compose（Material 3）、Media3/ExoPlayer、Coil、OkHttp、DataStore。Subsonic API 客户端为自写实现（XML 解析，token/密码两种鉴权）。

## F-Droid / fastlane metadata

`metadata/` 为 fastlane 结构（`en-US`、`zh-CN`：标题、短/长描述、图标、featureGraphic、截图、changelogs），供 F-Droid 等商店读取。截图沿用 Flutter 版（界面已对齐），后续可换 Kotlin 版实机截图。

## 隐私

Malena 不含广告、不收集个人数据，没有用于接收数据的服务器；只与你配置的音乐服务器通信，设备上仅保存服务器配置与偏好设置。

## 许可

GNU General Public License v3.0（见 [LICENSE](LICENSE)）。基于 Subtracks，图标源自作者手绘双音符笑脸。
