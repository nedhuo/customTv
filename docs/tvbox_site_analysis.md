# TVBox 站点解析分析文档

## 概述

本文档分析 TVBox 配置文件（memo.json）的数据结构，评估各类站点的解析难度，并提供实现建议。

---

## 一、配置文件结构

TVBox 配置文件是一个 JSON 格式文件，包含以下主要字段：

| 字段 | 类型 | 用途 | 必需 |
|------|------|------|------|
| `sites` | Array | 视频源站点列表 | ✅ |
| `parses` | Array | 解析接口（解析播放地址） | ❌ |
| `lives` | Array | 直播源配置 | ❌ |
| `spider` | String | 核心爬虫 jar 包地址 | ❌ |
| `wallpaper` | String | 壁纸 API 地址 | ❌ |
| `doh` | Array | DNS over HTTPS 配置 | ❌ |
| `rules` | Array | 播放链接过滤规则（去广告） | ❌ |

---

## 二、站点（sites）数据结构

### 2.1 站点字段说明

```json
{
    "key": "lzzy",              // 唯一标识符
    "name": "量子┃资源",         // 显示名称
    "type": 1,                  // 站点类型（关键字段）
    "api": "http://...",        // API 地址或爬虫类名
    "searchable": 1,            // 是否支持搜索 (0/1)
    "quickSearch": 1,           // 是否支持快速搜索 (0/1)
    "filterable": 1,            // 是否支持筛选 (0/1)
    "changeable": 1,            // 是否支持切换 (0/1)
    "playerType": 1,            // 播放器类型
    "ext": "...",               // 扩展参数（通常是 Base64 编码）
    "jar": "http://...;md5;...",// 远程 jar 包地址（含 MD5 校验）
    "categories": [...]         // 分类列表（部分站点）
}
```

### 2.2 站点类型（type）分类

| type 值 | 类型名称 | 说明 |
|---------|----------|------|
| 0 | 直播源 | 直播频道列表 |
| 1 | CMS API | 标准 CMS 资源站接口 |
| 3 | Spider | 自定义爬虫站点 |

---

## 三、站点类型详细分析

### 3.1 type: 1 - CMS API 站点

#### 数据示例

```json
{
    "key": "lzzy",
    "name": "量子┃资源",
    "type": 1,
    "api": "http://cj.lziapi.com/api.php/provide/vod/",
    "searchable": 1,
    "quickSearch": 1,
    "filterable": 1,
    "playurl": "json:http://110.42.3.99:880/rmm.php/?url=",
    "categories": ["国产剧","国产动漫","泰国剧","台湾剧","香港剧","欧美剧","韩国剧","日本剧","动漫","体育","剧情片","动作片","爱情片","喜剧片"]
}
```

#### 配置文件中的 CMS 站点

| key | 名称 | API 地址 |
|-----|------|----------|
| lzzy | 量子资源 | http://cj.lziapi.com/api.php/provide/vod/ |
| ffzy | 非凡资源 | http://cj.ffzyapi.com/api.php/provide/vod/ |
| bfzy | 暴风资源 | https://bfzyapi.com/api.php/provide/vod/?ac=list |

#### API 接口规范

CMS 站点遵循标准的影视 CMS API 规范：

```
# 获取分类列表
GET {api}?ac=list

# 获取视频列表（按分类）
GET {api}?ac=videolist&t={分类ID}&pg={页码}

# 获取视频详情
GET {api}?ac=detail&ids={视频ID}

# 搜索视频
GET {api}?ac=videolist&wd={关键词}&pg={页码}
```

#### 响应格式

```json
{
    "code": 1,
    "msg": "数据列表",
    "page": 1,
    "pagecount": 999,
    "limit": "20",
    "total": 19980,
    "class": [
        {"type_id": 1, "type_name": "电影"},
        {"type_id": 2, "type_name": "电视剧"}
    ],
    "list": [
        {
            "vod_id": 12345,
            "vod_name": "视频标题",
            "vod_pic": "http://...",
            "vod_remarks": "更新至第10集",
            "vod_play_from": "量子云",
            "vod_play_url": "第01集$http://...#第02集$http://..."
        }
    ]
}
```

#### 实现难度：⭐ 低

- **当前状态**：✅ 已实现
- **实现类**：`CmsJsonParsingStrategy`
- **说明**：项目已完全支持 CMS API 格式解析

---

### 3.2 type: 3 - Spider 站点

Spider 站点分为两种子类型：

#### 3.2.1 csp_xxx 格式（Java/Kotlin 爬虫）

##### 数据示例

```json
{
    "key": "nmys",
    "name": "柠檬┃影视",
    "type": 3,
    "api": "csp_Nmvod",
    "searchable": 1,
    "quickSearch": 1,
    "changeable": 1,
    "playerType": 2,
    "ext": "eaHR0cHM6Ly92aXAud3dnei5jbjo1MjAwL25tcGxheS93ZWJjbG91ZC9yZWxheS5waHA/dXJsPQ==",
    "jar": "http://m1839732.ca.caoni.ru/8/meow.php;md5;CC57F10CB80E1BC9DF179A6129BD07B3"
}
```

##### ext 字段解码

ext 字段通常是 Base64 编码的配置参数：

```
编码前缀 + Base64(URL或配置)

示例：
ext: "eaHR0cHM6Ly92aXAud3dnei5jbjo1MjAwLy4uLg=="
     ↓ 跳过首字符 'e'，解码剩余部分
解码: "https://vip.wwgz.cn:5200/nmplay/webcloud/relay.php?url="
```

##### jar 字段格式

```
jar: "{URL};{校验方式};{校验值}"

示例：
jar: "http://m1839732.ca.caoni.ru/8/meow.php;md5;CC57F10CB80E1BC9DF179A6129BD07B3"
     ↓ 分解
URL: http://m1839732.ca.caoni.ru/8/meow.php
校验方式: md5
校验值: CC57F10CB80E1BC9DF179A6129BD07B3
```

##### 配置文件中的 csp 站点（部分）

| api | 名称示例 | 数量 |
|-----|----------|------|
| csp_TTian | 天天影视、热播影视、追剧影视 | 3 |
| csp_Xdai | 好看影视、西瓜影视 | 2 |
| csp_XBPQ | 七新影视、TVB影视、黑狐影视等 | 6 |
| csp_XYQHiker | 素白影视、鸭奈影视、影港磁力 | 3 |
| csp_Bili | 哔哩合集、哔哩歌曲、明星MV等 | 5 |
| 其他 | ... | ~30 |

##### Spider 接口标准

TVBox 定义了标准的 Spider 接口，所有 csp 爬虫必须实现：

```java
public interface Spider {
    // 初始化
    void init(Context context, String extend);
    
    // 获取首页内容（分类列表 + 推荐视频）
    String homeContent(boolean filter);
    
    // 获取首页视频列表
    String homeVideoContent();
    
    // 获取分类内容
    String categoryContent(String tid, String pg, boolean filter, HashMap<String, String> extend);
    
    // 获取详情页
    String detailContent(List<String> ids);
    
    // 获取播放信息
    String playerContent(String flag, String id, List<String> vipFlags);
    
    // 搜索
    String searchContent(String key, boolean quick);
    
    // 搜索（分页）
    String searchContent(String key, boolean quick, String pg);
}
```

##### 实现难度：⭐⭐⭐⭐⭐ 高

**技术难点**：

1. **动态类加载**
   - 下载远程 jar/dex 文件
   - 使用 DexClassLoader 加载
   - 反射获取 Spider 类实例

2. **安全性问题**
   - 执行未知远程代码
   - 需要沙箱隔离
   - 权限控制

3. **兼容性问题**
   - 不同版本的 Spider 接口
   - Android 版本兼容性
   - 混淆代码处理

---

#### 3.2.2 MJS_xxx 格式（JavaScript 爬虫）

##### 数据示例

```json
{
    "key": "xcys",
    "name": "星辰┃影视",
    "type": 3,
    "api": "http://www.meowtv.cn/js/drpy2.min.js",
    "searchable": 1,
    "quickSearch": 1,
    "filterable": 1,
    "ext": "http://www.meowtv.cn/js/meow.php?file=xcys"
}
```

##### 配置文件中的 MJS 站点

| api | 名称 |
|-----|------|
| MJS_xcys | 星辰影视 |
| MJS_qysp | 奇艺视频 |
| MJS_txsp | 腾讯视频 |
| MJS_yksp | 优酷视频 |
| MJS_mgsp | 芒果视频 |
| MJS_sgys | 搜狗视频 |
| MJS_ntdm | 柠桐动漫 |
| MJS_hyzb | 虎牙直播 |
| MJS_blzb | 哔哩直播 |
| 其他 | ... |

##### drpy2 引擎说明

drpy2 是一个用 JavaScript 编写的爬虫引擎，需要 JS 运行时环境执行。

**工作流程**：
```
1. 下载 drpy2.min.js 引擎
2. 下载站点配置 JS（ext 字段）
3. JS 引擎执行爬虫脚本
4. 返回 JSON 格式数据
```

##### 实现难度：⭐⭐⭐⭐ 中高

**技术难点**：

1. **JS 引擎集成**
   - Rhino（Java 实现）
   - QuickJS（C 实现，需 JNI）
   - WebView（性能较差）

2. **drpy2 运行时**
   - 实现 fetch/request 网络请求
   - 实现 DOM 解析功能
   - JS 与 Kotlin 互调

---

## 四、其他配置字段分析

### 4.1 parses（解析接口）

```json
{
    "parses": [
        {"name": "Webs聚合", "type": 3, "url": "Web"},
        {"name": "Json聚合", "type": 3, "url": "Demo"},
        {"name": "MeowTV1", "type": 0, "url": "https://bd.jx.cn/?url="},
        {"name": "MeowTV2", "type": 0, "url": "https://jx.m3u8.tv/jiexi/?url="},
        {"name": "MeowTV3", "type": 0, "url": "https://player.mrgaocloud.com/player/?url="}
    ]
}
```

**用途**：当视频播放地址是加密的或需要二次解析时，使用这些解析接口。

**类型**：
- type: 0 - Web 解析（返回可播放链接）
- type: 3 - 聚合解析（自动选择最佳解析）

### 4.2 lives（直播源）

```json
{
    "lives": [
        {
            "name": "直播",
            "type": 0,
            "playerType": 1,
            "url": "http://meowtv.top/zb",
            "ua": "okhttp/3.15",
            "epg": "http://epg.112114.xyz/?ch={name}&date={date}",
            "logo": "https://epg.112114.xyz/logo/{name}.png"
        }
    ]
}
```

**字段说明**：
- url: 直播源地址（m3u/txt 格式）
- epg: 电子节目单 API
- logo: 频道 logo API

### 4.3 rules（播放规则）

```json
{
    "rules": [
        {
            "name": "lz",
            "hosts": ["vip.lz", "hd.lz", "v.cdnlz", "yzzy1.play"],
            "regex": ["18.5333", "19.52", "18.6666"]
        }
    ]
}
```

**用途**：用于过滤播放链接中的广告片段。

**工作原理**：
1. 匹配 hosts 中的域名
2. 使用 regex 规则过滤 m3u8 中的广告片段

---

## 五、实现难度总结

| 类型 | 子类型 | 站点数量 | 难度 | 当前状态 | 优先级 |
|------|--------|----------|------|----------|--------|
| type: 1 | CMS API | 3 | ⭐ | ✅ 已实现 | - |
| type: 3 | csp_xxx | ~45 | ⭐⭐⭐⭐⭐ | ❌ 未实现 | P1 |
| type: 3 | MJS_xxx | ~15 | ⭐⭐⭐⭐ | ❌ 未实现 | P2 |

---

## 六、实现建议

### 6.1 短期目标

**完善现有 CMS API 支持**

- ✅ 量子资源、非凡资源、暴风资源
- 优化搜索功能
- 添加分类筛选
- 支持 playurl 解析参数

### 6.2 中期目标

**实现 Spider Jar 加载器**

```kotlin
// 核心模块结构
spider/
├── SpiderLoader.kt          // Jar 加载器
├── SpiderManager.kt         // Spider 管理器
├── SpiderInterface.kt       // Spider 接口定义
├── SpiderRepository.kt      // 缓存管理
└── security/
    ├── JarValidator.kt      // MD5 校验
    └── SpiderSandbox.kt     // 安全沙箱
```

**实现步骤**：

1. **Jar 下载与校验**
   ```kotlin
   suspend fun downloadJar(url: String, md5: String): File {
       val jarFile = downloadFile(url)
       if (!validateMd5(jarFile, md5)) {
           throw SecurityException("Jar MD5 校验失败")
       }
       return jarFile
   }
   ```

2. **动态类加载**
   ```kotlin
   fun loadSpider(jarFile: File, className: String): Spider {
       val dexPath = jarFile.absolutePath
       val optimizedDir = context.codeCacheDir.absolutePath
       val classLoader = DexClassLoader(dexPath, optimizedDir, null, context.classLoader)
       val clazz = classLoader.loadClass(className)
       return clazz.newInstance() as Spider
   }
   ```

3. **Spider 接口调用**
   ```kotlin
   fun getHomeContent(spider: Spider, ext: String): HomeContent {
       spider.init(context, decodeExt(ext))
       val json = spider.homeContent(true)
       return parseHomeContent(json)
   }
   ```

### 6.3 长期目标

**实现 JavaScript 引擎支持**

选项对比：

| 引擎 | 优点 | 缺点 |
|------|------|------|
| Rhino | 纯 Java，易集成 | 性能较差，ES5 |
| QuickJS | 高性能，ES2020 | 需要 JNI |
| WebView | 完整 JS 环境 | 资源消耗大 |

**推荐方案**：QuickJS + JNI 桥接

---

## 七、安全注意事项

### 7.1 远程代码执行风险

- 所有 jar 文件必须进行 MD5 校验
- 建议增加白名单机制
- 可考虑代码签名验证

### 7.2 沙箱隔离

```kotlin
// 限制 Spider 的权限
class SpiderSandbox {
    // 禁止访问敏感文件
    fun restrictFileAccess()
    
    // 限制网络访问域名
    fun restrictNetworkAccess(allowedHosts: List<String>)
    
    // 禁止反射访问系统类
    fun restrictReflection()
}
```

### 7.3 用户提示

- 首次加载新 jar 时提示用户
- 显示来源和校验信息
- 提供禁用选项

---

## 八、参考资料

- TVBox 项目：https://github.com/CatVodTVOfficial/TVBoxOSC
- drpy2 引擎：相关爬虫 JS 规范
- Android DexClassLoader 文档

---

*文档版本：1.0*
*更新日期：2026-01-26*
