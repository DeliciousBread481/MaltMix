# MaltMix

一款聚合 **哔哩哔哩 (Bilibili)** 与 **网易云音乐** 音源的 Android 音乐播放器。
基于 AndroidX Media3 (ExoPlayer) 播放引擎与 MVVM 架构，支持后台播放、多平台账号绑定与收藏夹同步。
![App Icon](app/src/main/res/mipmap-hdpi/ic_launcher.webp)

## 功能特性

- **多平台音源聚合**：同时接入 Bilibili 视频音频流与网易云音乐歌曲
- **账号绑定**：通过 WebView 登录 Bilibili / 网易云音乐账号，自动保存 Cookie 会话
- **收藏夹同步**：
  - 读取 Bilibili 收藏夹内容，支持多 P 视频选集播放
  - 读取网易云音乐歌单
  - 支持创建本地收藏文件夹，自由整理歌曲
- **播放队列管理**：查看当前队列、点击切换、移除歌曲，队列状态自动持久化
- **多种播放模式**：顺序播放 / 随机播放 / 单曲循环
- **后台播放**：基于前台 Service 的媒体通知，锁屏与后台持续播放
- **播放进度控制**：可拖动进度条、实时显示播放位置与时长
- **本地收藏夹排序**：拖拽调整本地文件夹内歌曲顺序
- **播放失败自动恢复**：播放地址过期（403）时自动重新拉取流地址
- **关于页面**：显示版本号，提供作者与 GitHub 仓库链接

## 使用步骤

### 1. 安装

- 从 Releases 页面下载最新 APK 并安装（最低支持 Android 5.0 / API 21）
- 或克隆仓库后用 Android Studio 构建：
```bash
git clone https://github.com/DeliciousBread481/MaltMix.git
cd MaltMix
./gradlew assembleDebug
```
### 2. 绑定账号（可选）

1. 打开侧边栏，进入「用户」页面
2. 点击「绑定 Bilibili 账号」，在弹出的 WebView 中完成登录
3. 点击「绑定网易云音乐账号」，登录后点击「我已完成登录」
4. 绑定成功后即可同步对应平台的收藏夹 / 歌单

### 3. 浏览收藏夹并播放

1. 进入「收藏」页面，可展开 Bilibili 收藏夹、网易云歌单或本地文件夹
2. 点击文件夹进入详情页，点击歌曲即可加入队列并播放
3. Bilibili 多 P 视频会弹出选集列表，选择要播放的分 P
4. 点击「播放全部」可将整个列表设为播放队列

### 4. 播放控制

1. 播放界面左右滑动可在「正在播放」与「播放队列」之间切换
2. 使用底部按钮控制 上一首 / 播放暂停 / 下一首 / 播放模式
3. 拖动进度条调整播放位置
4. 在队列页点击歌曲切换播放，点击移除按钮将其移出队列

## 技术栈

| 组件 | 说明 |
| --- | --- |
| AndroidX Media3 1.3.1 | ExoPlayer 播放引擎、MediaSession、前台播放服务 |
| Navigation Component | 单 Activity + Fragment 导航 |
| OkHttp 4.12 | 网络请求 |
| Gson | JSON 序列化（本地收藏持久化） |
| Glide | 封面图加载 |
| ViewBinding / LiveData / ViewModel | MVVM 架构 |

- `minSdk 21` / `targetSdk 34` / `compileSdk 36`
- Java 17

## 开发计划

- [ ] 优化风控（可能）导致的播放中断/失败
- [ ] 增加单独给视频调整音量配置的功能
- [ ] 增加歌词展示功能
- [ ] 增加应用设置/选项功能
- [ ] 增加分享功能
- [ ] 增加搜索功能

## 许可证

本项目基于 [Apache-2.0 license](https://github.com/DeliciousBread481/MaltMix?tab=Apache-2.0-1-ov-file#) 开源。