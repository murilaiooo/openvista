<p align="center"><img src="docs/images/banner.png" alt="OpenVista: live cameras and your own videos as a window on the television" width="100%"></p>

<p align="center"><b>English</b> · <a href="README.pt-BR.md">Português</a></p>

# OpenVista

[![Development preview](https://img.shields.io/badge/status-development%20preview-293D52?style=flat-square)](docs/STATUS.md)
[![MIT License](https://img.shields.io/badge/license-MIT-168C94?style=flat-square)](LICENSE)

**An ambient video player for televisions.** OpenVista turns an Android TV or Fire TV into a window on places you love: live cameras you add yourself, or videos from your own collection, full screen, with an optional clock and weather.

You choose what plays. The app rotates the scenes, organises the collection and keeps the picture free of menus. There is no account, no advertising and no catalogue of streams inside it.

<p align="center"><img src="docs/images/player.en.webp" alt="Full-screen player with an aurora scene, the camera's city and local time, weather and a five-day forecast" width="100%"></p>

> The screens on this page are real captures of the app running on an Android TV emulator. The cameras and videos are fictional, and the landscapes were drawn by a script for this page. Weather is what the service returned at the time.

## Features

### Home

Three doors: your cameras, your videos and your favourites. The last scene you watched waits in the corner.

<img src="docs/images/home.en.webp" alt="Home screen with three tall panels: Cameras, My Videos and Favorites" width="100%">

### Cameras with a live preview

Highlight a camera and it plays, muted, beside the list. Search by name, or filter by country, city, category and favourites.

<img src="docs/images/cameras.en.webp" alt="Camera list on the left and a muted live preview of the selected camera on the right" width="100%">

### Add your own streams

Type the address of an **HLS (M3U8)** or **MPEG-DASH (MPD)** stream, or import a whole **M3U** list. City, country, time zone and coordinates are optional; *Find location* fills them in from the city name.

<img src="docs/images/add.en.webp" alt="Add a stream dialog with name, stream address, HLS or DASH, category, country and city" width="100%">

### A player made for the remote

Change camera, pause, turn the sound on or open the forecast. The controls leave after a few seconds. Cameras can change on their own, every five minutes to begin with.

<img src="docs/images/controls.en.webp" alt="Player with previous, pause, next, unmute, forecast, library, settings and more buttons over the scene" width="100%">

### Map

Cameras with coordinates appear on a world map, drawn by the app itself.

<img src="docs/images/map.en.webp" alt="World map with five camera markers and the list of cameras beside it" width="100%">

### Playlists and favourites

Group cameras by mood or place, in order or shuffled, and keep the ones you return to within reach.

| Playlists | Favourites |
| --- | --- |
| <img src="docs/images/playlists.en.webp" alt="Playlists screen with the lists Quiet evening and Warm places"> | <img src="docs/images/favorites.en.webp" alt="Favorites screen with cameras and videos in separate groups"> |

### Your own videos

Choose a file or a folder from the TV or a USB drive. Local videos need no internet, and a playlist of them can take over when a camera goes offline.

<img src="docs/images/videos.en.webp" alt="My Videos screen with buttons to choose a folder or file and four local videos" width="100%">

### Clock, weather and forecast

Show the camera's local time, your own city and a forecast of three to seven days, or nothing at all. Forecasts come from the National Weather Service in the United States and from [Open-Meteo](https://open-meteo.com/) elsewhere.

<img src="docs/images/weather.en.webp" alt="Weather and clock settings with location, units, city search and seven-day forecast" width="100%">

### Settings that look after the screen

The information can change position every few minutes and fade when nobody touches the remote. This reduces how long anything stands still. It does not guarantee protection against burn-in.

| Playback | Screensaver and display care |
| --- | --- |
| <img src="docs/images/settings.en.webp" alt="Playback settings with camera rotation, video height, fit, transition and sound"> | <img src="docs/images/saver.en.webp" alt="Screensaver settings with overlay movement, hiding after inactivity and a daily window"> |

## Install

The signed test version **v0.3.0-preview.1** is on the [releases page](https://github.com/murilaiooo/openvista/releases/tag/v0.3.0-preview.1). It is an early preview, not a stable version.

1. Install the APK on an Android TV or Fire TV device.
2. Open **Cameras** and add a stream you are allowed to use, or open **My Videos** and choose a file or folder.
3. Pick a scene. Rotation, clock, sound and language are in **Settings**.

A build signed with a development key cannot be updated in place by the signed one. Back up your cameras and playlists first.

## Build from source

You need JDK 17 or later and the Android SDK (API 36). On Windows:

```powershell
.\gradlew.bat :player:assembleDebug
.\gradlew.bat :player:testDebugUnitTest :source-core:test :diagnostics:testDebugUnitTest
```

The APK is written to `player/build/outputs/apk/debug/`.

## How it is organised

| Folder | What it holds |
| --- | --- |
| `player/` | The app: Kotlin, native Android views and Media3 playback |
| `source-core/` | Reading and validating stream addresses and M3U lists |
| `diagnostics/` | Playback event journal |
| `scripts/` | Checks for the documentation and for the contents of a release |
| `docs/` | Decisions, architecture, design, tests and project status |

## Good to know

**Is it a screensaver?** It works as a normal app and also offers a system screensaver. Some TVs do not accept third-party screensavers or do not let them start on their own.

**Does it come with cameras?** No. You add your own, and you should only use streams you have permission to watch.

**Can I paste any video page?** No. It needs the direct address of an HLS or MPEG-DASH stream.

**Where is my data?** On the TV. Nothing is synchronised, so uninstalling the app or clearing its data erases your cameras, playlists and settings.

**Which languages?** English and Brazilian Portuguese.

## Status

Development preview. Automated tests and short sessions on one physical TV have been done; a 24-hour run and other TV models have not. Details are in [project status](docs/STATUS.md) and the [roadmap](docs/roadmap.md).

## Contributing and licence

See [CONTRIBUTING.md](CONTRIBUTING.md) and the [product decisions](docs/product/decisions.md). The code is under the [MIT License](LICENSE). The Inter typeface has its own licence in [licenses](licenses/Inter-OFL-1.1.txt).
