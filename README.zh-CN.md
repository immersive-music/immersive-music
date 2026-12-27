# 沉浸播放 6.7.53

[English](README.md) · **简体中文**

沉浸播放是面向 LeviLauncher / Minecraft Bedrock Android arm64 的原生音乐播放模组。UI 为原生 Android View（「夜航电台」风格，不使用 HTML / WebView），C++ 宿主、Java 后端与 UI 源码全部随仓库提供，安装包零运行时下载。

> 💬 **官方 QQ 交流群：534396761** —— 欢迎加群一起聊音乐、反馈问题、交流使用心得与获取最新动态！
> 📺 功能演示视频：[点击观看](https://www.bilibili.com/video/BV1CtUJzvEBh/)
> 反馈 Bug / 功能建议：欢迎加 QQ 群讨论反馈，或通过 [GitHub Issues](https://github.com/immersive-music/immersive-music/issues/new/choose) 提交。

> **验证状态（请先读这一段）**
> - 6.7.39 → 6.7.41 的封面修复、面板显隐门控、今日歌单累积/续接/定位，以及 6.7.48 的 **Spotify 选曲匹配 + 原唱下载播放 + 歌词对齐**，已由维护者在真机（Minecraft_1.26.71.1）实测确认可用。
> - 6.7.53 撤回 6.7.51/6.7.52 的列表视口裁剪等改动后，**全部歌源列表显示已恢复正常**（维护者已确认）；6.7.53 其余 UI 修复项大多已部署核对但尚未逐项获得实机确认，详见文末「版本变更对照」第五节。
> - **【部分实机确认】各源「收藏位置」与爱心回读**：酷狗自选歌单（`listid=3`「我的」）和 Spotify 自选歌单（`1xgROZ9HhGfnwjEt91omlo`）写入+回读成功已在日志确认；QQ、网易云、酷狗普通歌单及 YouTube Music 自建歌单作为自选收藏位置的端到端写入结果，尚未获维护者明确实测反馈（候选拉取与代码路径已实现）。
> - **【未实机验证】手柄输入**：代码已实现，但维护者没有手柄设备，尚未实机测试。
> - **【未实机验证】跨天 0 点自动整份刷新**：逻辑已实现，未专门做过跨零点挂机验证。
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
- 播放队列持久化（`queue.txt`，Q3 格式，兼容 Q1/Q2）：记录来源、当前曲目与进度，重启游戏恢复并续播到上次位置。
- 播放列表滑层：展示当前队列并高亮正在播放的曲目；命名队列支持创建 / 重命名 / 删除 / 加歌等。
- 上一首 / 下一首：播放超过 3 秒时「上一首」回本曲开头，3 秒内跳到上一曲。
- 本地音乐：异步扫描（`/Music`、`/Download` 与自选 SAF 目录）、存储权限申请、ID3v2 标签（标题 / 歌手 / 歌词）读取、本地目录管理页（查看 / 添加 / 移除）。
- 预缓存下一首（0–10 首，默认 2，0 即关闭）；离开世界继续播放 / 进入世界自动播放。
- 封面：内存缓存 + 本地封面文件缓存（`covers/`，MD5 命名）；封面 URL 缺失时回查歌曲详情；可关开关（设置 → 播放 → 「显示歌曲封面」，关闭后封面位显示首字母）。

## 歌词

- 2D 歌词页：整段 / 逐字歌词、翻译、罗马音开关；纯文本歌词与无时间戳歌词的处理；LRC 解析容错。
- 3D 世界歌词：在世界内渲染（逐像素覆盖率几何 + 发光 / 穿墙 / 跟随 / 地面 / 弹出与消失动效预设）；字体支持内置「霞鹜文楷」/ 系统字体 / 导入字体；分辨率自适应；可选 3D 歌词方案。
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

## 版本变更对照：正式版 v6.7.48 → v6.7.53（供团队同步）

> 说明：本节**只对比 GitHub 上一个正式发行版 `v6.7.48`** 与当前正式版 `6.7.53` 的最终净差异，不把 6.7.49~6.7.52 的中间测试迭代过程算进去。中间测试版为治理本地目录 ANR 曾给列表控件 `CanvasList` 加「可见行视口裁剪」、给后端列表推送加锁/快照与本地扫描单飞，因导致列表只画前几行或空白，已在 `6.7.53` **全部完整撤回**：`ComponentFactory.java` 与 v6.7.48 逐字节一致，后端 `pushList` / `scanLocal` / `scanLocalTree` 均已恢复原实现。

### 改动文件总览
- **后端与 UI 共 10 个源码/配置文件**：
  - `src/java/com/immersive/rewrite/Backend.java`
  - `ui_shell/java/com/immersive/music/ui/`：`UiShell.java`、`UiState.java`、`LegacyLayout.java`、`FormState.java`、`PanelView.java`、`MonetPalette.java`、`Lang.java`
  - 版本号三处同步：`mod/manifest.json`（`"version": "6.7.53"`）、`package.sh`（`VERSION=6.7.53`）、`Backend.java` 的 `selfTest()` 日志串 `"SELFTEST 6.7.53 start"`。
- **构建产物刷新**：`assets/ui.dex`、`deps/ui-classes.jar`（`dist/classes.dex` 与 `dist/libmusicmod.so` 打进 levipack，仓库忽略 `dist/`）。
- **未改动的部分**：所有 C++ 源码与 `libmusicmod.so`（仍为 650,496 B，md5 `bcd31d7617f1490a0fcbb73ce76b65aa`）、`ComponentFactory.java`（列表绘制与 6.7.48 完全一致）、`build.sh`、`ytStream()`/`ytHttpBytes()` 取流下载链路、Spotify 匹配算法、歌词匹配算法。
- 协作者此前在 `master` 上的文档与模板更新（英文 `README.md` 默认、中文 `README.zh-CN.md`、QQ 群 534396761、`.github/ISSUE_TEMPLATE/`）均已保留。

### 一、新增（Added）

1. **提示条（toast/hint）不透明度可调**：设置 → 透明度分组新增「提示不透明度」滑块（20%–100%，默认 95%），实时作用于提示条，持久化在 SharedPreferences `nightdeck_layers` 的 `hint` 键（`UiShell.hintOpacity()` / `hintOpacityChanged()`）。
2. **各源默认喜欢歌单真实名称拉取与持久化**：新增 `Backend.refreshDefaultFavLabelAsync(src)`（30s 节流，后台线程拉取服务端真实默认歌单名，如 YouTube Music 的 `VLLM` 真实标题），结果持久化到 `ui_def_fav_label_<src>`；`sDefaultFavLabel` 改为从 prefs 读回、未拿到时留空。`UiShell.setFavPosLabel` 在目标为默认歌单时自动刷新回显。
3. **新增 `UiState.localFolderLabel()` 与 `ROLE_FAV_POS` 绑定**：本地源入口行按真实已添加目录显示（无目录「本地目录：点我添加」，1 个「本地目录：名称」，多个「本地目录：首名 等 N 个」），并注册到 `PanelView.ROLE_FAV_POS`，在 `FormState.bind` 与 `LegacyLayout` 中同步刷新；非本地源显示「收藏位置：当前目标」。
4. **`UiShell.setWorldPresentUi(boolean)` 接口**：由 `Backend.pollWorldPresence()` 每 tick 把 `World.worldPresent()` 推给 UI，用于区分主菜单与进世界加载页。

### 二、修改（Changed）

1. **提示条层级与位置**：`UiShell.hint(String)` 的提示 View 改挂到宿主顶层容器（`sHost` 最后一个子 View，`elevation`/`translationZ` 设为 `64dp`，每次弹出 `bringChildToFront` + `bringToFront`），避免被歌词遮罩或滑层挡住；位置放在**面板左下角**内缩 10dp（`positionHintAtPanelBottomLeft()`，按 `panelRect()` 计算）；背景 `0xEE101418` 圆角 8dp 带细描边，11sp 白字，显示时长 2.6s。
2. **本地目录页交互与生命周期**：
   - `UiShell` 本地处理 `localpage.open` / `localpage.close`（`openLocalPage` 同状态去重，仅关闭态重复关闭直接 return，避免后端与 UI 双触发连续重建面板）。
   - `local.remove=` 在 UI 侧先从 `sState.localFolderNames` 乐观移除并立即 `bindState()` 刷新按钮文案，后端再持久化并回推确认。
   - `Backend.LocalTreeFragment` 新增 `dismissSelf()`：SAF 文件夹选择器返回（无论是否选中）以及启动选择器抛异常时，主动从 FragmentManager 移除自身，避免透明 Fragment 残留挡住后续触摸。
   - `Backend` 的 `localpage.close` 处理补 `pushLocalFolders()`，init 时补 `pushLocalFolders()` 保证目录列表启动即同步。
3. **登录按钮文案与扫码登录目标源**：`UiState.loginLabel()` 补全各源分支（酷狗概念「扫码登录（酷狗概念）」、酷狗「扫码登录（酷狗）」、网易云「登录 网易云音乐」、QQ「登录 QQ 音乐」、Spotify「登录 Spotify」、YouTube Music「登录 YouTube Music」、本地「本地音乐无需登录」），`Lang.java` 补对应英文词条；登录按钮 action 改为 `login.qr=<sourceIndex>`，`Backend` 的 `login.qr` 按携带的源下标启动登录，不再误用当前源。酷狗扫码页标题按品牌区分「酷狗概念版」/「酷狗」。
4. **进世界加载页显隐规则**：`UiShell` 维护 `sMenuBase`（`ps==1`、世界正在渲染或容器打开时记为 1，`mn==0` 时记为 0）。同时开启「离开世界继续播放」与「打开容器/暂停页隐藏」时，从主菜单进入世界的加载进度页（`continueOutsideWorld && !onPauseScreen && sMenuBase == 0`）保持显示 UI；游戏内主菜单态以外的隐藏规则不变。
5. **收藏位置文案兜底与选中即时回显**：`UiState.favPosLabel` 初始值与空值兜底由「我喜欢」改为通用词「默认喜欢」（拿到服务端真实名后替换为真实名）；点选 `favpos.set=` 时立即用所选歌单名更新 `sState.favPosLabel` 并刷新。

### 三、删除（Removed）

- **删除硬编码默认喜欢歌单名**：删除 `sDefaultFavLabel` 里写死的「我喜欢 / 喜欢的音乐」初始值（统一先显示「默认喜欢」，再从服务端拉真实歌单名替换并持久化）。
- **删除中间测试版的列表改动（相对 6.7.48 净差异为 0）**：6.7.51/6.7.52 曾加入的 `CanvasList` 可见行裁剪（`getClipBounds` / `ScrollView` 视口计算）、`Backend.pushList` 的 `sListLock` 快照与 `scanLocal` 单飞+临时列表替换，已全部撤回，恢复为 6.7.48 原实现。
- 未删除任何现有功能、缓存文件或歌源。

### 四、修复（Fixed）

1. **修复添加本地目录后入口按钮仍显示「点我添加」、移除目录不即时刷新**：原按钮文案写死「本地目录：点此添加」，且后端用 `n.startsWith("local.remove=")` 匹配已被 `=` 拆开的 action（`n` 此时为 `"local.remove"`）导致永远进不去分支。现改为按真实目录列表生成文案并随 `bind` 刷新，后端判断改为 `"local.remove".equals(n)`，UI 侧同步乐观移除。
2. **修复本地目录页打开后无法关闭/返回**：`LegacyLayout` 的 `addSheet` 缺少 `"local"` 分支，导致本地目录管理页没有标题栏与关闭按钮；已补 `"local"` 分支（标题「本地目录」，关闭动作 `localpage.close`），并让 `UiShell` 本地处理开关页，配合 `dismissSelf()` 清理透明 Fragment。
3. **修复 3D 歌词颜色设置点色块后选中框不转、重开页面才更新，以及跳回顶部**：根因是 `colorSwatch` 未设带索引的 `tag`，且初版按 `tag="wcolor:"+idx` 误用 `substring(6)` 截出 `":3"` 导致 `parseInt` 抛异常被吞。现给色块设置 `tag="wcolor:"+wci`，`refreshWorldColorSwatches` 用 `substring("wcolor:".length())` 正确解析；点击 `world.color=` 原地递归刷新色块选中描边（选中为 `C_ACCENT` 2.4dp 描边，未选中清背景）并立即上报后端换色，同时 `setWorld` 回调检测到 `colorIdx` 变化时也原地刷新，**不重建面板、不丢滚动位置**。
4. **修复提示「已收藏」被 3D 歌词/面板内容挡住**：提示 View 挂在顶层宿主 `sHost` 并置顶（见「修改」第 1 条），不再被歌词遮罩覆盖。
5. **修复重启后启动主题（Monet 配色）不自动加载、显示默认琥珀色**：`MonetPalette.init()` 读回持久化的 `monet_seed` 后未调用 `recompute()`，导致派生色板未更新、要点一次预设才生效；现已在 `applyToLegacy()` 前补 `recompute()`。
6. **修复收藏位置按钮名称与实际歌单不一致、候选第 0 项名称重复或错误**：默认名不再写死「我喜欢」，后台拉真实名并持久化，第 0 项与按钮回显同源。

### 五、实机验证与未验证项说明

- **已实机确认（维护者真机）**：
  - 全部歌源列表绘制在撤回裁剪后恢复正常（维护者确认「可以了」，并授权推送发布）。
  - 6.7.48 既有功能（Spotify 原唱匹配与播放、歌词对齐、收藏位置基础链路）维持已验证状态。
- **代码已实现并部署 9 实例（文件 md5 与 manifest 已逐份核对一致），但以下单项未获维护者逐项明确实机确认**：
  - 提示条位于面板左下角的实际位置观感、不被歌词遮挡、以及「提示不透明度」滑块调节效果。
  - 本地目录按钮文案在 SAF 添加/移除后的即时刷新、本地目录管理页关闭按钮、以及此前本地目录 SAF 返回时的 ANR 是否还会复现（注：中间版为此加的列表裁剪/扫描并发改动已全部撤回，仅保留 `openLocalPage` 同状态去重与 `dismissSelf()`；SAF 返回触发 MC OpenGL context lost 的外部因素仍存在，需实机观察）。
  - 3D 颜色色块选中框即时移动且停留在当前滚动位置。
  - 冷启动后 Monet 主题自动应用、进世界加载页在双开关开启时的显隐、酷狗概念版扫码登录入口、各源默认喜欢歌单真实名称自动拉取回显。
- **沿用未验证项**：手柄输入、跨天 0 点自动整份刷新仍未专门实机验证（同 6.7.48）。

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
