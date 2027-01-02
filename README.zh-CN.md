# 沉浸播放 6.7.133

[English](README.md) · **简体中文**

沉浸播放是面向 LeviLauncher / Minecraft Bedrock Android arm64 的原生音乐播放模组。UI 为原生 Android View（「夜航电台」风格，不使用 HTML / WebView），C++ 宿主、Java 后端与 UI 源码全部随仓库提供，安装包零运行时下载。

> 💬 **官方 QQ 交流群：534396761** —— 欢迎加群一起聊音乐、反馈问题、交流使用心得与获取最新动态！
> 📺 功能演示视频：[点击观看](https://www.bilibili.com/video/BV1CtUJzvEBh/)
> 反馈 Bug / 功能建议：欢迎加 QQ 群讨论反馈，或通过 [GitHub Issues](https://github.com/immersive-music/immersive-music/issues/new/choose) 提交。

> **验证状态（请先读这一段）**
> - 维护者已在真机（`Minecraft_1.26.71.1`）确认 **6.7.57 正式版**以下核心项目可用：
>   - **Spotify / YouTube Music 正常播放**：VISIONOS 取流端点保持原实现 `www.youtube.com`、整首 `Range: bytes=0-` 下载（撤回 6.7.55 改成 `music.youtube.com` 导致全量 403 的改动）。
>   - **播放失败自动下一首**：取流、下载或解码失败不再退回上一首，而是自动切到下一首（连续失败最多跳完一整轮队列即停，防死循环）。
>   - **切歌信息同步带全**：切歌立即停掉上一首声音，歌名、歌手、封面、歌词、音源标签随音频一起切换，不再出现「只换音频不换名字封面」或新旧歌重叠。
>   - **3D 世界歌词断横条 / 发虚修复（6.7.57）**：修复 3D 歌词频繁变成断断续续横条或半透明重影的问题（维护者已确认「可以了」）。
> - 6.7.53 已验证并在本版原样保留：封面加载修复、面板显隐门控、今日歌单累积/续接/定位、撤回列表视口裁剪后全部歌源列表正常显示、6.7.48 Spotify 严格选曲匹配。
> - **【部分实机确认】各源「收藏位置」与爱心回读**：酷狗自选歌单（`listid=3`）和 Spotify 自选歌单写入+回读已在日志确认；QQ、网易云、酷狗其他普通歌单及 YouTube Music 自建歌单作为自选收藏位置的端到端写入尚未获维护者明确实测反馈。
> - Spotify / YouTube Music 及酷狗等第三方接口可能随官方策略变化，详见文末「已知限制与未验证项」。

---

## 音频源

| 索引 | 源 | 登录方式 | 备注 |
|---|---|---|---|
| 0 | 酷狗概念版 | 扫码 / 网页登录 | 含 4 档私人 FM（红心 / 探索 / 小众 / 电台） |
| 1 | 酷狗音乐 | 扫码登录 | 推荐页：每日推荐 / 猜你喜欢 / 热歌榜 |
| 2 | 网易云音乐 | 网页登录 | 推荐页：每日推荐 / 猜你喜欢 / 热歌榜 |
| 3 | 本地音乐 | 无需登录 | `/Music`、`/Download` + 自选 SAF 目录 |
| 4 | QQ 音乐 | 网页登录 | 推荐页：每日推荐 / 猜你喜欢 / 热歌榜 |
| 5 | Spotify | 内置 WebView（Google 账号） | 搜索 / 推荐 / 收藏 / 播放（含 pathfinder GraphQL） |
| 6 | YouTube Music | 内置 WebView（Google 账号） | 搜索 / 推荐 / 收藏 / 播放（VISIONOS 客户端免 PO token） |

- 账号管理：登录 / 重新登录 / 退出 / 刷新资料；酷狗概念版每日签到（24h VIP）；Cookie 有效期仅有证据时显示，否则显示「到期时间：未提供」。
- 账号备份：导入 / 导出明文 JSON（逐源预览、勾选、覆盖；仅导出已登录且通过校验的字段）；诊断日志打包 zip（已知凭据串替换为 ***，但仍可能含接口响应片段，请勿公开传播）。
- 切源不断播：只切换浏览的音乐库，当前播放队列与播放器保持不动。

## 推荐页与「今日歌单」（6.7.x 重点）

- 推荐页固定子页签：
  - 酷狗概念版：**红心 / 探索 / 小众 / 电台**（4 档私人 FM）
  - 其他在线源：**每日推荐 / 猜你喜欢 / 热歌榜**
- 分栏左侧「**更多**」按钮：展开列出当前源的推荐歌单（含简介副标题）；选中的歌单会**提到顶部页签最前并置顶**；每个源同时只保留 1 个置顶歌单（选新顶旧）；**点任一固定档（红心/探索/小众/电台 或 每日推荐/猜你喜欢/热歌榜）→ 置顶页签立即关闭**；跨天整份刷新时也会清掉置顶。
- **今日歌单累积（按「源 + 页签身份」独立保存）**：
  - 当天内每次刷新（切页签 / 切源 / 重新进入 / 底部自动续接）拉到的新歌，按 locator 去重后**接在已有列表后面**，并立即写入本地 `todaylist_<源>_<身份键>.txt`（含封面 URL）。
  - 关闭游戏重新进：**停在退出时的音源、主页面和子页签**，不自动切换；正在播放的歌如果就在当前今日歌单里，会高亮并自动滚到可视区。
  - 加载失败**不会清空**本地已存的今日歌单；只有未命中本地歌单时才显示加载骨架。
  - 本地歌单不会被后台推荐请求覆盖（在搜索 / 收藏 / 我的页时，后台返回只写缓存不冲屏幕）。
- **自动续接**：推荐列表播完（顺序 / 列表循环）时自动拉取下一批推荐（「猜你喜欢」兜底）追加到播放队列尾部并继续播放；**续接出来的新歌同样写入今日歌单缓存**，保证播放队列和页面歌单一致、重启后能找到并定位。
- **跨天整份刷新**：跨天后清空当天缓存与置顶，重新拉取新一天的整份推荐歌单；来自推荐列表的播放队列跨天作废（非推荐来源如搜索 / 手动歌单 / 本地不按日期作废）。

## 播放与队列

- 播放模式：顺序播放 / 随机播放 / 单曲循环 / 列表循环。
- 切歌同步（6.7.56/6.7.57）：切歌立即停掉并释放上一台 `MediaPlayer`，歌名 / 歌手 / 封面 / 歌词 / 音源标签通过 `syncNowTrackUi()` 一起切换（按 `sPlaySrc + sPlayId` 在 `P`/`DP` 中定位，不再只按 `sIndex` 取行，避免换列表后信息与音频错位）；过期任务的 `onPrepared`（`seq != sPlaySeq`）直接释放对应播放器。
- 播放失败自动下一首（`failPlayNext`）：取地址失败、下载失败、`MediaPlayer` `onError` 或 prepare 抛异常时释放坏播放器并调用 `next(true)`（临时绕过单曲循环防止卡死在这一首）。连续自动失败最多跳完当前列表一整轮（`sFailStreak`），超限即停止自动切歌并弹提示。用户手动点歌、手动「下一首」或任意一次播放成功都会清零 `sFailStreak`。
- 流下载安全（6.7.54/6.7.56）：同一缓存键下载加锁串行（`sStreamDlLocks`），写入唯一 `.<nanoTime>.part` 再原子改名（前台与预缓存不共用 `.part`）；`sYtUrlMeta` 按直链 URL 绑定 UA 与是否整首下，避免并发 `ytStream` 互相覆盖全局头；预缓存加单轮互斥 `sPrecacheRunning`。
- 播放队列持久化（`queue.txt`，Q3 格式，兼容 Q1/Q2）：记录来源、当前曲目与进度，重启游戏恢复并续播到上次位置。
- 播放列表滑层：展示当前队列并高亮正在播放的曲目；命名队列支持创建 / 重命名 / 删除 / 加歌等。
- 上一首 / 下一首：播放超过 3 秒时「上一首」回本曲开头，3 秒内跳到上一曲。
- 本地音乐：异步扫描（`/Music`、`/Download` 与自选 SAF 目录）、存储权限申请、ID3v2 标签（标题 / 歌手 / 歌词）读取、本地目录管理页（查看 / 添加 / 移除）。
- 预缓存下一首（0–10 首，默认 2，0 即关闭）；离开世界继续播放 / 进入世界自动播放。
- 封面：内存缓存 + 本地封面文件缓存（`covers/`，MD5 命名）；封面 URL 缺失时回查歌曲详情；可关开关（设置 → 播放 → 「显示歌曲封面」，关闭后封面位显示首字母）。

## 歌词

- 2D 歌词页：整段 / 逐字歌词、翻译、罗马音开关；纯文本歌词与无时间戳歌词的处理；LRC 解析容错。
- 3D 世界歌词：在世界内渲染（逐像素覆盖率几何 + 发光 / 穿墙 / 跟随 / 地面 / 弹出与消失动效预设）；字体支持内置「霞鹜文楷」/ 系统字体 / 导入字体；分辨率自适应；可选 3D 歌词方案。 **6.7.57**：字形的像素横条四边形恒完整提交（`stride = 1`），不再因超过 `kQuadBudget` 预算而按条数隔条丢弃横笔画，修复 3D 歌词间歇变成断横条/虚影。
- 歌词优先级（酷狗 / QQ / 网易云等原生源不变）：网易云逐字（yrc 转增强格式）→ 逐行 LRC → lrclib；**Spotify（源 5）与 YouTube Music（源 6）在 6.7.48 改为先走 `lrclibSearchLyric`（LRCLIB `/api/search` 筛选，同步歌词优先，但也会返回 `plainLyrics` 纯文本），再 `neLyricMatched`（网易云筛选），最后退 `ytLyric` 纯文本（Spotify 用匹配到的同一个 YouTube `m.vid` 查，纯文本不带机翻）**。参考时长过滤只在源 5（Spotify）传入，源 6（YT）传 0 即不按时长卡。纯文本只做整段显示（主歌词页不高亮、不自动滚动、不显示 3D 歌词），不再均分时间轴冒充逐句。
- 平台翻译 / 罗马音独立开关，2D 歌词页随可见副行动态计算行高。

## 界面、面板与悬浮歌词

- 原生 Android View UI（LegacyLayout / ComponentFactory / Canvas 自绘），支持大面板、中面板、小面板、胶囊（Circle）及「极简小面板」等形态；切歌提示胶囊条（CircleNotify）。
- 面板可拖动、位置记忆、贴边、透明度、面板配色（Monet / 手动 / 预设）、主题取色、字体大小与字体选择。
- 左栏主页面：**搜索 / 发现 / 收藏 / 我的**；退出时停留的主页面、音源与推荐子页签会在下次进入时恢复（不因正在播放的曲目自动切源/切页）。
- 界面门控（6.7.40）：同时开启「离开世界继续播放」与「打开容器 / 暂停页隐藏面板」时，**仅 Esc 暂停页不隐藏**，容器 / 聊天 / 设置等界面正常隐藏。
- 悬浮歌词：可拖动、字号 16–40sp、字体（默认 / 衬线 / 等宽 / 导入）、翻译 / 罗马音、位置与透明度设置。
- 中文 / 英文双语界面（设置 → 界面 → 语言）。
- 设置页按分组：界面与面板 / 播放 / 发现 / 3D 歌词 / 悬浮歌词 / 歌词 / 透明度 / 本地目录 / 账号管理等；所有新增开关均已归入对应分组并补齐中英文词条。

## 收藏与收藏位置（6.7.48 更新）

- 账号真实写入 + 回读确认（HTTP 2xx 不等于业务成功；乐观显示后若回读未确认到则收回爱心，绝不伪造成功）：
  - 酷狗概念版 / 酷狗音乐：数字 `listid` 歌单写入与分页曲目查询（`kgNumericListId` 把 `collection_...` gid 转成数字 `listid`）。
  - 网易云音乐：默认「我喜欢的音乐」或自选自建歌单统一走 `playlist/manipulate/tracks`（`op=add/del`，带 `__csrf`），回读查同一 `pid`。
  - QQ 音乐：默认「我喜欢」（`dirId=201, tid=0`）用 `IsSongFanByMid` 快查；自选自建歌单走 `music.musicasset.PlaylistDetailWrite`（`AddSonglist`/`DelSonglist`，`dirId`+`tid`+`bFmtUtf8:true`，失败再退旧签名通道），回读查目标歌单曲目集合。
  - Spotify：默认喜欢位置（`collection`）走 pathfinder `addToLibrary`/`removeFromLibrary`；自选歌单走 `addToPlaylist`/`removeFromPlaylist`。
  - YouTube Music：默认喜欢（`VLLM`）走 `like/like`、`like/removelike`；自选可编辑自建歌单走 `browse/edit_playlist`（`ACTION_ADD_VIDEO` / 先查 `setVideoId` 再 `ACTION_REMOVE_VIDEO`），仅列出卡片带 `playlistEditorEndpoint` 的可写歌单。
- 收藏位置候选规则：每次点开实时拉取该源**有写权限的自建歌单**（过滤订阅/他人歌单、过滤默认项防重复），**第 0 项唯一为默认喜欢**（QQ `201`、Spotify `collection`、YT `VLLM`、网易云/酷狗各自真实默认 `listid/pid`，名称与服务端真实名称对齐，如 YouTube 显示服务端真实名「赞过的音乐」）。
- 换收藏位置**纯本地立即生效并持久化**（prefs 键 `ui_favtarget_<src>`），**只能成功、绝不自动回退**：写歌失败只收回乐观爱心并提示，绝不篡改用户已选的位置。
- 爱心规则 A：行内爱心、单曲查询、批量 `refreshFavSet`、写入与回读全部对齐**同一个目标收藏位置歌单**；切换位置立即清空旧位置的爱心缓存与 120s 本地保护标记，并单独回查当前播放曲在新歌单里的状态。
- 「收藏」（我的页 `tab==3`）歌单列表只显示用户真实收藏/自建的歌单，不再混入推荐歌单。

## 手柄（【未实机验证】）

支持 Android 标准 `KeyEvent` / `MotionEvent`，不区分 XInput、DualShock / DualSense 与通用蓝牙手柄：

| 输入 | 操作 |
|---|---|
| 方向键 / 左摇杆 | 移动当前列表选择 |
| A / 中键 | 确认 / 打开目录 / 播放 |
| B / Back | 返回 / 关闭当前层 |
| X / Y | 上一首 / 下一首 |
| L1 / R1 | 切换音源 |
| L2 / R2 | 音量减 / 加 |
| Start | 播放 / 暂停 |
| Select | 打开播放列表 |
| Mode / R3 | 切换推荐子页签 |
| 右摇杆左右 | 快退 / 快进 5 秒 |
| 右摇杆上下 | 调整音量 |
| 左摇杆阈值 | 进入 `0.58`，释放 `0.32`，重复间隔 `120ms` |

手柄焦点为 UI 状态选择，不抢 Android View 焦点；触屏、键盘、系统返回与搜索输入框不走手柄路径。

## 账号与数据

数据目录（6.7.41 起由启动器传入的模组目录决定）：

`/storage/emulated/0/Android/media/org.levimc.launcher/minecraft/<版本目录>/mods/<模组目录>/data/`

- 账号与配置为本地明文存储（不上传）。
- 今日歌单缓存：`todaylist_<源>_<身份键>.txt`（身份键 `t0..t3` 或 `pin<md5前8>`；L3 格式，含封面 URL；跨天读取时按日期作废）。
- 播放队列：`queue.txt`（Q3 格式，含来源页签身份键 `sPlayRecKey` / 置顶 id）。
- 日志：`data/` 下有 `fav.log`、`world_mesh.log`、`world_mesh2.log`；模组目录下有 `sp_login.log`（另有 `ui_action.log`，当前代码写在 `/storage/emulated/0/Download/ui_action.log`）；封面缓存图片在 `covers/`。
- 诊断日志导出：入口「我的 → 账号管理 → 导出诊断日志 zip」，经系统文件选择器保存为 `沉浸播放-日志.zip`（打包存在的 `fav.log`、`world_mesh.log`、`world_mesh2.log`、`sp_login.log`、`ui_action.log`，单个文件最多读取 4,000,000 字节，另含 `README.txt`）；已知凭据串会替换为 `***`，但仍可能包含接口响应片段，请勿公开传播。
- 账号导出：只导出已登录且通过校验的字段（含明文凭据，注意保管）。

## 构建与打包

依赖：JDK 17、Android SDK `android.jar`、R8/D8（`d8.jar`）、Android NDK sysroot（仅在需要重编 C++ 时）、Python 3（`gen_icon_paths.py`）。

```sh
# 环境变量示例
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export D8_JAR=/path/to/android-sdk/build-tools/36.0.0/lib/d8.jar
export ANDROID_JAR=/path/to/android-sdk/platforms/android-36/android.jar
export SYSROOT=/path/to/ndk/sysroot      # 仅重编 C++ 时需要（也支持 NDK_SYSROOT）

sh tools/build_ui_dex.sh   # 编译 ui_shell/java -> assets/ui.dex + deps/ui-classes.jar
sh build.sh                # 全量：UI + Java 后端 + C++ libmusicmod.so -> dist/
sh package.sh              # 打包 -> dist/沉浸播放-<version>.levipack
```

- 版本号需同步三处：`package.sh` 的 `VERSION=`、`mod/manifest.json` 的 `version`、`Backend.java` 的 `SELFTEST <ver> start`。
- 本机若没有可用的 arm64 NDK sysroot，可只重编 Java UI/后端并复用已有的 `dist/libmusicmod.so`（C++ 未改动时）。
- 安装包：`dist/沉浸播放-<version>.levipack`（含 `manifest.json`、`icon.png`、`config/`、`fonts/`、`classes.dex`、`ui.dex`、`libmusicmod.so`）。

## 目录结构

```text
src/host.cpp, JavaBridge.*             C++ 宿主：加载 dex、JNI 回调、Activity 探测
src/WorldMesh.cpp/.hpp                 3D 世界歌词渲染与版本签名
src/FontPick.cpp/.hpp                  3D 字体选择/回退
src/java/com/immersive/rewrite/
  Backend.java                         后端：音源/推荐/今日歌单/播放/歌词/收藏/账号
  MusicHttp.java                       网络公共实现
  AccountStore.java                    账号凭据存取
  World.java                           3D native 桥
src/java/org/json/                     org.json 编译桩（运行期由 Android 提供）
ui_shell/java/com/immersive/music/ui/  原生 UI 源码（UiShell/LegacyLayout/ComponentFactory 等）
ui_shell/stubs/                        Material 编译桩
mod/manifest.json, mod/icon.png, mod/config/, mod/fonts/   模组元数据与内置字体
assets/ui.dex, deps/ui-classes.jar     由 ui_shell/java 生成的 UI dex / class（构建时刷新）
deps/                                  fmt、preloader 头文件、androidx-webkit.jar
tools/build_ui_dex.sh                  编译 UI 源码 -> assets/ui.dex + deps/ui-classes.jar
tools/gen_icon_paths.py                由 icons 源生成 IconPaths.java
docs/PUBLIC-ARCHITECTURE.md            公开架构说明
build.sh, package.sh                   构建与打包脚本
```

## 6.7.x 主要更新（相对 6.6.4）

- 6.7.0–6.7.10：推荐页签横向滑动；各源补「推荐歌单」页签；歌单上限拉高（Spotify 2000 / 网易云 1000 / QQ 1000 / 酷狗 3000 / YouTube 2000）；收藏位置修复与自检输出；播放模式图标对调与恢复列表循环。
- 6.7.11–6.7.26：酷狗概念版 4 档私人 FM 接入（红心 / 探索 / 小众 / 电台）；全歌源加「更多」按钮；置顶歌单（每源仅 1 个，选新顶旧、点固定档关闭）；「更多」展开/收起滚动位置记忆。
- 6.7.27–6.7.36：Spotify home 修复、酷狗收藏歌单打开修复、「更多」滚动位置、3D 歌词字糊修复、账号 JSON 导入导出 + 诊断日志打包、封面内存缓存 `CoverArt`、本地目录管理页、手柄支持。
- 6.7.37–6.7.38：置顶歌单页签跑马灯自绘修复；修复置顶/红心缓存串歌（`recTabKey` 身份键）；修复所有源不加载封面；新增「显示歌曲封面」开关。
- **6.7.39**：封面修复（本地封面缓存优先 + 酷狗/QQ 封面回查兜底 + 原子写文件 + `todaylist` 升 L3 存封面 URL）；补上 `libmusicmod.so` 部署拷贝。
- **6.7.40**：界面门控修正——同时开启「离开世界继续播放」与「打开容器/暂停页隐藏面板」时，只有 Esc 暂停页不隐藏，容器 UI 等仍正常隐藏。
- **6.7.41**：今日歌单累积落盘重构（每源每页签独立内存主表 + 去重追加 + 原子写盘）；底部自动续接的新歌同步写入今日歌单；`queue.txt` 升 Q3 记录页签身份键，所有推荐队列跨天统一作废；修复重挂 UI 重跑初始化冲掉播放队列；修复后台推荐请求覆盖搜索/收藏页；恢复每 60 秒跨天整份刷新；恢复退出时的主页面/音源/子页签；正在播的歌在今日歌单里时进游戏自动高亮并滚到可见；修复「更多」错用酷狗歌单的问题。
- **6.7.42–6.7.48**：收藏位置纯本地持久化（写歌失败不篡改所选位置）、爱心规则 A 对齐目标歌单、Spotify→YouTube 严格匹配与封面保护、撤回 YouTube 分段下载恢复单次 `Range: bytes=0-`。
- **6.7.54–6.7.56（中间测试版）**：按直链绑定 UA 元数据、串行 `.part` 下载、预缓存单轮互斥、跨语言误中翻唱拦截、禁止 `ytimg` 缩略图覆盖 Spotify 官方封面；6.7.55 的下载层实验（VISIONOS 改用 `music.youtube.com` 端点、`TOO_BIG` 改 `IOException` 重试）导致 HTTP 403，已在 6.7.56 **全部回滚**；6.7.55 的「失败退回上一首」在 6.7.56 改为 `failPlayNext`「失败自动下一首」。
- **6.7.57**：去掉 `WorldMesh.cpp` 四边形预算抽条（`stride` 恒为 1），修复 3D 歌词间歇断横条/虚影；`SELFTEST` 日志版本号同步为 6.7.57。

## 版本变更对照：正式版 v6.7.53 → v6.7.57（供团队同步）

> 范围说明：本节**只对比 GitHub 上一个正式发行版 `v6.7.53` 与本次正式版 `6.7.57` 的最终净差异**，不把中间测试迭代版 6.7.54、6.7.55、6.7.56 拆开累计。中间加过又撤回的实验项在「删除 / 回滚」一节说明（相对 v6.7.53 净差异为 0）。

### 文件改动清单
- **相对 `v6.7.53` 有改动的源码/配置文件共 4 个：**
  - `src/java/com/immersive/rewrite/Backend.java`
  - `src/WorldMesh.cpp`
  - `mod/manifest.json`（`"version": "6.7.57"`）
  - `package.sh`（`VERSION=6.7.57`）
  - `Backend.selfTest()` 日志版本字符串已同步：`"SELFTEST 6.7.57 start"`。
- **相对 `v6.7.53` 未改动的部分：**
  - `ui_shell/` 下全部 UI 源码与 `assets/ui.dex`（409,676 B，md5 `11d70c41bde362dff6e73943b5c00612`）完全未动，`ComponentFactory.java` 列表绘制与 `pushList` 机制零改动。
  - `deps/ui-classes.jar` 内部 `.class` 条目内容完全一致（本地仅 zip 时间戳差异，仓库保留原文件）。
  - `src/FontPick.cpp`、`src/JavaBridge.cpp`、`src/host.cpp`、`build.sh`、`MusicHttp.java`、`AccountStore.java`、`World.java` 均未改动。
- **`.levipack` 内的最新编译产物**（`dist/` 已被 gitignore）：
  - `libmusicmod.so`：629,536 B，md5 `e9efd3ce44d10b9e953c3267dbefb066`（NDK r27c clang 18 + libc++_static 19 交叉编译）。
  - `classes.dex`：443,896 B，md5 `1423b7072fe7ff08be8807950c967bf8`。
  - `mod/manifest.json`：954 B，md5 `bdd3bb9e622fdb681920eae01a10ec11`。
  - `沉浸播放-6.7.57.levipack`：13,573,073 B，md5 `3b080a55ef45dbf4a868a5f41d17cca4`，sha256 `2e87b1985da7c1fef704767f79e066c3b99a56ba30296a747bb902f5b6120fb1`。

### 1. 新增了什么

1. **播放失败自动下一首 `failPlayNext(int seq, String why)`**：替代原来只弹 toast 或回退上一首的行为。在主线程校验 `seq == sPlaySeq && !sRollbackGuard`，递增 `sPlaySeq` 作废当前失败任务的后续回调，释放失败 `sPlayer` 与暂存播放器，`sFailStreak++` 后调用 `next(true)`（单曲循环 `sPlayMode==2` 在跳转期间临时切为 0，避免单曲坏歌卡死）。若 `T` 为空或 `sFailStreak > max(1, T.size())`，清零并停止自动切歌，toast「多首播放失败，已停止自动切歌」，防止整表死循环。写 `fav.log`（`playFailNext`），确实切到下一首时弹「这首歌播放失败，已自动下一首」。
2. **按直链 URL 绑定取流元数据 `sYtUrlMeta`**：记录 `URL -> "<fullOk>|<ua>"`，`ytHttpBytesOnce` 按该 URL 自身的客户端 UA 与整首/1MB 标记发送 `User-Agent` 和 `Range`，不再在并发前台与预缓存 `ytStream` 时互相覆盖全局 `sLastYtUa`/`sLastYtPotUsed`。
3. **同缓存键下载串行锁 `sStreamDlLocks` 与独立临时文件**：相同缓存键的并发下载串行执行，进锁后二次检查已有 `.m4a`，写入 `.<nanoTime>.part` 校验长度后原子 `renameTo`，`finally` 清理临时文件，杜绝前台与预缓存同时写同一个 `.part` 导致文件损坏。
4. **预缓存单轮互斥 `sPrecacheRunning`**：上一轮预缓存还没结束时不再叠加新线程，避免连点切歌并发下载挤占带宽/触发限流。
5. **当前播放曲名/歌手状态与统一刷新（`sNowTitle`/`sNowArtist`、`locateTitleOf`/`locateArtistOf`、`syncNowTrackUi()`）**：`applyState()` 改为使用与正在播放音频对应的 `sNowTitle`/`sNowArtist`（在 `P` 与 `DP` 中按 `id` 或 `"x"+src+":"+id` 匹配，找不到再回退），不再盲目按 `T[sIndex]`/`A[sIndex]` 取。
6. **`visitorData` 网页兜底提取**：当音乐搜索响应未返回 `visitorData` 时，从 YouTube 嵌入页 HTML 中提取 `"VISITOR_DATA"`，保证 VISIONOS 直链请求携带有效访客参数。
7. **Spotify→YouTube 歌手不一致硬拦截**：`spPickYtMatch` 选出最佳候选后再校验 `artistMatch`（Spotify 歌手或网易云交叉验证歌手 `nativeA` 任一通过即可），都不匹配则拒绝播放（日志 `spMatch REJECT artist mismatch`），不再让翻唱顶替原唱；`artistMatch` 自动剥除 YouTube 频道名尾部的 `- Topic`。

### 2. 修改了什么

1. **切歌流程（`playSourceTrack` 与 `playLocalTrack`）**：统一切歌时先 `parkCurrentPlayer()` + `releaseParkedPlayer()` **立即停止上一首声音**，更新 `sNowTitle`/`sNowArtist` 并调用 `syncNowTrackUi()`（切来源标签、清空并异步加载封面、加载歌词、刷新控制栏与 `applyState()`，不重推列表）。`parkCurrentPlayer`/`releaseParkedPlayer` 仅用于干净释放旧播放器，**不做失败回退**。
2. **远端与本地播放器回调（`playRemotePrepared` 取代原 `playRemote`，以及 `playLocalTrack`）**：入口捕获 `seq`；`onPrepared` 校验 `seq == sPlaySeq && p == sPlayer`，过期回调立即释放播放器；正常准备完成时释放暂存播放器、设音量、播放、清零 `sFailStreak`、推送 `UiShell.setTrackSource(code(sPlaySrc))`。`onError` 与 prepare 异常均改为调用 `failPlayNext`，不再只弹错误提示后停住。
3. **Spotify（源 5）取流重试**：每次播放先调一次 `spPickYtMatch`，外层最多重试 3 次调用 `ytDownloadStream(ytStream(m.vid), "spv2_" + id + "_" + m.vid)`——每次重试都重新 `ytStream` 换新直链，同时缓存键与预缓存一致。失败写 `fav.log`（`playSourceTrack FAIL` / `spAudio attempt`）并走 `failPlayNext`。
4. **`spPickYtMatch` 跨语言候选打分收紧**：歌手名文字对不上时，`durDiff <= 8s` 加分由 `+65` 改为 `-20`，`<= 15s` 由 `+20` 改为 `-60`；跨语言原唱须通过 `nativeA` 原生歌手匹配确认，不能仅凭时长接近放行。
5. **用户主动操作清零失败计数**：`playDisplay`、手动 `next`、`queue.select`（队列视图）清零 `sFailStreak`；`stopPlayerOnly()` 同时清零 `sFailStreak`、清空 `sNowTitle`/`sNowArtist` 与封面，并释放暂存播放器。

### 3. 删除 / 回滚了什么（相对 v6.7.53 净差异）

- **回滚 6.7.55 的 VISIONOS 端点改动**：`ytStream` 的 `apiBase` 恢复原实现——`VISIONOS` 走 `https://www.youtube.com`（`WEB_REMIX` 仍走 `https://music.youtube.com`）。中间测试证明 `music.youtube.com` 下发的 VISIONOS 直链整首请求全部 HTTP 403，而 `www.youtube.com` 下发的直链可正常整首下完。
- **回滚 6.7.55 的 `TOO_BIG` 异常类型改动**：超限恢复抛普通 `Exception("TOO_BIG ...")`，恢复原有重试语义，不再落入 `ytHttpBytes` 的 `IOException` 退避重试。
- **移除 6.7.55 的「失败回退上一首」设计**：`rollbackFailedPlay` 不存在于 6.7.57，播放失败统一走 `failPlayNext` 前进到下一首。
- **移除匹配结果用 YouTube 缩略图覆盖 Spotify 封面的逻辑**：`spPickYtMatch` 不再调用 `rememberCover(5, spId, "https://i.ytimg.com/...")`；`rememberCover` 在已知 Spotify 官方非 `ytimg` 封面时忽略 `ytimg.com` 覆盖。
- **未删除任何既有功能、设置项、缓存文件或音源**；`ComponentFactory.java` 与列表渲染未动。

### 4. 修复了什么

1. **3D 世界歌词频繁变成断横条 / 半透明虚影（`WorldMesh.cpp`）**：原逻辑在 `drawRuns` 与正文 16 档提交处按 `stride = ceil(totalRuns / kQuadBudget)`（`kQuadBudget = 2400 * panelRaster / 34`）计算步长，并跳过 `emitIdx % stride != 0` 的横条。光栅 66 时 `kQuadBudget` 约 4658，正常一句话合并横条后就容易超预算，导致整条横笔画被按模数抽掉，只剩孤立几像素高的短横条或缺块；字数少不超预算时正常，因此表现为「无规律时好时坏」。**修复**：两处 `stride` 恒定为 `1`，所有合并横条每帧完整提交，用户自选的 3D 方案和发光参数保持不变。
2. **Spotify 突然完全不能播（大量 HTTP 403）回归**：根因是 6.7.55 改了 `apiBase` 和 `TOO_BIG` 异常处理，已原样回滚。发布前用 Python 网络实测确认 `www.youtube.com` VISIONOS 直链 + `X-Goog-Visitor-Id` + `Range: bytes=0-` 可在约 5 秒内完整下完 4,939,666 B 与 4,915,377 B 文件（HTTP 206，字节数与 `contentLength` 一致）；维护者实机确认 Spotify 恢复可用。
3. **切歌只换音频不带名字/封面/歌词（或反过来）**：通过立即停旧播放器 + 统一 `syncNowTrackUi()` + 按 `id` 定位歌名歌手 + `onPrepared` 校验 `seq` 修复，维护者实机确认正常。
4. **播放失败卡住只弹 toast 或退回上一首**：改为有防死循环上限的 `failPlayNext` 自动下一首，维护者实机确认正常。
5. **Spotify 官方封面变成 YouTube 视频缩略图 / 越点封面越变**：在 `spPickYtMatch` 与 `rememberCover` 双重拦截 `ytimg` 覆盖。
6. **跨语言同名翻唱顶替原唱**：收紧歌手不匹配时的时长加分并加歌手硬拦截（如《海阔天空》不再误放翻唱版导致音频与歌词不符）。

### 5. 本版验证状态与边界

- **维护者实机已确认（6.7.57）**：
  - Spotify 及整体播放恢复正常（6.7.56 确认「其他都好了」，6.7.57 完整保留同一套播放 Java 逻辑）。
  - 失败自动下一首、切歌名字/封面/歌词同步在 6.7.56 实机确认正常（6.7.57 同一份逻辑）。
  - 3D 歌词断横条/发虚问题在 6.7.57 实机确认通过（维护者回复「可以了」）。
- **最终 6.7.57 构建说明**：与维护者测 3D 歌词通过的二进制相比，正式版只在 `Backend.java` 中把 `SELFTEST` 日志字符串从 6.7.56 同步为 6.7.57；`libmusicmod.so` 逐字节完全相同。9 个实例已全部更新并逐份回读 md5 一致。
- **部署核对**：`.levipack` 内嵌 `classes.dex`/`ui.dex`/`libmusicmod.so`/`manifest.json` 与 `dist/` 逐字节比对一致，并已核对 9 个部署实例文件 md5。
- **仍未专门实测（与 6.7.53 相同）**：手柄输入（无硬件）、跨天 0 点自动整份刷新（未挂机跨零点）、QQ/网易云/自建 YouTube Music 歌单作为自选收藏位置的端到端写入。

## 已知限制与未验证项

- **【未实机验证】手柄输入**：无手柄设备，未实测。
- **【未实机验证】跨天 0 点自动刷新**：逻辑已实现，未专门验证跨零点自动切换。
- Spotify：Web API 的 Web Player token 存在限流（429）风险；部分功能依赖 pathfinder GraphQL 与账号区域，可能受官方策略影响。
- YouTube Music：使用 VISIONOS 等客户端取流，接口变动可能导致取流失败；歌词只有纯文本时不显示 3D 歌词。
- 酷狗概念版私人 FM、酷狗收藏等依赖非公开接口，上游变动可能导致部分功能失效。
- 本地音乐仅扫描本机目录，不支持云端同步。
- 6.7.1/6.7.2 的歌单上限（2000 首）与翻页逻辑只在自检中验证过曲目数，未做过超大歌单实机回归。

## 许可

本项目按 **GNU General Public License v3.0（GPL-3.0）** 发布，完整文本见 `COPYING`；第三方内容（字体 OFL、SPDX 标记文件、`deps/` 依赖）按各自许可处理，详见 `LICENSE-STATUS.md`。
