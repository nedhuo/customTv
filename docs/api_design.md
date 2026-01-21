# API设计文档

## 概述
应用的后端API主要用于网站内容解析，采用RESTful设计风格。API接口设计考虑扩展性，支持多种站点解析。

## 基础规范

### 请求格式
- **Content-Type**: application/json
- **认证**: 无需认证（本地API）
- **编码**: UTF-8

### 响应格式
```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

### 错误码
- `200`: 成功
- `400`: 请求参数错误
- `404`: 资源不存在
- `500`: 服务器内部错误

## 解析接口

### 解析站点内容
**接口**: `POST /api/parse`

**请求参数**:
```json
{
  "url": "http://www.meowtv.vip",
  "type": "video_list",
  "params": {
    "category": "movie",
    "page": 1
  }
}
```

**响应数据**:
```json
{
  "code": 200,
  "data": {
    "videos": [
      {
        "id": "video_001",
        "title": "电影标题",
        "thumbnail": "http://example.com/thumbnail.jpg",
        "url": "http://example.com/video.mp4",
        "duration": 3600,
        "category": "电影",
        "description": "电影简介"
      }
    ],
    "pagination": {
      "current_page": 1,
      "total_pages": 10,
      "has_more": true
    }
  }
}
```

### 获取视频详情
**接口**: `GET /api/video/{video_id}`

**响应数据**:
```json
{
  "code": 200,
  "data": {
    "id": "video_001",
    "title": "电影标题",
    "description": "详细描述",
    "thumbnail": "http://example.com/thumbnail.jpg",
    "video_url": "http://example.com/video.mp4",
    "duration": 3600,
    "actors": ["演员1", "演员2"],
    "director": "导演",
    "year": 2023,
    "rating": 8.5
  }
}
```

## 解析器接口设计

### 解析器抽象接口
```kotlin
interface Parser {
    fun parseSite(url: String, params: Map<String, Any>): Flow<ParseResult>
    
    fun parseVideoDetail(videoId: String): Flow<VideoDetail>
    
    fun getCategories(): List<Category>
}
```

### 站点特定解析器
```kotlin
class MeowTvParser : Parser {
    override fun parseSite(url: String, params: Map<String, Any>): Flow<ParseResult> {
        // 实现meowtv.vip解析逻辑
    }
}
```

## 数据模型

### VideoItem
```kotlin
data class VideoItem(
    val id: String,
    val title: String,
    val thumbnailUrl: String,
    val videoUrl: String,
    val duration: Int,
    val category: String,
    val description: String? = null
)
```

### ParseResult
```kotlin
data class ParseResult(
    val videos: List<VideoItem>,
    val pagination: Pagination
)
```

## 扩展机制

### 添加新站点支持
1. 实现Parser接口
2. 在ParserFactory中注册新解析器
3. 更新配置，支持新站点URL识别

### 配置管理
```json
{
  "sites": [
    {
      "name": "meowtv",
      "base_url": "http://www.meowtv.vip",
      "parser_class": "com.example.parser.MeowTvParser"
    }
  ]
}
```

## 错误处理
- **网络异常**: 超时重试机制
- **解析失败**: 返回友好的错误信息
- **数据格式异常**: 验证和清理数据

## 性能优化
- **并发解析**: 支持多线程解析
- **缓存机制**: 缓存解析结果
- **限流控制**: 避免对目标站点造成过大压力

## 安全考虑
- **HTTPS**: 强制HTTPS请求
- **数据验证**: 严格验证解析结果
- **反爬检测**: 处理网站的防爬措施