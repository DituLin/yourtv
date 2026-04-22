# YourTV Project Technical Stack

## Project Overview

YourTV is an Android IPTV/live streaming application supporting Android TV and mobile devices. It integrates features from multiple IPTV projects (my-tv, my-tv-0, my-tv-1, mytv-android, WebViewTVLive).

## Core Technology Stack

### Language & Build System
- **Language**: Kotlin 2.1.0
- **Build System**: Gradle 8.9.1 with Kotlin DSL
- **JDK**: Java 17 (compileOptions)
- **Min SDK**: 23 (Android 6.0)
- **Target SDK**: 35 (Android 15)

### Architecture Pattern
- **UI Framework**: Android Leanback (TV UI) + traditional Activity/Fragment
- **Architecture**: MVVM with ViewModel + LiveData
- **View Binding**: Enabled (`viewBinding = true`)
- **Coroutines**: Kotlinx Coroutines 1.8.1 for async operations

### Major Dependencies

#### Media Playback
- **Media3 ExoPlayer**: 1.5.1 (primary player)
  - `media3-exoplayer` - core player
  - `media3-exoplayer-hls` - HLS streaming
  - `media3-exoplayer-dash` - DASH streaming
  - `media3-exoplayer-rtsp` - RTSP protocol
  - `media3-datasource-okhttp` - OkHttp network datasource
  - `media3-datasource-rtmp` - RTMP streaming
- **Legacy ExoPlayer**: 2.19.1 (fallback)
- **FFmpeg Decoder**: Custom AAR (`lib-decoder-ffmpeg-release.aar`)
- **Tencent X5 WebView**: 44286 (for web video playback)

#### Networking
- **OkHttp**: 4.12.0
- **NanoHTTPD**: 2.3.1 (embedded HTTP server for local config)
- **Gson**: 2.11.0 (JSON serialization)

#### UI Components
- **AndroidX Activity/Fragment**: activity-ktx 1.10.1, fragment-ktx 1.8.7
- **RecyclerView**: 1.4.0
- **ConstraintLayout**: 2.2.1
- **Glide**: 4.16.0 (image loading)
- **AndroidX WebKit**: 1.13.0

#### Security & Crypto
- **AndroidX Security Crypto**: 1.0.0 (EncryptedSharedPreferences)
- **BouncyCastle**: bcprov-jdk15on 1.70

#### Utilities
- **ZXing**: 3.5.3 (QR code generation)
- **Lifecycle**: 2.8.7/2.9.0 (ViewModel, LiveData, Runtime)
- **Desugar JDK Libs**: 2.1.4 (Java 8+ API support on older Android)

## Project Structure

```
yourtv/
├── app/
│   ├── build.gradle.kts          # App module build config
│   ├── libs/
│   │   └── lib-decoder-ffmpeg-release.aar  # FFmpeg decoder
│   ├── proguard-rules.pro        # ProGuard rules
│   └── src/main/
│       ├── AndroidManifest.xml   # App manifest
│       ├── assets/
│       │   ├── webview_loading_blacklist.json
│       │   └ webview_player_impl.js
│       ├── java/
│       │   ├── com/horsenma/yourtv/   # Main package (active)
│       │   │   ├── data/              # Data models
│       │   │   │   ├── EPG.kt         # EPG data model
│       │   │   │   ├── Global.kt      # Global state
│       │   │   │   ├── Source.kt      # Source model
│       │   │   │   ├── SourceType.kt  # Source types
│       │   │   │   ├── TV.kt          # TV channel model
│       │   │   │   └ ReqSettings.kt   # Request models
│       │   │   │   └ RespSettings.kt  # Response models
│       │   │   ├── models/            # MVVM models
│       │   │   │   ├── EPGXmlParser.kt
│       │   │   │   ├── Sources.kt
│       │   │   │   ├── TVGroupModel.kt
│       │   │   │   ├── TVListModel.kt
│       │   │   │   ├── TVModel.kt
│       │   │   ├── requests/          # Network layer
│       │   │   │   ├── DnsCache.kt
│       │   │   │   ├── HttpClient.kt
│       │   │   │   ├── Tls12SocketFactory.kt
│       │   │   ├── MainActivity.kt    # Main entry
│       │   │   ├── MainViewModel.kt   # Main ViewModel
│       │   │   ├── PlayerFragment.kt  # Video player
│       │   │   ├── MenuFragment.kt    # Channel menu
│       │   │   ├── SettingFragment.kt # Settings UI
│       │   │   ├── ChannelFragment.kt # Channel display
│       │   │   ├── InfoFragment.kt    # Info overlay
│       │   │   ├── ProgramFragment.kt # EPG program
│       │   │   ├── SimpleServer.kt    # Local HTTP server
│       │   │   ├── UpdateManager.kt   # App update
│       │   │   ├── Utils.kt           # Utilities
│       │   │   ├── SP.kt              # SharedPreferences wrapper
│       │   │   ├── YourTVApplication.kt
│       │   │   └ YourTVExceptionHandler.kt
│       │   ├── com/horsenma/mytv1/    # Legacy package (WebView mode)
│       │   │   ├── MainActivity.kt    # WebView mode entry
│       │   │   ├── WebFragment.kt     # WebView player
│       │   │   └ ... (similar structure)
│       ├── res/
│       │   ├── raw/
│       │   │   ├── ahtv.js, gdtv.js   # Channel scripts
│       │   ├── drawable/              # Icons, banners
│       │   ├── layout/                # XML layouts
│       │   ├── xml/                   # Config XMLs
│       │   ├── values/                # Strings, themes
│       ├── res/raw/                   # JS channel scripts
├── build.gradle.kts                  # Root build config
├── settings.gradle.kts               # Project settings
├── gradle/
│   └ libs.versions.toml              # Dependency catalog
├── Makefile                          # Build scripts
├── .github/                          # GitHub templates
└── README.md                         # Documentation (Chinese)
```

## Key Features

1. **Multi-source IPTV**: Supports M3U/M3U8 playlists, custom sources
2. **WebView Video**: Tencent X5 WebView for web-based video sources
3. **EPG Support**: XML EPG parsing and display
4. **Android TV**: Leanback launcher support with TV-optimized UI
5. **Picture-in-Picture**: Mobile PiP mode support
6. **Source Encryption**: Custom encryption/decryption for source files
7. **Auto Update**: GitHub release-based update mechanism
8. **Boot Receiver**: Auto-start on device boot
9. **Local Server**: NanoHTTPD for remote configuration via QR code

## Data Flow

```
MainActivity → MainViewModel → TVGroupModel/TVListModel
                    ↓
              HttpClient (OkHttp)
                    ↓
              SourceDecoder (decrypt sources)
                    ↓
              PlayerFragment (Media3 ExoPlayer)
                    ↓
              EPGXmlParser (EPG data)
```

## Build Commands

```bash
# Debug build
./gradlew assembleDebug

# Release build (minified)
./gradlew assembleRelease

# Install via ADB
adb install app/build/outputs/apk/release/yourtv_v1.8.5.apk
```

## Notes

- Two activity modes: `yourtv.MainActivity` (ExoPlayer) and `mytv1.MainActivity` (WebView)
- Source files encrypted using custom algorithm (compatible with Tvbox)
- ProGuard enabled in release builds
- Core library desugaring for Java 8+ APIs on older devices