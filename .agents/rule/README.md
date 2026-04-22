# YourTV Project Rules Index

This directory contains project documentation and coding rules.

## Documents

- [tech-stack.md](tech-stack.md) - Technology stack, dependencies, and build configuration
- [project-structure.md](project-structure.md) - Directory layout and file organization
- [playback-mechanism.md](playback-mechanism.md) - TV resource playback implementation mechanism
- [source-origin.md](source-origin.md) - Playback source origin and loading mechanism

## Quick Reference

### Build
```bash
./gradlew assembleDebug    # Debug APK
./gradlew assembleRelease  # Release APK (minified)
```

### Key Technologies
- Kotlin 2.1.0 + Gradle 8.9.1
- Media3 ExoPlayer 1.5.1
- MVVM architecture with ViewModel + LiveData
- AndroidX + Leanback (TV UI)

### Primary Packages
- `com.horsenma.yourtv` - ExoPlayer mode (main)
- `com.horsenma.mytv1` - WebView mode (legacy)