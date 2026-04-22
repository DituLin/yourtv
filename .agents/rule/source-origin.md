# YourTV 播放源来源机制

## 概述

播放源（频道列表）是 IPTV 应用的核心数据。YourTV 支持多种来源方式，确保用户能够获取和播放电视频道。

## 播放源来源途径

```
┌─────────────────────────────────────────────────────────────────────┐
│                        播放源来源优先级                               │
├─────────────────────────────────────────────────────────────────────┤
│                                                                     │
│  1. 稳定源 (StableSource)                                           │
│     └─→ SP.getStableSources() - 上次成功播放的频道缓存               │
│     └─→ 立即播放，无需等待加载                                       │
│                                                                     │
│  2. 活跃源缓存 (SourceCache)                                        │
│     └─→ SharedPreferences "SourceCache"                             │
│     └─→ 记录当前使用的源文件名和内容                                  │
│                                                                     │
│  3. 本地缓存文件 (cacheFile)                                        │
│     └─→ context.filesDir/cache_channels.txt                         │
│     └─→ 上次下载/导入的源文件                                        │
│                                                                     │
│  4. 内置默认源 (raw/channels.txt)                                   │
│     └─→ R.raw.channels - 编译时打包的默认频道列表                    │
│     └─→ 加密存储（HEX格式）                                          │
│                                                                     │
│  5. 网络下载源                                                       │
│     ├─→ Worker API: https://yourtv.horsenma.top/m3u/{filename}      │
│     ├─→ GitHub Private: 私有仓库 + Token                            │
│     ├─→ GitHub Public: raw.githubusercontent.com                   │
│     └─→ 用户自定义 URL                                               │
│                                                                     │
│  6. WebView 源 (webview://)                                         │
│     └─→ raw/webchannelsiniptv.txt                                   │
│     └─→ 网页视频源，需要 JS 注入播放                                  │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘
```

## 播放源格式

### 1. M3U/M3U8 格式（标准 IPTV）

```
#EXTM3U x-tvg-url="https://live.fanmingming.cn/e.xml"
#EXTINF:-1 tvg-name="CCTV1" tvg-logo="https://live.fanmingming.cn/tv/CCTV1.png" group-title="央视",CCTV1
http://xxx.xxx.xxx/hls/cctv1.m3u8
#EXTINF:-1 tvg-name="CCTV2" tvg-logo="..." group-title="央视",CCTV2
http://xxx.xxx.xxx/hls/cctv2.m3u8
```

**解析字段：**
- `tvg-name`: 频道名称（用于 EPG 匹配）
- `tvg-logo`: Logo 图片 URL
- `group-title`: 分组名称
- `x-tvg-url`: EPG XML 地址

### 2. WebView 格式（网页视频）

```
#EXTINF:-1 tvg-name="安徽卫视" group-title="卫视",安徽卫视
webview://https://www.ahtv.cn/live
```

**特殊处理：**
- URL 以 `webview://` 开头
- 使用腾讯 X5 WebView 加载页面
- 自动注入 JS 脚本提取视频

### 3. 加密 HEX 格式

```
242331343263633623242eda184e5b1cbae9878b...
```

**解密流程：**
- AES/CBC/PKCS5Padding 解密
- 密钥和 IV 嵌入在 HEX 数据中
- 解密后为 JSON 或 M3U 格式

### 4. JSON 格式（稳定源）

```json
[
  {
    "id": 123456,
    "name": "CCTV1",
    "title": "CCTV1",
    "group": "央视",
    "logo": "https://live.fanmingming.cn/tv/CCTV1.png",
    "uris": ["http://xxx.m3u8", "http://yyy.m3u8"],
    "videoIndex": 0,
    "sourceType": "HLS",
    "playerType": "IPTV"
  }
]
```

## 源加载流程详解

### 启动加载顺序

```kotlin
// MainViewModel.init()
fun init(context: Context) {
    // Step 1: 立即播放稳定源（无等待）
    val stableSources = SP.getStableSources()
    if (stableSources.isNotEmpty()) {
        val latest = stableSources.maxByOrNull { it.timestamp }
        triggerPlay(TVModel(latest.toTV()))  // 立即播放
    }
    
    // Step 2: 延迟5秒加载完整频道列表
    delay(5000)
    
    // 优先级：活跃源 → 本地缓存 → 默认源
    val filename = prefs.getString("active_source", null)
    if (filename != null) {
        loadActiveSource()  // 加载上次使用的源
    }
    
    if (!channelsLoaded && cacheFile.exists()) {
        tryStr2Channels(cacheFile.readText())  // 本地缓存
    }
    
    if (!channelsLoaded) {
        tryStr2Channels(R.raw.channels)  // 内置默认
    }
}
```

### 网络下载流程

```kotlin
// MainViewModel.importFromUrl()
suspend fun importFromUrl(url: String) {
    // 1. 检查缓存（24小时有效）
    if (cachedContent != null && cacheTime < 24h) {
        tryStr2Channels(cachedContent)
        return
    }
    
    // 2. 下载源文件
    val result = DownGithubPrivate.download(context, url)
    
    // 3. 解密（如果是 HEX 格式）
    val content = if (isHex) {
        SourceDecoder.decodeHexSource(rawContent)
    } else {
        rawContent
    }
    
    // 4. 解析频道
    tryStr2Channels(content)
    
    // 5. 缓存到本地
    cacheFile.writeText(encryptedContent)
    prefs.putString("cache_$filename", content)
}
```

### 下载源优先级

```kotlin
// DownGithubPrivate.download()
suspend fun download(url: String): Result<String> {
    // 1. Worker API（最快）
    if (!url.startsWith("http")) {
        val content = downloadWorkerFile(apiKey, fileName)
        if (content != null) return Result.success(content)
    }
    
    // 2. GitHub Private（需要 Token）
    if (isPrivateRepo) {
        val downloadUrl = fetchDownloadUrl(apiUrl, token)
        return downloadFile(downloadUrl)
    }
    
    // 3. GitHub Public / 自定义 URL
    return downloadFile(url)
    
    // 4. SOCKS 代理（备用）
    if (allFailed && proxyInfo != null) {
        return trySocksProxyDownload(url, proxyInfo)
    }
}
```

## 内置源文件

| 文件 | 内容 | 格式 |
|------|------|------|
| `raw/channels.txt` | 默认 IPTV 频道列表 | 加密 HEX |
| `raw/rawstablesource.txt` | 备用稳定源 | JSON |
| `raw/webchannelsiniptv.txt` | WebView 频道 | 加密 HEX |
| `raw/sources.txt` | 源地址列表 | 加密 HEX |
| `raw/github_private.txt` | GitHub Token + 代理配置 | 加密 HEX |
| `raw/cloudflare.txt` | Cloudflare 配置 | 加密 HEX |

## 远程配置方式

### 1. SimpleServer（本地 HTTP 服务）

```kotlin
// SimpleServer.kt - NanoHTTPD 在端口 9978 启动
class SimpleServer : NanoHTTPD(9978) {
    override fun serve(session: IHTTPSession): Response {
        when (session.uri) {
            "/api/settings" -> handleSettings()      // 获取当前配置
            "/api/sources" -> handleSources()        // 获取源列表
            "/api/import-text" -> handleImportText() // 导入文本
            "/api/import-uri" -> handleImportUri()   // 导入 URL
        }
    }
}
```

**使用方式：**
- 扫描二维码获取本地 IP + 端口
- 通过浏览器访问 `http://{ip}:9978`
- 上传/编辑频道列表

### 2. 用户手动导入

```kotlin
// 支持的导入方式
fun importFromUri(uri: Uri) {
    when (uri.scheme) {
        "file" -> importFromFile(uri.toFile())
        "http", "https" -> importFromUrl(uri.toString())
    }
}
```

## 播放源数据结构

### TV 数据模型

```kotlin
data class TV(
    val name: String,              // 频道标识名
    val title: String,             // 显示名称
    val group: String,             // 分组（央视/卫视/地方等）
    val logo: String,              // Logo URL
    val uris: List<String>,        // 多线路播放地址
    val videoIndex: Int,           // 当前线路索引
    val headers: Map<String,String>, // HTTP Headers
    val sourceType: SourceType,    // 流类型
    val playerType: PlayerType,    // IPTV/WEBVIEW
    val block: List<String>?,      // WebView 广告屏蔽
    val script: String?,           // WebView 注入脚本
)
```

### 多线路机制

```kotlin
// uris 数组存储多个播放地址
val uris = [
    "http://server1.m3u8",  // 线路 1
    "http://server2.m3u8",  // 线路 2
    "http://server3.m3u8",  // 线路 3
]

// 播放失败时自动切换
fun sourceUp() {
    videoIndex = (videoIndex + 1) % uris.size
    play(uris[videoIndex])
}
```

## 源加密机制

### 加密流程

```kotlin
// SourceEncoder.encodeJsonSource()
fun encode(content: String): String {
    // 1. 生成密钥和 IV
    val key = generateKey()
    val iv = generateIV()
    
    // 2. AES 加密
    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
    cipher.init(ENCRYPT_MODE, keySpec, ivSpec)
    val encrypted = cipher.doFinal(content.toByteArray())
    
    // 3. 组装格式
    // 2423 + encrypted_hex + 2324 + $# + key + #$ + iv_suffix
    return "2423${hex(encrypted)}2324$#${key}#$${iv.takeLast(13)}"
}
```

### 解密流程

```kotlin
// SourceDecoder.decodeHexSource()
fun decode(hexSource: String): String? {
    if (!hexSource.startsWith("2423")) return hexSource  // 未加密
    
    // 1. 提取数据段
    val dataHex = hexSource.substring(startIndex, endIndex)
    
    // 2. 提取密钥
    val key = hexSource.substringBetween("$#", "#$")
    
    // 3. 提取 IV
    val iv = hexSource.takeLast(13)
    
    // 4. AES 解密
    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
    cipher.init(DECRYPT_MODE, keySpec, ivSpec)
    return String(cipher.doFinal(hexToBytes(dataHex)))
}
```

## 源来源总结

| 来源 | 加载时机 | 存储位置 | 特点 |
|------|----------|----------|------|
| StableSource | 启动立即 | SP（加密） | 上次成功播放 |
| SourceCache | 启动延迟 | SharedPreferences | 当前活跃源 |
| cacheFile | 启动延迟 | filesDir | 本地缓存 |
| raw/channels | 无其他源时 | APK 内置 | 默认频道 |
| Worker API | 用户导入 | 网络 | 快速下载 |
| GitHub | 用户导入 | 网络 | 私有/公开仓库 |
| 自定义 URL | 用户导入 | 网络 | 用户指定 |
| WebView 源 | 混合加载 | raw/webchannels | 网页视频 |

## 外部源获取建议

1. **开源社区**：[fanmingming/live](https://github.com/fanmingming/live) 提供免费 IPTV 源
2. **自建源**：使用 M3U 格式自定义频道列表
3. **付费源**：部分运营商提供稳定 IPTV 源
4. **WebView 源**：各大电视台官网直播页面