# 数据库设计文档

## 概述
应用使用Room数据库进行本地数据存储，采用SQLite作为底层数据库。数据库版本管理使用Room的Migration机制。

## 主要数据表

### 1. 视频信息表 (VideoEntity)
```sql
CREATE TABLE videos (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    video_id TEXT NOT NULL UNIQUE,
    title TEXT NOT NULL,
    description TEXT,
    thumbnail_url TEXT,
    video_url TEXT,
    duration INTEGER,
    category TEXT,
    tags TEXT,
    source_site TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);
```

**字段说明**:
- `video_id`: 视频唯一标识
- `title`: 视频标题
- `description`: 视频描述
- `thumbnail_url`: 缩略图URL
- `video_url`: 视频播放URL
- `duration`: 视频时长（秒）
- `category`: 分类
- `tags`: 标签（JSON格式）
- `source_site`: 来源站点
- `created_at/updated_at`: 创建/更新时间戳

### 2. 下载任务表 (DownloadEntity)
```sql
CREATE TABLE downloads (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    video_id TEXT NOT NULL,
    download_url TEXT NOT NULL,
    local_path TEXT,
    file_name TEXT NOT NULL,
    total_size INTEGER,
    downloaded_size INTEGER DEFAULT 0,
    status TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    FOREIGN KEY (video_id) REFERENCES videos(video_id)
);
```

**字段说明**:
- `video_id`: 关联的视频ID
- `download_url`: 下载URL
- `local_path`: 本地存储路径
- `file_name`: 文件名
- `total_size/downloaded_size`: 文件总大小/已下载大小
- `status`: 下载状态（PENDING, DOWNLOADING, COMPLETED, FAILED, PAUSED）

### 3. 播放记录表 (PlaybackEntity)
```sql
CREATE TABLE playbacks (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    video_id TEXT NOT NULL,
    position INTEGER DEFAULT 0,
    duration INTEGER,
    last_played_at INTEGER NOT NULL,
    FOREIGN KEY (video_id) REFERENCES videos(video_id)
);
```

**字段说明**:
- `video_id`: 视频ID
- `position`: 播放位置（秒）
- `duration`: 视频总时长
- `last_played_at`: 最后播放时间

### 4. 用户设置表 (SettingEntity)
```sql
CREATE TABLE settings (
    key TEXT PRIMARY KEY,
    value TEXT NOT NULL,
    type TEXT NOT NULL
);
```

**字段说明**:
- `key`: 设置项键名
- `value`: 设置值
- `type`: 值类型（STRING, INTEGER, BOOLEAN等）

## 索引设计
```sql
CREATE INDEX idx_videos_category ON videos(category);
CREATE INDEX idx_videos_source_site ON videos(source_site);
CREATE INDEX idx_downloads_status ON downloads(status);
CREATE INDEX idx_playbacks_last_played ON playbacks(last_played_at);
```

## 数据迁移
使用Room的Migration类处理数据库版本升级：
- 版本1: 初始版本
- 版本2: 添加新字段或表结构调整

## 数据访问层
- **DAO接口**: 定义数据操作方法
- **Repository**: 封装数据访问逻辑
- **LiveData/Flow**: 支持数据观察模式

## 性能优化
- **分页查询**: 大数据量使用分页加载
- **预编译语句**: 提高查询性能
- **事务处理**: 批量操作使用事务
- **数据清理**: 定期清理过期数据