# 完善 TVBox 数据存储与多源切换功能计划

## 1. 数据库层改造 (Database Layer)
为了支持 TVBox 的完整配置和多源切换，需要扩展现有的数据库结构。

### 1.1 扩展 `VideoSourceEntity`
在 `VideoSourceEntity` 中增加 TVBox 站点配置所需的关键字段：
- `type` (Int): 源类型 (0:xml, 1:json, 3:spider 等)
- `api` (String): API 地址
- `ext` (String): 扩展配置
- `jar` (String): 爬虫 Jar 包地址
- `playerType` (Int): 播放器类型
- `searchable`, `quickSearch`, `filterable` (Int): 搜索与筛选开关
- `categories` (String/List): 自定义分类（需用 TypeConverter）

### 1.2 新增 `AppConfigEntity`
创建一个新的实体表 `app_config`，用于存储全局配置：
- `id` (Int): 固定为 1（单例模式）
- `spider` (String): 全局爬虫 Jar 地址
- `wallpaper` (String): 壁纸地址
- `currentSourceId` (String): 当前选中的视频源 ID
- `jsonConfigUrl` (String): 当前订阅的配置接口 URL

### 1.3 更新 DAO 与 Database
- 新增 `AppConfigDao`：提供获取和更新全局配置的方法。
- 更新 `AppDatabase`：注册新实体和 DAO。

## 2. 解析逻辑完善 (Parsing Layer)
实现针对 TVBox 两种主要场景的解析：**配置导入** 和 **站点数据获取**。

### 2.1 升级 `TvBoxConfigParsingStrategy`
- 解析 `spider`, `wallpaper` 等全局字段，并保存到 `AppConfigEntity`。
- 完整映射 `sites` 列表中的所有字段到 `VideoSourceEntity`。

### 2.2 新增 `CmsJsonParsingStrategy`
- 实现针对 **Type 1 (CMS JSON)** 标准接口的解析策略。
- 识别特征：JSON 中包含 `class` (分类) 和 `list` (视频) 字段。
- 将 CMS 格式数据转换为 App 内部的 `ParsingResult.Content` (Categories + Videos)。

### 2.3 优化 `ParsingStrategyFactory`
- 增强策略匹配逻辑，确保能正确区分“配置文件”和“站点内容数据”。

## 3. 业务逻辑层改造 (Repository Layer)
在 `VideoRepository` 中实现源管理和数据分发逻辑。

### 3.1 源管理
- 实现 `switchSource(sourceId: String)`：更新 `AppConfig` 中的 `currentSourceId`。
- 实现 `getCurrentSource()`：返回当前选中源的 Flow。
- 实现默认源逻辑：若当前未选中源，默认选择列表中的第一个。

### 3.2 数据加载 (`fetchVideoList`)
- 根据当前源的 `type` 决定加载逻辑：
  - **Type 1 (CMS JSON)**: 构建 API 请求 (支持分页 `?pg=x`) -> 调用 `CmsJsonParsingStrategy` -> 保存数据。
  - **Type 0 (CMS XML)**: (预留接口，本次暂不实现，优先保证 JSON 源可用)。
  - **Type 3 (Spider)**: (预留接口，暂不支持 Jar 加载，仅做结构预留)。

## 4. UI 层改造 (Presentation Layer)

### 4.1 首页 UI (`HomeFragment`)
- 在标题栏添加 **“切换源”** 按钮。
- 点击弹出底部菜单 (`BottomSheet`) 或对话框，展示所有可用视频源。
- 显示当前源的名称。

### 4.2 ViewModel (`VideoListViewModel`)
- 暴露 `currentSource` 和 `sourceList` 状态。
- 处理切换源操作：调用 Repository 切换 -> 触发数据刷新 (`refresh`)。

## 5. 验证计划
- 导入一个真实的 TVBox 接口，验证 `spider` 等字段是否入库。
- 切换不同的站点，验证首页数据是否随之变化。
- 验证 Type 1 类型的站点能否正常解析并显示分类和视频列表。
