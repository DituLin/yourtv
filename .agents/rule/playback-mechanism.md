# YourTV 播放电视资源实现机制

## 概述

YourTV 支持两种播放模式：
- **IPTV 模式**：使用 Media3 ExoPlayer 播放流媒体
- **WebView 模式**：使用腾讯 X5 WebView 播放网页视频

## 数据流架构

```
┌─────────────────────────────────────────────────────────────────┐
│                        源文件加载流程                              │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  1. 启动时加载                                                   │
│  ┌──────────────┐                                               │
│  │ StableSource │ ──→ 立即播放上次稳定频道                        │
│  │ (SP缓存)     │                                               │
│  └──────────────┘                                               │
│         ↓                                                       │
│  ┌──────────────┐     ┌──────────────┐     ┌──────────────┐     │
│  │ SourceCache  │ ──→ │ cacheFile    │ ──→ │ raw/channels │     │
│  │ (活跃源)     │     │ (本地缓存)   │     │ (默认源)     │     │
│  └──────────────┘     └──────────────┘     └──────────────┘     │
│                                                                 │
│  2. 源文件解析                                                   │
│  ┌──────────────┐                                               │
│  │ 源文件内容   │ ──→ SourceDecoder.decodeHexSource()            │
│  │ (加密/明文)  │     (AES/CBC/PKCS5 解密)                       │
│  └──────────────┘                                               │
│         ↓                                                       │
│  ┌──────────────┐                                               │
│  │ JSON 解析    │ ──→ List<TV> 频道列表                          │
│  │ (Gson)       │                                               │
│  └──────────────┘                                               │
│         ↓                                                       │
│  ┌──────────────┐                                               │
│  │ TVModel 创建 │ ──→ listModel / groupModel                     │
│  └──────────────┘                                               │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

## 核心数据模型

### TV (频道数据)

```kotlin
data class TV(
    val name: String,           // 频道名称
    val title: String,          // 显示标题
    val logo: String,           // Logo URL
    val uris: List<String>,     // 播放地址列表（多线路）
    val videoIndex: Int,        // 当前线路索引
    val headers: Map<String,String>, // HTTP headers
    val group: String,          // 分组名称
    val sourceType: SourceType, // 流类型
    val playerType: PlayerType, // IPTV/WEBVIEW
    val script: String?,        // WebView注入脚本
    val block: List<String>?,   // WebView屏蔽规则
    val selector: String?,      // WebView元素选择器
)
```

### SourceType (流类型)

```kotlin
enum class SourceType {
    UNKNOWN,      // 未识别
    HLS,          // .m3u8 (HTTP Live Streaming)
    DASH,         // .mpd (Dynamic Adaptive Streaming)
    RTSP,         // rtsp:// (Real Time Streaming Protocol)
    RTMP,         // rtmp:// (Real Time Messaging Protocol)
    RTP,          // rtp:// (Real-time Transport Protocol)
    PROGRESSIVE,  // 普通HTTP视频文件
}
```

### PlayerType (播放器类型)

```kotlin
enum class PlayerType {
    IPTV,     // ExoPlayer 播放
    WEBVIEW,  // WebView 播放
}
```

## IPTV 播放流程 (ExoPlayer)

### 1. MediaItem 创建

```kotlin
// TVModel.kt
fun getMediaItem(): MediaItem? {
    val url = getVideoUrl()  // 获取当前线路URL
    val uri = Uri.parse(url)
    
    // 根据URL后缀判断流类型
    sourceTypeList = when {
        path.endsWith(".m3u8") -> listOf(SourceType.HLS)
        path.endsWith(".mpd")  -> listOf(SourceType.DASH)
        scheme == "rtsp"       -> listOf(SourceType.RTSP)
        scheme == "rtmp"       -> listOf(SourceType.RTMP)
        else                   -> listOf(SourceType.HLS, SourceType.PROGRESSIVE)
    }
    
    // 设置 OkHttp DataSource (支持自定义 headers)
    val okHttpDataSource = OkHttpDataSource.Factory(HttpClient.okHttpClient)
    tv.headers?.forEach { (key, value) -> 
        okHttpDataSource.setDefaultRequestProperties(headers)
    }
    
    return MediaItem.fromUri(url)
}
```

### 2. MediaSource 创建

```kotlin
// TVModel.kt
fun getMediaSource(): MediaSource? {
    return when (getSourceTypeCurrent()) {
        HLS -> HlsMediaSource.Factory(httpDataSource)
                    .createMediaSource(mediaItem)
        
        DASH -> DashMediaSource.Factory(httpDataSource)
                    .createMediaSource(mediaItem)
        
        RTSP -> RtspMediaSource.Factory()
                    .setUserAgent(userAgent)
                    .createMediaSource(mediaItem)
        
        RTMP -> ProgressiveMediaSource.Factory(RtmpDataSource.Factory())
                    .createMediaSource(mediaItem)
        
        PROGRESSIVE -> ProgressiveMediaSource.Factory(httpDataSource)
                    .createMediaSource(mediaItem)
        
        else -> null
    }
}
```

### 3. ExoPlayer 配置

```kotlin
// PlayerFragment.kt
fun updatePlayer() {
    val renderersFactory = DefaultRenderersFactory(context)
    
    // 软解码/硬解码切换
    renderersFactory.setExtensionRendererMode(
        if (SP.softDecode) 
            EXTENSION_RENDERER_MODE_PREFER  // 优先软解
        else 
            EXTENSION_RENDERER_MODE_OFF     // 仅硬解
    )
    
    player = ExoPlayer.Builder(context)
        .setRenderersFactory(renderersFactory)
        .build()
    
    player.repeatMode = REPEAT_MODE_ALL  // 循环播放
    player.playWhenReady = true          // 自动播放
}
```

### 4. 播放执行

```kotlin
// PlayerFragment.kt
fun play(tvModel: TVModel) {
    this.tvModel = tvModel
    
    val mediaItem = tvModel.getMediaItem()
    val mediaSource = tvModel.getMediaSource()
    
    player?.setMediaSource(mediaSource)
    player?.prepare()
    
    // 监听播放状态
    player?.addListener(Player.Listener {
        onIsPlayingChanged { isPlaying ->
            if (isPlaying) {
                tvModel.setReady()
                saveStableSource(tvModel)  // 保存稳定源
            }
        }
        onPlayerError { error ->
            switchSource(tvModel)  // 自动切换线路
        }
    })
}
```

## WebView 播放流程 (腾讯 X5)

### 1. WebView 创建

```kotlin
// WebFragment.kt (mytv1 package)
fun onCreateView() {
    if (SP.useX5WebView && isX5Available()) {
        webView = X5WebView(context)  // 腾讯 X5
    } else {
        webView = AndroidWebView(context)  // 系统 WebView
    }
    
    webView.settings.javaScriptEnabled = true
    webView.settings.domStorageEnabled = true
}
```

### 2. 页面加载与脚本注入

```kotlin
// WebFragment.kt
fun play(tvModel: TVModel) {
    val url = tvModel.getVideoUrl()
    
    // 加载页面
    webView.loadUrl(url)
    
    // 注入自定义脚本
    webView.evaluateJavascript(tvModel.tv.script, null)
    
    // 设置 WebViewClient 处理加载完成
    webView.webViewClient = X5WebViewClient() {
        onPageFinished { 
            // 执行 started 脚本
            tvModel.tv.started?.let { 
                webView.evaluateJavascript(it, null)
            }
        }
    }
}
```

### 3. 广告屏蔽

```kotlin
// WebFragment.kt
fun shouldInterceptRequest(request: WebResourceRequest): WebResourceResponse? {
    val url = request.url.toString()
    
    // 检查屏蔽列表
    if (tvModel.tv.block?.any { url.contains(it) } == true) {
        return WebResourceResponse(null, null, ByteArrayInputStream(byteArrayOf()))
    }
    
    return null  // 不拦截
}
```

## 自动切换线路机制

### 触发条件

```kotlin
// PlayerFragment.kt
override fun onPlaybackStateChanged(state: Int) {
    when (state) {
        BUFFERING -> {
            // 缓冲超过阈值
            if (bufferingCount >= 5 || bufferingDuration >= 8000ms) {
                sourceUp()  // 切换线路
            }
        }
        
        ENDED -> {
            // 播放结束（直播不应结束）
            switchSource(tvModel)
        }
    }
}

override fun onPlayerError(error: PlaybackException) {
    // 播放错误
    switchSource(tvModel)
}
```

### 切换逻辑

```kotlin
// MainActivity.kt
fun sourceUp() {
    tvModel.nextVideo()           // 切换到下一个线路索引
    tvModel.confirmVideoIndex()   // 确认切换
    playerFragment.switchSource(tvModel)
}

// TVModel.kt
fun nextVideo(): Boolean {
    _videoIndex.value = (videoIndexValue + 1) % tv.uris.size
    return isLastVideo()
}
```

## 源文件加密/解密

### 加密格式

```
2423...数据...2324$#密钥#$...IV后13位
```

### 解密流程

```kotlin
// SourceDecoder.kt
fun decodeHexSource(hexSource: String): String? {
    if (hexSource.startsWith("2423")) {
        // 提取数据段
        val dataHex = content.substring(startIndex, endIndex)
        
        // 提取密钥 (位于 $# 和 #$ 之间)
        val keyBytes = rightPadding(keyStr.toByteArray(), '0', 16)
        
        // 提取 IV (最后13位)
        val ivBytes = rightPadding(ivStr.toByteArray(), '0', 16)
        
        // AES/CBC/PKCS5Padding 解密
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(ivBytes))
        
        return String(cipher.doFinal(hexToBytes(dataHex)))
    }
    return hexSource  // 未加密，直接返回
}
```

## 稳定源保存机制

```kotlin
// PlayerFragment.kt
fun saveStableSource(tvModel: TVModel) {
    val stableSource = StableSource(
        id = tvModel.tv.id,
        title = tvModel.tv.title,
        uris = tvModel.tv.uris,
        videoIndex = tvModel.tv.videoIndex,
        sourceType = tvModel.tv.sourceType.name,
        timestamp = System.currentTimeMillis()
    )
    SP.addStableSource(stableSource)
}

// 启动时立即播放
// MainViewModel.kt
fun init() {
    val stableSources = SP.getStableSources()
    if (stableSources.isNotEmpty()) {
        val latest = stableSources.maxByOrNull { it.timestamp }
        triggerPlay(TVModel(latest.toTV()))
    }
}
```

## EPG (节目指南) 加载

```kotlin
// MainViewModel.kt
fun updateEPG(url: String) {
    val response = HttpClient.okHttpClient.newCall(Request.Builder().url(url).build()).execute()
    
    // 解析 XML EPG
    val epgMap = EPGXmlParser().parse(response.body.byteStream())
    
    // 匹配频道
    for (tvModel in listModel) {
        val name = tvModel.tv.name.lowercase()
        for ((channelName, epgList) in epgMap) {
            if (name.contains(channelName, ignoreCase = true)) {
                tvModel.setEpg(epgList)
            }
        }
    }
}
```

## 关键类职责

| 类 | 职责 |
|---|------|
| `MainViewModel` | 频道数据管理、源加载、EPG更新 |
| `TVModel` | 单频道状态（LiveData）、MediaItem创建 |
| `TVGroupModel` | 频道分组、导航（上一个/下一个） |
| `PlayerFragment` | ExoPlayer播放、画中画、线路切换 |
| `WebFragment` | WebView播放、脚本注入、广告屏蔽 |
| `SourceDecoder` | AES解密加密源文件 |
| `SimpleServer` | 本地HTTP服务器（远程配置） |
| `SP` | SharedPreferences封装（加密存储） |

## 播放流程总结

```
启动 → 加载稳定源 → 立即播放
  ↓
加载频道列表（缓存/网络/默认）
  ↓
解析源文件（解密 → JSON → TV列表）
  ↓
用户选择频道 → TVModel.setReady()
  ↓
判断 playerType:
  ├─ IPTV → ExoPlayer.prepare(MediaSource)
  └─ WEBVIEW → WebView.loadUrl() + injectScript()
  ↓
播放监听:
  ├─ 成功 → saveStableSource()
  ├─ 错误 → sourceUp() 切换线路
  └─ 缓冲超时 → sourceUp() 切换线路
```