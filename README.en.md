[简体中文](README.md) · [繁體中文](README.zh-TW.md) · **English** · [Tiếng Việt](README.vi.md) · [ไทย](README.th.md)

# OneFilm

> **Turn your TV into a private cinema for the whole family.**

OneFilm is a video player built for **Android TV, TV boxes, large phone screens, and Windows 10/11 desktop PCs**. It brings video-on-demand, live TV, aggregated search, favorites and resume playback, subtitles, danmaku, and remote-control or mouse/keyboard navigation into one clean big-screen interface, so you don't have to switch back and forth between apps.

If you already have a legal media source, a TVBOX-compatible config, or live channel sources, OneFilm is the player that presents that content properly: poster walls big enough, search fast enough, a remote that feels natural, and an interface that grandparents and kids can use with ease.

🌐 **Project homepage**: <https://film.onetv.de5.net/>

🖥️ **Windows desktop version**: see the [OneFilm Desktop README](README.desktop.md) (Windows 10/11 x64).

![OneFilm TV home screen](docs/screenshots/readme/tv-home.jpg)

- **AI live subtitle translation**: recognizes speech in 52 languages on-device and translates it into Chinese subtitles, for both on-demand playback and live TV — Japanese and English movies or overseas live channels come with synced bilingual subtitles.
## At a glance

- **One place for everything you want to watch**: movies, series, variety shows, anime, and live TV, all in the same TV interface.
- **TVBOX-compatible playback**: import TVBOX / CatVod style media and live sources. You provide the sources yourself.
- **Built for the TV**: large text, large posters, and a clear focus highlight, so everything works from the sofa with a remote.
- **Looks good, works well**: a clean, bright interface, smooth card animations, nothing in the way. Open it and watch.
- **Comfortable viewing**: subtitles, audio tracks, aspect ratio, playback speed, danmaku, and more playback settings.
- **Video ad filtering**: automatically detects and skips m3u8 pre-roll ads; sources not covered by rules fall back to URL signatures and PTS timeline continuity.
- **Danmaku**: works with common danmaku endpoints or a custom danmaku API, matching title and episode automatically. Public or self-hosted nodes are supported.
- **Pick up where you left off**: favorites, watch history, and resume points are all saved, so changing episodes or sources doesn't mean searching again.
- **Five languages, one tap away**: Simplified Chinese, Traditional Chinese, English, Tiếng Việt, and ไทย. Switch them in Settings.
- **Two poster styles**: switch between the classic 2:3 poster wall and a 16:9 horizontal layout in Settings → Appearance → Poster style; the choice applies to Home, Categories, Search, Favorites, and History.

## What it does


### AI live subtitle translation

While playing foreign films or shows, or watching live TV channels, OneFilm recognizes speech on the device and translates it into Chinese subtitles in sync with the dialogue — Japanese and English movies, or overseas live channels, now come with our own Chinese subtitles.

- **On-device recognition**: supports 52 languages — Asia (39): Mandarin, Cantonese, Japanese, Korean, Thai, Vietnamese, Indonesian, Malay, Filipino, Hindi, Urdu, Bengali, Persian, Turkish, Arabic, Hebrew, Burmese, Khmer, Lao, Tamil, Telugu, Gujarati, Marathi, Punjabi, Nepali, Sinhala, Odia, Kashmiri, Javanese, Sundanese, Pashto, Uyghur, Kazakh, Uzbek, Kyrgyz, Mongolian, Tajik, Azerbaijani, Bashkir; Europe (13): English, German, French, Spanish, Portuguese, Italian, Russian, Dutch, Swedish, Polish, Ukrainian, Belarusian, Croatian. Models run locally; audio is never uploaded.
- **Optional translation**: Youdao, Tencent and Bing (public endpoints, no API keys required), self-hosted MTranServer, or any OpenAI-compatible LLM; each translation service in Settings lists its supported languages; switch between bilingual and translation-only.
- **Adjustable style**: position, color (white/red/green/yellow/random), size, stroke, bold and font — the settings panel and the in-player dialog share the same parameters.
- **Per-language packs**: every language model is downloaded from R2 on demand — download only what you need; each language uses a streaming or offline model, and offline models add a little latency.
- **Grouped picker**: the recognition-language picker in Settings and the in-player AI panel groups languages into Asia / Europe / Other inside a single-screen, scrollable selection box.
- **Works for live TV too**: on-demand playback and live TV share the same recognition and translation engine, and subtitles re-align automatically after switching channels.

**Performance and model choice**

- **Real-time subtitles depend on device performance**: the faster the device, the smoother and lower-latency the recognition and translation; on modest hardware the light model is strongly recommended.
- Most languages offer both a **standard** and a **light** model (33 languages have a light option); the rest ship a single standard model: the standard one is more accurate and suits phones, tablets and capable boxes; the light one is far smaller and needs much less CPU, which suits 4-core / 2 GB TVs.
- **Avoid the standard model on low-end TVs.** On a 4-core Amlogic TV with 2 GB RAM, the 162 MB Mandarin standard model ran at RTF ≈ 2.3 (less than half of real time): the audio queue stayed full, frames were dropped, subtitles lagged by more than ten seconds and stopped matching the picture, and the system eventually killed the app under memory pressure.
- Recommendations:
  - On TV, pick "Mandarin (light)" (≈26 MB) or "English (light)";
  - Download the light model before enabling live recognition;
  - If the TV stutters or the app gets killed, switch back to the light model and close background apps;
  - Phones and fast devices can use the standard model for better accuracy;
  - 33 languages currently offer both standard and light models (including Mandarin, English, Vietnamese, Hindi, Bengali, Persian and the Dolphin multi-language set); the other 19 have a single model.

**Live subtitle samples**

| Chinese channel | English channel |
|---|---|
| ![Live Chinese subtitles](docs/screenshots/readme/live-subtitle-zh.jpg) | ![Live English subtitles](docs/screenshots/readme/live-subtitle-en.jpg) |

| French channel | CNA channel |
|---|---|
| ![Live French subtitles](docs/screenshots/readme/live-subtitle-fr.jpg) | ![CNA live subtitles](docs/screenshots/readme/live-subtitle-cna.jpg) |

### Danmaku

Works with common danmaku endpoints, or set a custom danmaku API in Settings. Title and episode are matched automatically; public nodes and self-hosted services are both supported.

### Your living-room media hub

Bring your usual media sources together in one player. The home screen is a clear poster wall, with categories, filters, rankings, and search close at hand, so finding something takes no complicated steps.

### On-demand and live TV in one app

Browse movies, TV series, variety shows, and anime by category, and switch live channels by channel group. One app covers the different viewing habits of a whole family.

### Aggregated search that saves time

Type a title and search several content sources at once. Results are grouped by source, so you can tell at a glance which line plays and which one runs more smoothly.

### A big-screen remote experience

Every button and card is optimized for the remote: clear focus, smooth movement, and a back path that never gets lost. This is not a phone interface simply blown up, but an interaction truly designed for TV.

### Comfortable for long sessions

Adjust subtitle style and position, switch audio tracks, change aspect ratio and playback speed, and turn danmaku on or off. During full-screen playback the controls hide automatically: the OK key pauses, and the left and right keys rewind and fast-forward.

### Make the TV yours

Theme, wallpaper, sources, and playback preferences can all be adjusted to your own habits. Simple, bright, or dark — use whichever you like.

### Five interface languages

Menus, settings, player controls, network storage, and messages all support **Simplified Chinese, Traditional Chinese, English, Tiếng Việt, and ไทย**. Switching in "Settings → Language" takes effect immediately, and TV, mobile, and desktop share the same strings; changing the language does not affect your source configuration, favorites, or watch history.

## Made for these situations

- You have an Android TV or TV box at home and want one unified place for movies, series, and live TV.
- You use a Windows 10/11 PC and want the same player features and viewing experience as on your TV.
- You already have legal TVBOX / media sources but want a nicer, easier player.
- You don't want to study complex settings — just install, import a source, and sit down to watch.
- You like big poster walls, remote-control focus, and the "open it and keep watching" experience.

## Getting started

1. Download the latest package from [GitHub Releases](https://github.com/Viciy2023/Onefilm/releases/latest):
   - TV / box: `OneFilm-TV-*.apk`
   - Phone / tablet: `OneFilm-Mobile-*.apk`
   - Older TV / projector (Android 5.0+): `OneFilm-LITE-*.apk`
   - Windows desktop (Windows 10/11 x64): `OneFilm Desktop-*.exe` (installer) or `OneFilm-Desktop-v*-windows-x64.zip` (portable)
2. Open OneFilm after installing it (for the portable build, extract it and run `OneFilm Desktop.exe`).
3. Import your own legal media/live sources in "Config" or "Settings".
4. Go back to the home screen and search or browse for what you want to watch.

> System requirement: TV / Mobile **Android 7.0 or later**; **LITE Android 5.0 or later** (API 21); **Desktop Windows 10/11 x64** (desktop uses its own update manifest, `onefilm-desktop.json`).
>
> About LITE: it shares the same UI and business logic as the TV build, and uses a separate package name so it can coexist with the TV build. To support Android 5.x, LITE excludes the Python plugin, Thunder downloads, the TVBus casting engine and the AV1/FFmpeg/IAMF decoder extensions. Home, search, detail, playback, favorites/history and live TV are the same as the TV build. It is shipped as a single `armeabi-v7a` APK (~18 MB).

## Performance and memory

Aggregated search creates a large number of temporary script engines, and how that memory is recycled decides whether low-end devices stay stable. Starting with 0.1.22, engine recycling uses per-site release, active protection, a fallback trim every 10 sites, and forced release for timed-out sites.

Measured on the same device with 313 sites and five consecutive full searches:

| Scenario | Before | After |
|---|---:|---:|
| Peak native during search | 765 MB | 281 MB |
| Peak total memory (PSS) during search | 1.06 GB | 537 MB |
| Time spent at peak | 30–40 s | 4–6 s |
| Native while playing after search | 743 MB | 116 MB |
| Total memory while playing after search | 1.01 GB | 366 MB |
| Total memory after leaving the player | 814 MB | 354 MB |
| Native 60 s after search | 177 MB | 115 MB |

Notes:

- The player itself is cheap: playing right after a cold start adds about 20 MB. Most of the pressure comes from temporary engines during search.
- Memory is released much earlier, so **TVs and boxes with 2 GB / 3 GB of RAM are far less likely to be reclaimed by the system while searching or switching episodes**, which means fewer stalls and fewer surprise exits.
- Data comes from a single 11.4 GB device with a fixed interface and fixed keywords; results vary with the number of sites, interface type and network conditions.

### Measured on a 2 GB TV (Android 9)

The same 313 sites, five searches and playback, repeated on a 2 GB Xiaomi TV running Android 9:

| Scenario | App PSS | Native | System available memory |
|---|---:|---:|---:|
| Idle on home | 104 MB | 20 MB | 800 MB |
| Peak during 5 searches | 303 MB | 156 MB | 677 MB |
| 60 s after search | 197 MB | 53 MB | 778 MB |
| Playing after search | 209 MB | 52 MB | 650–758 MB |
| Sent to background | 192 MB | 53 MB | 700 MB |

The process was never killed, and system available memory stayed above ~677 MB, so a 2 GB device still has plenty of headroom.

## Interface preview

| Portrait home | Landscape home |
|---|---|
| ![Portrait home](docs/screenshots/readme/tv-home-portrait.jpg) | ![Landscape home](docs/screenshots/readme/tv-home-landscape.jpg) |

| Categories | History |
|---|---|
| ![Categories](docs/screenshots/readme/tv-category.jpg) | ![History](docs/screenshots/readme/tv-history.jpg) |

| Favorites | Settings |
|---|---|
| ![Favorites](docs/screenshots/readme/tv-favorites.jpg) | ![Settings](docs/screenshots/readme/tv-settings.jpg) |

| Search | Search results |
|---|---|
| ![Search](docs/screenshots/readme/tv-search.jpg) | ![Search results](docs/screenshots/readme/tv-search-results.jpg) |

| Details | Playback |
|---|---|
| ![Details](docs/screenshots/readme/tv-detail.jpg) | ![Playback](docs/screenshots/readme/tv-player.jpg) |

| Danmaku (full screen) | Danmaku (inline) |
|---|---|
| ![Danmaku (full screen)](docs/screenshots/readme/tv-danmaku-full.jpg) | ![Danmaku (inline)](docs/screenshots/readme/tv-danmaku-window.jpg) |

### Mobile interface

| Home | Search |
|---|---|
| ![Mobile home](docs/screenshots/readme/mobile-home.jpg) | ![Mobile search](docs/screenshots/readme/mobile-search.jpg) |

| Landscape home | Landscape search |
|---|---|
| ![Mobile landscape home](docs/screenshots/readme/mobile-horizontal-home.jpg) | ![Mobile landscape search](docs/screenshots/readme/mobile-horizontal-search.jpg) |

| Favorites | History |
|---|---|
| ![Mobile favorites](docs/screenshots/readme/mobile-favorites.jpg) | ![Mobile history](docs/screenshots/readme/mobile-history.jpg) |

| Movie details | Category filter |
|---|---|
| ![Mobile details](docs/screenshots/readme/mobile-detail.jpg) | ![Mobile filter](docs/screenshots/readme/mobile-filter.jpg) |

| Settings | Categories |
|---|---|
| ![Mobile settings](docs/screenshots/readme/mobile-settings.jpg) | ![Mobile categories](docs/screenshots/readme/mobile-category.jpg) |

> Screenshots are only for showing the interface and for development testing. Movies, posters, and source addresses are all demo content; the official release does not include any media resources or working sources.

## Notes

OneFilm **does not provide, does not bundle, and does not ship** any media content, live sources, or working on-demand/live sources. It is only a player shell: you need to prepare and configure legal content sources yourself, and you are responsible for the sources you use. Do not use this software to distribute infringing content or for purposes that violate local laws and regulations.

## Origin and license

OneFilm is a derivative work based on the `fongmi` branch of [FongMi/TV](https://github.com/FongMi/TV), and continues to use the **GPL-3.0** license.

- Upstream project: [FongMi/TV](https://github.com/FongMi/TV)
- Upstream initial commit: `0af3b31a1783b8fa4f0ce12e52ac9fad78ddfb1e`
- License: [LICENSE.md](LICENSE.md)
- Third-party and upstream notices: [NOTICE](NOTICE)

Thanks to the upstream project and all open-source contributors. OneFilm keeps the upstream origin and copyright notices, and also keeps your freedom to configure legal sources yourself.
