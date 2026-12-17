# 寻音
<picture>
  <source srcset="assets/Hyperify-Project-Logo-White.webp" media="(prefers-color-scheme: dark)">
  <img src="assets/Hyperify-Project-Logo.webp" alt="Hyperify Project" width="150">
</picture>

![Android](https://img.shields.io/badge/Android-13%2B-3DDC84?labelColor=555&logo=android) ![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-purple?labelColor=555&logo=kotlin) ![Miuix](https://img.shields.io/badge/Miuix-0.9.5--rc06-blue?labelColor=555) ![Media3](https://img.shields.io/badge/Media3-1.11.0-4F6BED?style=flat) ![OkHttp](https://img.shields.io/badge/OkHttp-3.14.9-brightgreen?labelColor=555)

如果您有幸看到了本项目，**希望您可以点一下⭐Star**，这是开发者更新的最大动力！

**[开发者手记](https://github.com/misaka10902/Megurine/tree/main/assets/note.md)**

## 项目简介
寻音是一款基于 Compose Miuix 和 AndroidX Media3 构建的 Android 多源在线音乐播放器，以 OkHttp3 作为网络连接框架，支持 MusicFree 在线音源、LISTEN.moe 在线电台、WebDAV 云端歌曲和本地歌曲的播放，界面设计和交互全面契合小米澎湃OS，为小米用户带来更一致的听歌体验。

**不知道这是不是您想象中的“小米音乐”呢？**

## 声明
- 本项目使用了 Miuix、AndroidX Media3 等基于 Apache-2.0 协议开源的组件，其余非基于 Apache-2.0 协议的源代码，依据上游项目 [MusicFree](https://github.com/maotoumao/MusicFree) 和 [Melox](https://github.com/Inefy-03/Melox) 的开源协议，以 AGPL-3.0 协议开源。
- 本软件为免费软件，如您在闲鱼等平台发现有商家兜售本项目，请立即向平台举报。
- 本项目唯一发布渠道为 GitHub，目前除酷安外无任何社交账号、群组等联系方式，请谨防上当受骗！
- 本项目不内置任何接口，导入第三方接口时，请遵循 MusicFree 的相关协议。

## 软件界面预览
### 主要页面
<table>  
  <tr>  
    <td><img src="./assets/1.png" width="200" alt="01"></td>  
    <td><img src="./assets/2.png" width="200" alt="02"></td>  
    <td><img src="./assets/3.png" width="200" alt="03"></td>  
    <td><img src="./assets/4.png" width="200" alt="04"></td>  
  </tr>  
  <tr>  
    <td><img src="./assets/5.png" width="200" alt="05"></td>  
    <td><img src="./assets/6.png" width="200" alt="06"></td>  
    <td><img src="./assets/7.png" width="200" alt="07"></td>  
    <td><img src="./assets/8.png" width="200" alt="08"></td>  
  </tr>  
  <tr>  
    <td><img src="./assets/9.png" width="200" alt="09"></td>  
    <td><img src="./assets/10.png" width="200" alt="10"></td>  
    <td><img src="./assets/11.png" width="200" alt="11"></td>  
    <td><img src="./assets/12.png" width="200" alt="12"></td>  
  </tr>  
  <tr>  
    <td><img src="./assets/13.png" width="200" alt="13"></td>  
    <td><img src="./assets/14.png" width="200" alt="14"></td>  
    <td><img src="./assets/15.png" width="200" alt="15"></td>  
    <td><img src="./assets/16.png" width="200" alt="16"></td>  
  </tr>  
</table>

### 播放页与歌词
<table>  
  <tr>  
    <td><img src="./assets/17.png" width="200" alt="01"></td>  
    <td><img src="./assets/18.png" width="200" alt="02"></td>  
    <td><img src="./assets/19.png" width="200" alt="03"></td>  
    <td><img src="./assets/20.png" width="200" alt="04"></td>  
  </tr>  
  <tr>  
    <td><img src="./assets/21.png" width="200" alt="05"></td>  
    <td><img src="./assets/22.png" width="200" alt="06"></td>  
    <td><img src="./assets/23.png" width="200" alt="07"></td>  
    <td><img src="./assets/24.png" width="200" alt="08"></td>  
  </tr>  
</table>

<table>  
  <tr>  
    <td><img src="./assets/25.jpg" width="400" alt="09"></td>  
    <td><img src="./assets/26.jpg" width="400" alt="10"></td>  
  </tr>  
</table>

### 大屏界面

<table>  
  <tr>  
    <td><img src="./assets/27.png" width="400" alt="01"></td>  
    <td><img src="./assets/28.png" width="400" alt="02"></td> 
  </tr> 
  <tr>  
    <td><img src="./assets/29.png" width="400" alt="03"></td>  
    <td><img src="./assets/30.png" width="400" alt="04"></td>  
  </tr>   
</table>

## 特性
**这是一个力争在基础体验、体积占用、功能特性、美学设计等各方面达到完美平衡的音乐软件**

### MusicFree 在线音源
- **MusicFree + 官方元数据源混合引擎**：MusicFree 承担音源搜索、歌单数据、播放与下载功能，平台API用于访问歌手/专辑/歌单信息，以及生成分享外链
- **MusicFree 自定义音源**：基于轻量化 WebView 方案接入在线音源，支持通过链接导入 MusicFree 音源，在设置拖拽音源卡片可为音源优先级进行排序，搜索时支持切换不同音源
- **歌单搜索与推荐**：首页显示来自 MusicFree 音源的推荐歌单，可快捷搜索歌单并添加到本地
- **官方元数据源**：接入QQ/网易/酷狗/酷我/咪咕的官方数据源，通过与音源ID握手精确匹配歌手/专辑/高质量封面等信息
- **基于 MusicFree API 的歌单导入**：支持通过 MusicFree 音源插件的相关API导入主流音乐软件的歌单，自动匹配对应音源的信息
- **智能换源**：支持切换音源，为歌曲在不同音源下尽量匹配和元数据相符的音源，切换音源时播放的音频基本保持一致
- **猜你想听**：首页推荐算法，可根据历史播放推荐相关歌曲
- 支持历史记录、歌曲收藏、歌手收藏、歌单偏好设置等功能

*本应用不支持导入 LX Music 音源，请仔细甄别音源类型。

**如果您的 MusicFree 音源在其他应用生效而在本应用内解析失败，请在 issue 反馈。

### LISTEN.moe 在线电台
- 接入在线音乐电台 [LISTEN.moe](https://listen.moe/)，实时在线收听ACG/JPOP/KPOP等日韩流行歌曲
- 可获取 MusicFree 音源同名歌曲，切换到在线音源播放

### 本地与云端曲库
- 扫描 MediaStore 曲库并管理、播放本地歌曲
- 可连接 WebDAV 服务器播放云端储存的歌曲

### 美学设计与基础体验
- 基于 Compose Miuix，严格遵循 Miuix 规范打造整体界面与控件，实现和小米澎湃OS几乎一致的视觉和操控体验
- 极致轻巧，在各方面占用极小的基础上实现较为齐全的功能
- 优化壁纸模糊、播放界面展开等重载场景下的性能，操控体验流畅丝滑
- 接入公平运行内存机制，防止后台碎片化，占用资源更合理
- 处处可见、称心如意、简单而不失优雅的细节动效
- 多样化的自定义功能：深浅色切换、更换壁纸、内置5款主题色，也可选择动态取色
- 支持对播放界面进行个性化定制：沉浸封面模式、多种背景风格、标题与歌词位置自定义、隐藏控件、歌词字体与字重自定义
- 基于 Miuix-Glass 的控件，深度适配多款屏幕布局、多种播放界面布局

### 特色功能
- **小米超级岛拖拽分享**：接入澎湃OS开放能力，依托网易云歌曲匹配算法，生成分享外链，拖拽分享在线歌曲
- **Lyrico 歌词适配**：接入 [Lyrico 插件](https://github.com/Replica0110/Lyrico-Plugins)，手动匹配合适的歌词
- 与澎湃OS视觉一致的辉光进度条效果
- 设备连接切换
- 自动去除歌词中的空行
- 封面旋转
- 播放栏双栏歌词，一行歌词，一行翻译
- 系统媒体控制器图标自定义
- 逐字歌词适配
- 内置均衡器

### 外部应用接入
- 支持跳转到 [Melox](https://github.com/Inefy-03/Melox)、[Halycon](https://github.com/Kifranei/Halcyon/)、[椒盐音乐](https://saltplayer.com/)播放本地歌曲
- 支持跳转到 [Lyrico](https://github.com/Replica0110/Lyrico)、音乐标签、[椒盐音频分析](https://github.com/Moriafly/SaltAudioAnalyzerSource)、[音签 MusicTagger](https://github.com/Kastorice/MusicTagger) 修改本地歌曲的元数据
- 支持跳转到 [Flowmix](https://docs.flowmix.ykload.com/) 调节均衡器

**如果您想让开发者在应用内接入您的应用，欢迎提 issue 或 PR**

## TODO
- **音乐锁屏适配**<br>待小米官方支持该功能后适配

## NOT TODO
- **接入洛雪（LX Music）音源**：[洛雪音乐](https://github.com/lyswhut/lx-music-mobile)开发者有言道：“为了提高使用门槛，本软件内的默认设置、UI 操作不以新手友好为目标”。换言之，私以为洛雪音乐开发者并不愿意看到有应用以降低洛雪音乐的使用门槛为目的而开发，如果本项目适配洛雪音源，就是在和开发者的意志背道而驰；此外，洛雪音源目前只支持搜索歌曲，在可玩性上不如 MusicFree。基于上述原因，本应用目前仅支持 MusicFree 音源，不考虑接入洛雪音源，基于目前互联网环境之现状，此决定也能**从根本上过滤某些负面影响**。
- **账号登录功能**：开发者无此需求，基于此功能可实现的一些进阶功能恐无法实现，在此致歉。
- **液态玻璃适配**：开发者当下不喜欢任何液态玻璃UI，且液态玻璃会带来大量性能负担，为应用带来一系列优化问题。
- **更全面的本地歌曲支持**：虽然本项目是基于“用本地音乐的思维做在线音乐”的理念开发的，也对本地歌曲进行了部分支持，但本项目并无意与市面上更多专业的本地音乐播放器进行竞争，并且支持高解析度音频、元数据编辑等功能会带来大量的冗余，这与本项目轻量化的目标冲突。本应用提供了多款专业的本地音乐播放器供您跳转，欢迎使用。
- **舞台歌词**：本项目谢绝此类 issue，一经发现直接归档，不做回复。

## 运行要求
- 基于 `miuix-glass` 的运行要求以及安卓生态现状，本应用支持 Android 13（API 33）或更高版本的设备运行，在此向较低版本设备用户致歉
- 首次运行需授予通知和“音乐和音频”读取权限
- 本应用不保证在非小米澎湃OS设备上的运行效果，但理论上在其他安卓系统上的体验也较为完善（曾进行定向测试，效果较好）
- 当前 APK 仅提供 `arm64-v8a`

## 与澎湃OS的深度融合
本项目可通过修改部分文件的手段“替代”小米音乐，替换成功后，你将获得一些基于白名单的特性适配：

- 支持流转到平板、电脑等设备，在电脑端可使用大屏布局（这也是开发者在电脑上调试该项目所依靠的原理）
- 小米超级岛支持下拉展开小窗/上滑小窗恢复岛形态
- 超级小爱输入法适配圆角界面
- 后台优化策略
- Xiaomi Pro 系列（17之后）在背屏可控制歌曲播放
- Xiaomi Flip 设备可在外屏使用本应用

但同时，由于一些限制与不完善之处，应用的刷新率将被锁定（可通过修改系统设置恢复），小爱播放音乐、视频工具箱 - 听歌识曲等功能也无法实现，正在探索中。

由于安全问题，本项目不公开修改方法，**感兴趣的可以询问大模型**。

## 自行构建
```bash
# Release
./gradlew :app:assembleRelease

# Debug
./gradlew :app:assembleDebug
```

产物路径：

```
app/build/outputs/apk/release/app-release.apk
```

## 下载与安装
[GitHub Releases](https://github.com/misaka10902/Megurine/releases)

## 致谢
### 本项目
- [MusicFree](https://github.com/maotoumao/MusicFree) - 音源服务提供
- [LISTEN.moe](https://listen.moe/) - 电台模式服务提供
- [Melox](https://github.com/Inefy-03/Melox) - 播放界面、首页卡片、歌曲列表、高精度输出、沉浸封面、横屏界面适配等 UI/UX 设计方案参考
- [Halycon](https://github.com/Kifranei/Halcyon/) - 辉光进度条、专辑页、超级岛歌词等 UI/UX 设计方案参考
- [Lyrico](https://github.com/Replica0110/Lyrico-Plugins) - 歌词插件服务支持
- [山水有清音](https://github.com/gxslcl/Sonance) - 高级音效方案提供
- [bdFun](https://github.com/QxTeak/bdFun) - 专辑库设计参考

### 历史版本
- [GD Studio](https://music.gdstudio.org/) - 音源服务提供（本项目初期基于 GD Studio API 获取在线歌曲，欢迎前往B站关注 [GD Studio](https://space.bilibili.com/13715770)）
- [Otter Music](https://github.com/DJChanahCJD/otter-music) - API接入思路提供
- [LyricProvider](https://github.com/tomakino/LyricProvider) - 歌词优化方案参考
- [Nexio Scheduler](https://github.com/HaoZai000/NexioSchedule) - 项目构建早期界面设计参考

本项目由 WorkBuddy 协助开发，代码多有错漏之处，敬请见谅。

## 关于 Hyperify Project
Hyperify Project 致力于为小米澎湃OS内不符合设计规范的部分第一方系统应用开发“替代品”，依托 Miuix 构建并适配与小米澎湃OS设计一致的界面与交互，让小米澎湃OS的界面更加统一；同时，积极适配小米澎湃OS开放的系统能力，让小米用户获得更便捷的体验。

有关 Hyperify Project 的更多信息，请静待后续更新。

作为 Hyperify Project 的首个项目，本项目将投入更多精力维护，欢迎通过 [Issues](https://github.com/misaka10902/Megurine/issues) 反馈问题或提交 [Pull Request](https://github.com/misaka10902/Megurine/pulls)。
