# Stable HD TV Playback Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Build a resilient IPTV playback pipeline that can keep HD public TV channels playable with minimal manual source updates.

**Architecture:** Add a source registry and health-scored route selection layer between raw M3U/JSON inputs and `TVModel`. The app should play from cached known-good endpoints immediately, refresh source snapshots in the background, and feed playback failures back into endpoint scoring before switching routes.

**Tech Stack:** Kotlin, Android TV, Media3 ExoPlayer, OkHttp, Coroutines, Gson, existing encrypted source cache.

---

## Current Findings

1. `MainViewModel.importFromUrl()` computes cache time but does not enforce it when cached content exists. `app/src/main/java/com/horsenma/yourtv/MainViewModel.kt:424-486` can keep using stale resources forever unless `forceDownload` is passed.

2. `PlayerFragment.switchSource()` replaces `TVModel.getMediaSource()` for `.m3u8` URLs with `DefaultHttpDataSource.Factory()`. `app/src/main/java/com/horsenma/yourtv/PlayerFragment.kt:905-916` loses custom headers, OkHttp DNS cache, proxy behavior, and TLS handling.

3. `PlayerFragment.play()` may create a plain `ExoPlayer` when `player == null`. `app/src/main/java/com/horsenma/yourtv/PlayerFragment.kt:1092-1112` bypasses `updatePlayer()`, so renderer selection, repeat mode, and the main playback listener are not consistently installed after WebView-to-IPTV transitions.

4. Stable source persistence stores only the current URL but keeps the original `videoIndex`. `app/src/main/java/com/horsenma/yourtv/PlayerFragment.kt:802-814` saves `uris = listOf(currentUrl)` with `videoIndex = tvModel.videoIndexValue`, which can later point outside the saved URI list or map to a different URL after a source refresh.

5. The latest stable source can be overwritten during channel-list parsing. `MainViewModel.init()` sets a current stable model early, but `TVGroupModel.getCurrent()` returns `null` until the group list has at least three groups (`app/src/main/java/com/horsenma/yourtv/models/TVGroupModel.kt:131-138`). Then `str2Channels()` may set the first parsed channel as current (`app/src/main/java/com/horsenma/yourtv/MainViewModel.kt:1027-1040`).

6. `HttpClient` trusts all certificates and hostnames. `app/src/main/java/com/horsenma/yourtv/requests/HttpClient.kt:61-90` reduces security and makes network failures harder to reason about.

7. `DnsCache` never expires entries. `app/src/main/java/com/horsenma/yourtv/requests/DnsCache.kt:18-39` can pin dead CDN/IPTV addresses after DNS rotation.

8. Public GitHub/raw download paths are inconsistent. `Utils.getUrls()` creates GitHub mirror candidates for EPG/logo URLs, but `DownGithubPrivate.download()` usually calls `downloadFile(context, listOf(url), ...)` for public URLs (`app/src/main/java/com/horsenma/yourtv/DownGithubPrivate.kt:84-99`), so source imports still depend on direct GitHub availability.

9. Auto-switch defaults to disabled (`SP.DEFAULT_AUTO_SWITCH_SOURCE = false`), so the recovery code is not active for most first-run users.

10. Dependencies include legacy ExoPlayer plus multiple Media3 versions. `app/build.gradle.kts` and `gradle/libs.versions.toml` currently include Media3 1.5.1, Media3 1.1.1 aliases, and legacy ExoPlayer 2.19.1. The build succeeds, but the dependency graph should be simplified before player work.

## External Source Strategy

Use external sources as inputs to a health-scored registry, not as hard-coded playback truth.

- Metadata and public stream discovery: `iptv-org` exposes playlist and JSON APIs, including `https://iptv-org.github.io/iptv/index.m3u` and `https://iptv-org.github.io/api/streams.json`.
- EPG and logos: `fanmingming/live` provides direct-access logo and EPG endpoints, including `https://live.fanmingming.cn/e.xml` and `https://live.fanmingming.cn/tv/{name}.png`.
- Distribution for China networks: keep app-owned Worker/R2 or another mainland-reachable cache as the primary source snapshot endpoint. GitHub and GitHub Pages should be upstreams for backend refresh, not the Android client path of last resort.
- Legal boundary: prefer official broadcaster pages, public APIs, user-provided subscriptions, and repositories that document public availability. Do not ship private, paid, or account-bound stream URLs in the APK.

## Task 0: Baseline And Build Hygiene

**Files:**
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/build.gradle.kts`
- Modify: `gradle/libs.versions.toml`

**Steps:**

1. Fix local build instructions so `JAVA_HOME` points to a valid JBR/JDK 17 path.
2. Remove the ignored `package="com.horsenma.yourtv"` from `AndroidManifest.xml`.
3. Remove duplicate `READ_EXTERNAL_STORAGE` declaration.
4. Remove redundant Media3 1.1.1 aliases and legacy ExoPlayer unless a concrete fallback still uses them.
5. Run:

```bash
./gradlew :app:compileDebugKotlin
./gradlew :app:assembleDebug
```

Expected: build succeeds with no manifest warnings related to package or duplicate permission.

## Task 1: Source Registry Data Model

**Files:**
- Create: `app/src/main/java/com/horsenma/yourtv/data/StreamEndpoint.kt`
- Create: `app/src/main/java/com/horsenma/yourtv/models/SourceRegistry.kt`
- Modify: `app/src/main/java/com/horsenma/yourtv/data/TV.kt`

**Design:**

Add a normalized endpoint layer:

```kotlin
data class StreamEndpoint(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val quality: String? = null,
    val origin: String,
    val lastCheckedAt: Long = 0L,
    val lastSuccessAt: Long = 0L,
    val failureCount: Int = 0,
    val averageStartupMs: Long? = null,
    val score: Int = 0
)
```

Keep `TV.uris` for compatibility, but let registry logic own endpoint ordering and health metadata.

## Task 2: Unified Source Fetching

**Files:**
- Modify: `app/src/main/java/com/horsenma/yourtv/DownGithubPrivate.kt`
- Modify: `app/src/main/java/com/horsenma/yourtv/Utils.kt`
- Modify: `app/src/main/java/com/horsenma/yourtv/MainViewModel.kt`

**Steps:**

1. Change public GitHub/raw download to pass `Utils.getUrls(url)` into `downloadFile()`.
2. Add app-owned snapshot URLs before GitHub mirrors.
3. Keep stale cached content usable for instant startup, but always launch a background refresh when TTL expires.
4. Replace the hard 24-hour "use cache and return" behavior with stale-while-revalidate:

```kotlin
if (cachedContent != null && cacheCodeFile.exists()) {
    parseCachedNow()
    if (forceDownload || isCacheExpired(cacheTime)) {
        refreshInBackground(url, filename)
    }
    return
}
```

5. Store source snapshot metadata: provider, fetchedAt, endpoint count, and parser version.

## Task 3: Health Check Pipeline

**Files:**
- Create: `app/src/main/java/com/horsenma/yourtv/models/StreamHealthChecker.kt`
- Create: `app/src/main/java/com/horsenma/yourtv/models/StreamScore.kt`
- Modify: `app/src/main/java/com/horsenma/yourtv/MainViewModel.kt`

**Checks:**

1. For HLS, fetch the playlist and the first media segment or variant playlist.
2. Measure DNS/connect/TTFB/playlist parse time where practical.
3. Detect likely resolution from HLS variant metadata or existing `SourceSelectFragment.fetchResolution()`.
4. Limit concurrency to avoid hammering public sources.
5. Persist health results in SharedPreferences or a small JSON file in `filesDir`.

**Scoring:**

Prefer endpoints with recent success, HD quality, low startup time, matching user network preference, and no recent playback failures.

## Task 4: Route Selection And Stable Source Fixes

**Files:**
- Create: `app/src/main/java/com/horsenma/yourtv/models/StreamRouteSelector.kt`
- Modify: `app/src/main/java/com/horsenma/yourtv/PlayerFragment.kt`
- Modify: `app/src/main/java/com/horsenma/yourtv/models/TVModel.kt`
- Modify: `app/src/main/java/com/horsenma/yourtv/SP.kt`

**Steps:**

1. Replace index-only switching with `StreamRouteSelector.next(tvModel, reason)`.
2. Save stable sources with `uris = listOf(currentUrl)` and `videoIndex = 0`.
3. When applying a stable source to a channel, apply the saved URL and headers, not only `videoIndex`.
4. Extend stable source TTL from 7 days to a longer period, but demote stale entries through health checks instead of deleting them blindly.
5. Enable auto-switch by default after the selector is reliable.

## Task 5: Player Buffer And Error Policy

**Files:**
- Modify: `app/src/main/java/com/horsenma/yourtv/PlayerFragment.kt`
- Modify: `app/src/main/java/com/horsenma/yourtv/models/TVModel.kt`
- Modify: `app/src/main/java/com/horsenma/yourtv/requests/HttpClient.kt`

**Steps:**

1. Build all IPTV players through `updatePlayer()` or one shared `createPlayer()` path.
2. Add Media3 `DefaultLoadControl.Builder.setBufferDurationsMs()` with conservative live-TV defaults.
3. Use `OkHttpDataSource.Factory(HttpClient.okHttpClient)` for HLS in both initial play and switchSource.
4. Treat `Player.STATE_BUFFERING` plus actual buffered position/elapsed time as evidence, but avoid switching solely because `playWhenReady` is true.
5. Feed `PlaybackException`, repeated buffering, and startup timeout into endpoint health.
6. Keep WebView and IPTV player lifecycles separate enough that one mode cannot leave the other with a half-initialized player.

## Task 6: DNS, TLS, And Network Resilience

**Files:**
- Modify: `app/src/main/java/com/horsenma/yourtv/requests/DnsCache.kt`
- Modify: `app/src/main/java/com/horsenma/yourtv/requests/HttpClient.kt`
- Modify: `app/src/main/java/com/horsenma/yourtv/DownGithubPrivate.kt`

**Steps:**

1. Add TTL to DNS cache and evict entries after network failures.
2. Remove global trust-all TLS by default. Keep an explicit unsafe mode only if absolutely needed for user-imported legacy streams.
3. Create separate OkHttp clients for source metadata and stream playback if their timeout/proxy/TLS needs differ.
4. Avoid global `Authenticator.setDefault()` for SOCKS credentials; scope proxy auth where possible.

## Task 7: UX And Controls

**Files:**
- Modify: `app/src/main/java/com/horsenma/yourtv/SettingFragment.kt`
- Modify: `app/src/main/java/com/horsenma/yourtv/SourceSelectFragment.kt`
- Modify: `app/src/main/res/values/strings.xml`

**User-facing behavior:**

1. Add "Prefer HD", "Prefer stable", and "Refresh sources now" settings.
2. Show endpoint health in the source selector: quality, last success, recent failures.
3. When playback fails, show concise status such as "Trying backup route 2/6" instead of only a generic play error.
4. Keep QR/import flows, but treat imported subscriptions as providers that can be refreshed and scored.

## Task 8: Tests

**Files:**
- Create: `app/src/test/java/com/horsenma/yourtv/models/M3UParserTest.kt`
- Create: `app/src/test/java/com/horsenma/yourtv/models/StreamRouteSelectorTest.kt`
- Create: `app/src/test/java/com/horsenma/yourtv/models/StableSourceTest.kt`

**Coverage:**

1. M3U parser keeps multiple URLs per channel, headers, `x-tvg-url`, and WebView entries.
2. Stale cache is parsed immediately and background refresh is triggered when expired.
3. Stable source round-trip uses the saved URL with `videoIndex = 0`.
4. Route selector demotes failed endpoints and prefers recent HD success.
5. GitHub/raw URLs expand through mirror candidates.

Run:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:compileDebugKotlin
```

## Task 9: Rollout

**Steps:**

1. First release source fetching and cache refresh without changing playback.
2. Then enable health checks and source selector behind a setting.
3. Finally enable auto-switch by default after internal testing on Android TV and mobile.
4. Track anonymized local-only counters in logs first: startup time, switch count, buffering events, endpoint chosen, and source provider.

## References

- Android Media3 `ExoPlayer` component model and custom `LoadControl`: https://developer.android.com/reference/androidx/media3/exoplayer/ExoPlayer
- Android Media3 `DefaultLoadControl.Builder.setBufferDurationsMs()`: https://developer.android.com/reference/androidx/media3/exoplayer/DefaultLoadControl.Builder
- iptv-org playlists and legal notes: https://github.com/iptv-org/iptv
- iptv-org API streams metadata: https://github.com/iptv-org/api
- fanmingming live EPG/logo endpoints: https://live.fanmingming.com/
