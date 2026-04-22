# YourTV Project Guide

Project documentation and coding rules are located in `.agents/rule/` directory.

## Documentation Index

| File | Content |
|------|---------|
| [.agents/rule/README.md](.agents/rule/README.md) | Index and quick reference |
| [.agents/rule/tech-stack.md](.agents/rule/tech-stack.md) | Technology stack, dependencies |
| [.agents/rule/project-structure.md](.agents/rule/project-structure.md) | Directory layout |
| [.agents/rule/playback-mechanism.md](.agents/rule/playback-mechanism.md) | Playback implementation |
| [.agents/rule/source-origin.md](.agents/rule/source-origin.md) | Source origin and loading |

## Quick Start

1. Read `.agents/rule/tech-stack.md` for technology overview
2. Read `.agents/rule/project-structure.md` for codebase navigation
3. Read `.agents/rule/playback-mechanism.md` for playback flow
4. Check `app/build.gradle.kts` for dependency details
5. Check `gradle/libs.versions.toml` for version catalog

## Project Type

Android IPTV application supporting:
- Android TV (Leanback)
- Mobile devices
- Multiple video sources (M3U, WebView, RTMP, HLS, DASH)