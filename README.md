<p align="center">
  <img src="docs/assets/hero_banner.svg" alt="Kaki — 面向 Android 手机与平板的原生音乐播放器" width="100%" />
</p>

**Kaki** 是一款面向 Android 手机与平板的原生音乐播放器，采用纯 Kotlin + Jetpack Compose + Material 3 + AndroidX Media3 构建，**零 GMS 依赖**，Release 安装包仅约 **2.5 MB**。

## 界面预览

### 手机端

<p align="center">
  <img src="docs/screenshots/phone_discover.png" width="32%" alt="手机端发现页" />
  &nbsp;&nbsp;&nbsp;
  <img src="docs/screenshots/phone_profile.png" width="32%" alt="手机端个人与设置页" />
</p>

### 平板端

<p align="center">
  <img src="docs/screenshots/tablet_3pane.png" width="48%" alt="平板端三栏常驻布局" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/tablet_player.png" width="48%" alt="平板端横屏流光播放页与同步歌词" />
</p>

## 主要功能

- **网易云音乐完整接入**：纯 Kotlin 原生实现 EAPI / WEAPI / XEAPI，支持扫码登录、每日推荐、无限续播私人 FM、完整排行榜、歌单管理（新建 / 收藏 / 移除 / 删除）、歌曲评论与楼层回复、网易云盘。
- **高规格音频播放**：基于 AndroidX Media3，支持 0ms 无缝切歌、Wi-Fi / 移动网络分策略音质（标准 / 极高 / 无损 SQ / Hi-Res）、自定义流式缓存、音量均衡、倍速播放、睡眠定时、本地音乐扫描与播放，以及列表循环 / 随机 / 单曲循环 / 心动模式。
- **外观与动效**：遵循 Material 3 Expressive 风格，支持浅色 / 深色 / 跟随系统、封面与壁纸动态取色、Material / 流光双播放页外观、共享元素过渡与 Seam 溶解等细腻动效，并支持应用图标一键切换。
- **手机与平板自适应布局**：自动识别平板设备（亦可在设置中手动开关），提供「三栏常驻」与「紧凑悬浮底栏（支持设置左右位置及手势隐藏/唤出）」两套大屏布局。
- **隐私与本地备份**：本地凭证采用 Android Keystore 加密存储并具备异常兜底；支持通过系统文件选择器导出 / 恢复 `kaki-backup.zip`（仅含偏好与历史记录，不包含账号凭证）。

## 构建说明

- 环境要求：JDK 17、Android SDK 36（minSdk 26 / targetSdk 36）、Gradle 8.11.1。
- 本地构建：
  ```bash
  gradle -p android assembleRelease
  ```
- 正式签名需在本地配置 `android/keystore.properties`（已列入 `.gitignore`，不入库）。

## 鸣谢

衷心感谢以下开源项目的灵感与参考：

- **[Yoin](https://github.com/search?q=Yoin)**（Apache License 2.0）：感谢其 Material 3 Expressive 视觉与动效理念以及 Seam 边缘溶解设计带来的启发。
- **[CirrusMusic](https://github.com/search?q=CirrusMusic)**：感谢其早期协议结构与设计思路的参考。
- 同时感谢 **AndroidX / Jetpack Compose / Media3 / OkHttp / Coil / ZXing** 等优秀开源生态库。

更多开源许可详情见 [NOTICE.md](NOTICE.md)。
