<p align="center">
  <img src="./assets/megurine-te-logo.png" alt="Megurine TE" width="120">
</p>

<h1 align="center">Megurine TE</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Version-1.0.0-3DDC84?labelColor=555&logo=android" alt="Version">
  <img src="https://img.shields.io/badge/Android-13%2B-3DDC84?labelColor=555&logo=android" alt="Android">
  <img src="https://img.shields.io/badge/Kotlin-purple?labelColor=555&logo=kotlin" alt="Kotlin">
  <img src="https://img.shields.io/badge/Compose%20Miuix-blue?labelColor=555" alt="Miuix">
  <img src="https://img.shields.io/badge/Media3-4F6BED?labelColor=555" alt="Media3">
  <img src="https://img.shields.io/badge/License-AGPL--3.0-orange?labelColor=555" alt="License">
</p>

<p align="center">一款为小米澎湃 OS 深度定制的多音源音乐播放器</p>

> 如果这个项目对你有帮助，欢迎点一个 ⭐ Star。

## 简介

**Megurine TE** 是基于 [misaka10902/Megurine](https://github.com/misaka10902/Megurine) 定制的分支版本，在保留原版 MIUIX 设计语言和多音源播放能力的基础上，加入了在线模式开关、本地/云端页签、日语与粤语注音、罗马音三态等个性化功能，并对播放页、曲库、转场动画和启动性能做了大量优化。

- 基于 Compose Miuix 构建，界面与交互高度契合小米澎湃 OS
- 支持 MusicFree 在线音源、本地歌曲、WebDAV 云端曲库与 LISTEN.moe 在线电台
- 保留 Kuromoji 词典与 OOBE 引导，正式签名发布
- 当前版本：**1.0.0**（versionCode 1）

## 界面预览

| 首页 | 播放页 · 圆形封面 |
| :---: | :---: |
| <img src="./assets/te-1-home.jpg" width="260" alt="首页"> | <img src="./assets/te-2-player-cover.jpg" width="260" alt="播放页"> |

| 播放页 · 歌词（罗马音 + 中文翻译） | 专辑页 |
| :---: | :---: |
| <img src="./assets/te-3-player-lyrics.jpg" width="260" alt="歌词"> | <img src="./assets/te-4-album.jpg" width="260" alt="专辑"> |

| 歌手页 | 曲库 |
| :---: | :---: |
| <img src="./assets/te-5-artist.jpg" width="260" alt="歌手"> | <img src="./assets/te-6-library.jpg" width="260" alt="曲库"> |

| 我的 | 专辑列表 |
| :---: | :---: |
| <img src="./assets/te-7-profile.jpg" width="260" alt="我的"> | <img src="./assets/te-8-albums.jpg" width="260" alt="专辑列表"> |

## TE 版新增与定制

### 在线模式开关
- 设置 → 音源中新增 **在线模式** 总开关，统一管理是否使用在线音源；关闭时同步隐藏音源标签，首页不再显示依赖在线数据的榜单与艺人副标题。
- 在线模式开启后可选择底部第二页为 **榜单** 或 **专辑**；关闭时底栏第二页固定显示为「专辑」，横屏/竖屏表现一致。
- 首页「艺人推荐」头像下的副标题仅在线模式显示，离线时保持简洁。

### 曲库与标签
- 首页四模块布局：**首页 / 专辑 / 曲库 / 我的**，专辑页独立成栏。
- 曲库支持本地与文件夹页签，云端曲库独立管理；右上角提供多选入口。
- 专辑页歌手名可点击直接跳转到歌手页；多歌手歌曲会弹出歌手选择。

### 歌词与注音
- 基于 Kuromoji IPADIC 词典与罗马音三态，支持日语歌词的假名注音与罗马音显示，并可切换状态。
- 支持粤语注音，歌词翻译与注音分层展示。
- 移除无效的「显示音译」开关；删除逐字卡拉 OK 效果，保持歌词清爽。

### 播放页与头像
- 默认使用圆形封面，可按需切换；锁屏/通知媒体卡片的封面角标改为 App 圆形图标。
- 播放页点击歌曲名跳转到专辑、点击歌手名跳转到歌手页（圆形/方形封面与沉浸封面模式均可用）。
- 头像缓存机制：已加载过的头像进入歌手页时秒显；后台仅对比封面 URL，相同则不动，不同才替换，避免闪烁。
- 新增 Modern Standby、输出设备显示、壁纸、封面还原、歌词 9 档字重等上游能力。

### 性能与稳定性
- 针对设置页进出、横竖屏滑动、开屏动画与播放栏展开做了专项优化，转场更跟手。
- 根页面保活、缓存与记忆化减少重复重组；内置基线配置，配合 AOT 编译冷启动更稳。
- 修复词典加载闪退、专辑标题与转色等问题；保留 OOBE 引导与完整安装包，不做瘦身。

## 继承自上游的功能

### MusicFree 在线音源
- **混合引擎**：MusicFree 负责音源搜索、歌单数据、播放与下载，平台 API 提供歌手/专辑/歌单信息与分享外链。
- **自定义音源**：通过链接导入 MusicFree 音源，拖拽调整优先级，搜索时切换不同音源。
- **歌单与元数据**：歌单搜索与推荐、QQ/网易/酷狗/酷我/咪咕官方元数据源匹配、基于 MusicFree API 的歌单导入。
- **智能换源**：为歌曲匹配不同音源，切换音源时播放内容基本保持一致。
- **猜你想听**：根据历史播放推荐相关歌曲，并支持历史记录、歌曲/歌手收藏与歌单偏好。

### 本地与云端曲库
- 扫描 MediaStore 曲库，管理并播放本地歌曲。
- 连接 WebDAV 服务器播放云端存储的歌曲。

### LISTEN.moe 在线电台
- 实时收听 ACG/JPOP/KPOP 等日韩流行歌曲，可获取 MusicFree 同名歌曲切换到在线音源播放。

### 美学设计与基础体验
- 严格遵循 Miuix 规范，提供与澎湃 OS 接近的视觉与操控体验。
- 自定义深浅色、壁纸、主题色与动态取色；播放页支持沉浸封面、背景风格、标题与歌词位置、隐藏控件、字体与字重调整。
- 基于 Miuix-Glass 适配多种屏幕布局与播放界面布局（含大屏与横屏）。

### 特色功能
- 小米超级岛拖拽分享、Lyrico 歌词适配、设备连接切换。
- 系统媒体控制器图标自定义、播放栏双栏歌词、封面旋转、自动去除歌词空行。
- 内置均衡器与高级音效方案。

## 运行要求

- Android 13（API 33）或更高版本。
- 首次运行需授予通知与「音乐和音频」读取权限。
- 当前 APK 提供 `arm64-v8a` 架构。
- 本应用不内置任何音源接口，导入第三方音源请遵循对应协议。

## 下载与安装

前往 [Releases](https://github.com/YUYEYU1412/Megurine-TE/releases) 下载最新 APK 安装。应用内「设置 → 检查更新」会自动检测本仓库的最新正式版。

## 自行构建

```bash
# Release
./gradlew :app:assembleRelease

# Debug
./gradlew :app:assembleDebug
```

产物路径：`app/build/outputs/apk/release/app-release.apk`

## 声明

- 本项目沿用上游的 AGPL-3.0 协议开源，使用 Miuix、AndroidX Media3 等 Apache-2.0 组件。
- 本软件为免费软件，若在闲鱼等平台发现商家兜售，请向平台举报。
- 本项目唯一发布渠道为 GitHub Releases，请谨防上当受骗。
- 本应用不支持导入 LX Music 音源，请仔细甄别音源类型。

## 致谢

- [misaka10902/Megurine](https://github.com/misaka10902/Megurine) — 上游项目
- [MusicFree](https://github.com/maotoumao/MusicFree) — 音源服务提供
- [LISTEN.moe](https://listen.moe/) — 电台模式服务提供
- [Melox](https://github.com/Inefy-03/Melox)、[Halcyon](https://github.com/Kifranei/Halcyon)、[Sonance](https://github.com/gxslcl/Sonance)、[bdFun](https://github.com/QxTeak/bdFun) — UI/UX 与音效方案参考
- [Lyrico Plugins](https://github.com/Replica0110/Lyrico-Plugins) — 歌词插件服务支持
