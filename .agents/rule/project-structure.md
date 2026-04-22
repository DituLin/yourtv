# YourTV Project Structure

## Directory Layout

```
yourtv/
│
├── .agents/rule/              # Project rules and documentation
│   ├── tech-stack.md          # Technology stack details
│   ├── project-structure.md   # This file
│
├── .github/
│   └ ISSUE_TEMPLATE/          # GitHub issue templates
│       ├── bug.yml
│       ├── fr.yml
│
├── app/                       # Main application module
│   ├── build.gradle.kts       # Module build configuration
│   ├── proguard-rules.pro     # ProGuard optimization rules
│   ├── libs/
│   │   └ lib-decoder-ffmpeg-release.aar  # FFmpeg hardware decoder
│   │
│   └── src/main/
│       ├── AndroidManifest.xml    # App configuration
│       │
│       ├── assets/                # Static assets
│       │   ├── webview_loading_blacklist.json
│       │   ├── webview_player_impl.js
│       │
│       ├── java/
│       │   │
│       │   ├── com/horsenma/yourtv/    # Primary package (ExoPlayer mode)
│       │   │   │
│       │   │   ├── data/               # Data layer
│       │   │   │   ├── EPG.kt          # EPG program guide model
│       │   │   │   ├── Global.kt       # Global singleton state
│       │   │   │   ├── ReleaseResponse.kt
│       │   │   │   ├── ReqSettings.kt
│       │   │   │   ├── ReqSources.kt
│       │   │   │   ├── RespSettings.kt
│       │   │   │   ├── Source.kt       # Video source model
│       │   │   │   ├── SourceType.kt   # Source type enum
│       │   │   │   ├── TV.kt           # TV channel model
│       │   │   │   │
│       │   │   ├── models/             # ViewModel layer
│       │   │   │   ├── EPGXmlParser.kt # EPG XML parser
│       │   │   │   ├── Sources.kt      # Source collection
│       │   │   │   ├── TVGroupModel.kt # Grouped channels model
│       │   │   │   ├── TVListModel.kt  # Channel list model
│       │   │   │   ├── TVModel.kt      # Single channel model
│       │   │   │   │
│       │   │   ├── requests/           # Network layer
│       │   │   │   ├── DnsCache.kt     # DNS caching
│       │   │   │   ├── HttpClient.kt   # HTTP client wrapper
│       │   │   │   ├── Tls12SocketFactory.kt
│       │   │   │   │
│       │   │   ├── MainActivity.kt     # Main entry point
│       │   │   ├── MainViewModel.kt    # Primary ViewModel
│       │   │   ├── YourTVApplication.kt # Application class
│       │   │   ├── YourTVExceptionHandler.kt
│       │   │   │
│       │   │   ├── PlayerFragment.kt   # ExoPlayer video playback
│       │   │   ├── MenuFragment.kt     # Channel selection menu
│       │   │   ├── ChannelFragment.kt  # Channel number overlay
│       │   │   ├── InfoFragment.kt     # Channel info overlay
│       │   │   ├── ProgramFragment.kt  # EPG program list
│       │   │   ├── SettingFragment.kt  # Settings panel
│       │   │   ├── LoadingFragment.kt  # Loading indicator
│       │   │   ├── ErrorFragment.kt    # Error display
│       │   │   ├── TimeFragment.kt     # Time display
│       │   │   ├── ConfirmationFragment.kt
│       │   │   ├── ModalFragment.kt
│       │   │   ├── SourceSelectFragment.kt # Source selector
│       │   │   ├── SourcesFragment.kt
│       │   │   │
│       │   │   ├── SimpleServer.kt     # Embedded HTTP server
│       │   │   ├── UpdateManager.kt    # Version update handler
│       │   │   ├── BootReceiver.kt     # Boot broadcast receiver
│       │   │   ├── UserVerificationHandler.kt
│       │   │   ├── UserInfo.kt
│       │   │   │
│       │   │   ├── Utils.kt            # Utility functions
│       │   │   ├── Ext.kt              # Extension functions
│       │   │   ├── SP.kt               # SharedPreferences wrapper
│       │   │   ├── PortUtil.kt
│       │   │   ├── QrCodeUtil.kt       # QR code generation
│       │   │   ├── ImageHelper.kt
│       │   │   ├── Logger.kt
│       │   │   ├── Response.kt
│       │   │   ├── SourceDecoder.kt    # Source decryption
│       │   │   ├── SourceEncoder.kt    # Source encryption
│       │   │   ├── SourcesAdapter.kt
│       │   │   ├── ProgramAdapter.kt
│       │   │   ├── GroupAdapter.kt     # RecyclerView adapters
│       │   │   ├── ListAdapter.kt
│       │   │   ├── InitializerProvider.kt
│       │   │   ├── DownGithubPrivate.kt
│       │   │   ├── TbsDebugActivity.kt
│       │   │   │
│       │   ├── com/horsenma/mytv1/     # Legacy WebView mode package
│       │   │   ├── MainActivity.kt     # WebView mode entry
│       │   │   ├── WebFragment.kt      # WebView player
│       │   │   ├── WebFragmentCallback.kt
│       │   │   └ ... (mirrors yourtv structure)
│       │   │
│       ├── res/
│       │   ├── drawable/               # App icons, banners
│       │   ├── layout/                 # XML layouts
│       │   ├── menu/                   # Menu resources
│       │   ├── raw/                    # Raw files (JS scripts)
│       │   │   ├── ahtv.js
│       │   │   ├── ahtv1.js
│       │   │   ├── ahtv2.js
│       │   │   ├── gdtv.js
│       │   │   └ ... (channel scripts)
│       │   ├── values/                 # Strings, colors, styles
│       │   ├── xml/                    # Config XMLs
│       │   │   ├── network.xml         # Network security config
│       │   │   ├── file_provider_paths.xml
│       │   │
│       └── res/                         # Additional resources
│
├── gradle/
│   ├── libs.versions.toml              # Version catalog
│   │
├── build.gradle.kts                    # Root build file
├── settings.gradle.kts                 # Project settings
├── gradle.properties                   # Gradle properties
├── local.properties                    # Local SDK path
│
├── Makefile                            # Build automation
├── .gitignore                          # Git ignore rules
├── LICENSE                             # License file
├── README.md                           # Chinese documentation
├── README.en.md                        # English documentation
│
└── screenshots/                        # App screenshots
    ├── appreciate.jpg
    ├── 527.jpg
    ├── 090901.jpg
    ├── 090902.jpg
```

## Key Files Summary

| File | Purpose |
|------|---------|
| `MainActivity.kt` | Main entry, handles UI, gestures, key events |
| `MainViewModel.kt` | MVVM ViewModel, manages channel data |
| `PlayerFragment.kt` | Media3 ExoPlayer video playback |
| `SimpleServer.kt` | NanoHTTPD server for remote config |
| `SP.kt` | SharedPreferences wrapper with encryption |
| `SourceDecoder.kt` | Decrypt encrypted source files |
| `HttpClient.kt` | OkHttp wrapper with DNS cache |
| `TVModel.kt` | Single channel state (LiveData) |
| `TVGroupModel.kt` | Channel grouping and navigation |
| `UpdateManager.kt` | GitHub release update checker |

## Package Separation

- **`com.horsenma.yourtv`**: Primary ExoPlayer-based IPTV mode
- **`com.horsenma.mytv1`**: Legacy WebView-based mode (Tencent X5)

Both packages share similar structure but different playback implementations.