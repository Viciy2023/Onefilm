# OneFilm Desktop — 壹影 Windows 桌面版

> **把电视上的私人影院，搬进你的 Windows 电脑。**  
> 支持 **Windows 10 / 11 x64** · 当前版本 `0.1.70-desktop`

[返回主项目 README](README.md) · [项目主页](https://film.onetv.de5.net/) · [GitHub 项目](https://github.com/Viciy2023/Onefilm)

![OneFilm Desktop 主页](docs/screenshots/readme/desktop-home.jpg)

OneFilm Desktop 是壹影 OneFilm 为 Windows 电脑打造的视频播放器。它把电影、剧集、综艺、动漫、电视直播、聚合搜索、收藏续播、AI 实时字幕和弹幕，全部收进一个清爽、漂亮的大屏界面里。

不用模拟器，也不用折腾复杂配置：导入你自己的合法影视或直播接口，就能在电脑上拥有和客厅大屏一样的观影体验——鼠标一点即播，键盘也能顺手操作，窗口化与全屏随心切换。

## 为什么选择 OneFilm Desktop

- **一个窗口，装下想看的全部**：点播、直播、搜索、分类、收藏、历史续播都在同一个桌面应用里，不必在多个软件之间来回切换。
- **AI 实时字幕，看懂每一种语言**：看外语电影、追海外剧或看境外直播时，自动在本地识别语音并翻译成中文字幕，支持双语显示；字幕位置、颜色、大小、描边和字体都能按喜好调整。
- **热闹的弹幕氛围**：兼容常见弹幕接口，也支持自定义弹幕 API；按片名和集数自动匹配，支持小窗与全屏弹幕、轨道避让、透明度、显示区域和屏蔽词，重要台词不再被挡住。
- **专业播放器该有的体验**：硬解/软解切换、倍速播放、画面比例、音轨与字幕切换、外挂字幕、片头片尾跳转、自动连播和跨集续播；还能自动识别并跳过常见视频贴片广告。
- **电视直播同样好用**：支持多分组频道、多线路切换、节目单和频道收藏；失效频道会自动尝试下一条线路或下一个频道，减少卡在黑屏的烦恼，还支持回看节目。
- **网盘与本地视频都能放**：内置清爽的目录选择器，支持本地文件夹、WebDAV / AList 等常见网盘入口，电脑里的片子也能直接加入观看。
- **专为 Windows 桌面打磨的细节**：macOS 风格的轻量窗口与红黄绿按钮、浅色/暗黑/跟随系统主题、自定义本地壁纸、小窗播放、双击全屏、系统托盘快捷菜单，以及鼠标和键盘都顺手的交互。
- **五种界面语言随手切换**：简体中文、繁體中文、English、Tiếng Việt、ไทย，换语言不影响接口配置、收藏和观看历史。
- **手机也能当遥控器**：内置网页远程入口，用手机浏览器就能远程搜索影片、推送播放、切换剧集、暂停继续和调整设置。
- **持续更新，越用越顺手**：设置页一键检查新版本，桌面版拥有独立的更新通道，不影响电视版、手机版和 LITE 版。

## 一眼看懂界面

| 主页：清爽的海报墙 | 电影分类：快速找到想看的 |
|---|---|
| ![Desktop 主页](docs/screenshots/readme/desktop-home.jpg) | ![Desktop 电影分类](docs/screenshots/readme/desktop-category.jpg) |

| 搜索结果：多源海报墙快速比选 | 搜索页：搜索历史与热门推荐 |
|---|---|
| ![Desktop 搜索结果](docs/screenshots/readme/desktop-search-results.jpg) | ![Desktop 搜索页](docs/screenshots/readme/desktop-search.jpg) |

| 历史：继续观看一键续播 | 片源：点播 / 直播线路与手机扫码配置 |
|---|---|
| ![Desktop 历史](docs/screenshots/readme/desktop-history.jpg) | ![Desktop 片源管理](docs/screenshots/readme/desktop-sources.jpg) |

| 点播播放器：轻量底栏 + 贴栏片名集数 | 直播播放器：频道节目信息与紧凑底栏 |
|---|---|
| ![Desktop 点播播放器](docs/screenshots/readme/desktop-vod-player.jpg) | ![Desktop 直播播放器](docs/screenshots/readme/desktop-live-player.jpg) |

| 设置：常用功能一目了然 | 直播频道：分组、频道、节目单三栏切换 |
|---|---|
| ![Desktop 设置](docs/screenshots/readme/desktop-settings.jpg) | ![Desktop 直播频道面板](docs/screenshots/readme/desktop-live-channels.jpg) |

| 小窗播放弹幕：边看边选片 | 全屏弹幕：大屏沉浸观影 |
|---|---|
| ![Desktop 小屏弹幕](docs/screenshots/readme/desktop-danmaku-window.jpg) | ![Desktop 全屏弹幕](docs/screenshots/readme/desktop-danmaku-full.jpg) |

| 中文直播：AI 字幕实时上屏 | 英文直播：双语字幕同步翻译 |
|---|---|
| ![Desktop 中文频道 AI 字幕](docs/screenshots/readme/desktop-live-subtitle-zh.jpg) | ![Desktop 英文频道 AI 双语字幕](docs/screenshots/readme/desktop-live-subtitle-en.jpg) |

> 截图仅用于展示界面与测试，影片、海报、频道和接口地址均为演示内容；正式版本不内置任何影视资源或可用接口。

## 下载与安装

| 项目 | 说明 |
|---|---|
| 支持系统 | **Windows 10 / 11 x64** |
| 当前版本 | `0.1.70-desktop` |
| 安装版 | `OneFilm Desktop-*.exe`：按用户安装，自动创建桌面和开始菜单快捷方式 |
| 便携版 | `OneFilm-Desktop-v*-windows-x64.zip`：解压即用，无需安装 |
| 更新方式 | 桌面版使用独立更新通道，不影响电视/手机版 |

前往 [GitHub Releases](https://github.com/Viciy2023/Onefilm/releases/latest) 下载最新版本。安装版与便携版共用 `%APPDATA%\OneFilm Desktop` 配置目录。

第一次使用：

1. 启动 OneFilm Desktop；
2. 打开「片源」，导入你自己的合法影视或直播接口（也可以在网盘/本地文件中添加自己的视频）；
3. 回到主页搜索、浏览或打开直播；
4. 播放时在底栏按需开启弹幕、AI 字幕、线路、画面和播放速度。

## 性能与模型建议

以下为开发机实测的日常使用参考，实际占用会随影片清晰度、弹幕数量、直播源和所选 AI 模型而变化：

| 使用场景 | 内存占用（约） | 流畅度参考 |
|---|---:|---|
| 空闲 / 历史页 | 0.5–0.6 GB | 几乎不占 CPU |
| 普通播放（关闭 AI 与弹幕） | 0.5–0.7 GB | 非常流畅 |
| 点播 + 弹幕 | 1.2–1.3 GB | 流畅，仅略增 CPU |
| 点播/直播 + 弹幕 + AI 标准模型 | 1.7–2.2 GB | 约占用 1 个 CPU 核心，首次加载模型瞬间略高 |
| 点播/直播 + AI 精简模型 | 约 2.0 GB | 约占用 0.4 个 CPU 核心，更省资源 |

小建议：

- **低配电脑或内存较小的设备，优先选择「普通话（精简）」「英语（精简）」等精简模型**；标准模型识别更准，但更吃 CPU 和内存。
- AI 字幕和弹幕默认关闭，可在播放页按需开启，老电脑也能轻快使用。
- 如果所有直播频道都播放失败，请检查直播源是否失效，稍后手动点「重试」即可。

## 与壹影其他版本的关系

壹影 OneFilm 目前有 **电视版、手机版、LITE 版和 Windows 桌面版**。

桌面版不是把手机界面简单放大，而是壹影团队专门为 Windows 电脑重新设计的桌面客户端：它保留了大家熟悉的内容浏览、搜索、收藏续播、AI 字幕和弹幕，同时换成更适合电脑的窗口、鼠标键盘、托盘菜单和小窗播放体验。

电视版、手机版、LITE 版和桌面版各自独立更新，互不影响；无论你是在客厅电视、手机上，还是在 Windows 电脑前，都能用同一份熟悉的壹影体验看自己想看的内容。

## 说明

壹影 OneFilm Desktop **不提供、不内置、不附带**任何影视内容、直播源或可用点播/直播接口。它只是一个播放器客户端：用户需要自行准备并配置合法的内容接口，并对自己使用的内容来源负责。请勿将本软件用于传播侵权内容或违反当地法律法规的用途。

---

如果 OneFilm 让看片变得更舒服，欢迎到 [GitHub](https://github.com/Viciy2023/Onefilm) 点一个 **Star ⭐**，也欢迎把它推荐给同样爱看电影和直播的朋友。
