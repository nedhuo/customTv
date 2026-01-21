# Kotlin 编码规范

本项目采用严格的 Kotlin 编码规范，以确保代码质量、可维护性和团队协作效率。本规范基于 Kotlin 官方最佳实践和 Android 开发经验。

## Kotlin 通用规范

### 基本原则

- **所有代码和文档使用中文**

- **始终显式声明每个变量和函数的类型**（包括参数和返回值）

  - 避免使用 `any` 类型
  - 创建必要的类型定义

- **函数内部不要保留空行**

### 命名规范

- **类名使用 PascalCase**（大驼峰命名法）
  - 示例：`VideoRepository`、`MainActivity`、`ParseResult`

- **变量、函数和方法使用 camelCase**（小驼峰命名法）
  - 示例：`videoTitle`、`parseVideoUrl()`、`isLoading`

- **文件和目录名使用 underscores_case**（下划线命名法）
  - 示例：`video_repository.kt`、`data_layer/`

- **环境变量使用 UPPERCASE**（全大写下划线分隔）
  - 示例：`MAX_RETRY_COUNT`、`DEFAULT_TIMEOUT`、`BASE_URL`

- **避免使用魔法数字，定义常量**

- **每个函数名称以动词开头**
  - 示例：`parseVideoUrl()`、`saveData()`、`getUserInfo()`

- **布尔变量使用动词命名**
  - 示例：`isLoading`、`hasError`、`canDelete`、`shouldRefresh`

- **使用完整单词而不是缩写，并确保拼写正确**
  - 例外情况：
    - 标准缩写：API、URL、HTTP 等
    - 广为人知的缩写：
      - 循环变量：`i`、`j`
      - 错误变量：`err`
      - 上下文变量：`ctx`
      - 中间件参数：`req`、`res`、`next`

### 函数规范

> 以下规则同样适用于方法

- **编写简短函数，每个函数只做一件事**
  - 函数不超过 20 行代码

- **函数命名使用动词 + 其他内容**
  - 返回布尔值时使用 `isX`、`hasX`、`canX` 等
  - 无返回值时使用 `executeX`、`saveX` 等

- **避免嵌套代码块**
  - 使用提前检查和返回（Guard Clauses）
  - 提取到工具函数

- **使用高阶函数（map、filter、reduce 等）避免函数嵌套**
  - 简单函数（少于 3 行）使用 lambda 表达式
  - 复杂函数使用具名函数

- **使用默认参数值替代 null 或未定义检查**

- **使用 RO-RO 原则减少函数参数**
  - 使用对象传递多个参数
  - 使用对象返回结果
  - 为输入参数和输出声明必要的类型

- **使用单一抽象层级**

### 数据规范

- **使用数据类（data class）处理数据**

- **不要滥用原始类型，将数据封装在复合类型中**

- **避免在函数中进行数据验证，使用内部验证的类**

- **优先使用不可变性**
  - 不变数据使用 `readonly`
  - 不变的字面量使用 `val`

### 类规范

- **遵循 SOLID 原则**
  - S：单一职责原则
  - O：开闭原则
  - L：里氏替换原则
  - I：接口隔离原则
  - D：依赖倒置原则

- **优先使用组合而非继承**

- **声明接口定义契约**

- **编写小而专注的类**
  - 代码不超过 200 行
  - 公共方法不超过 10 个
  - 属性不超过 10 个

### 异常处理规范

- **使用异常处理非预期错误**

- **捕获异常的目的应该是：**
  - 修复预期的问题
  - 添加上下文信息
  - 否则，使用全局处理器

### 测试规范

- **遵循 Arrange-Act-Assert（准备-执行-断言）约定编写测试**

- **清晰命名测试变量**
  - 遵循约定：`inputX`、`mockX`、`actualX`、`expectedX` 等

- **为每个公共函数编写单元测试**
  - 使用测试替身（test doubles）模拟依赖
  - 例外：执行成本不高的第三方依赖

- **为每个模块编写验收测试**
  - 遵循 Given-When-Then 约定

## Android 特定规范

### 基本原则

- **使用 Clean Architecture（清洁架构）**
  - 如需组织代码到仓储（repositories），请参阅仓储模式

- **使用 Repository Pattern（仓储模式）进行数据持久化**
  - 如需缓存数据，请参阅缓存策略

- **使用 MVI 模式管理 ViewModel 中的状态和事件**
  - 在 Activity/Fragment 中触发和渲染状态
  - 如需保持状态存活，请参阅状态保持策略

- **使用 Auth Activity 管理认证流程**
  - 启动屏幕（Splash Screen）
  - 登录（Login）
  - 注册（Register）
  - 忘记密码（Forgot Password）
  - 邮箱验证（Verify Email）

- **使用 Navigation Component 管理活动/片段之间的导航**

- **使用 MainActivity 管理主导航**
  - 使用 BottomNavigationView 管理底部导航
  - 首页（Home）
  - 个人资料（Profile）
  - 设置（Settings）
  - 病人（Patients）
  - 预约（Appointments）

- **使用 ViewBinding 管理视图**

- **使用 Flow / LiveData 管理 UI 状态**

- **使用 XML 和 Fragments，不使用 Jetpack Compose**

- **使用 Material 3 构建 UI**

- **使用 ConstraintLayout 进行布局**

### 测试规范

- **使用标准 widget 测试进行 UI 测试**

- **为每个 API 模块编写集成测试**

## 项目配置

### 代码风格配置

项目已配置以下文件以强制执行编码规范：

1. **.editorconfig** - 基础代码风格配置
   - UTF-8 编码
   - 4 空格缩进
   - 最大行长度 120 字符

2. **.ktlintrc.yaml** - Ktlint 静态代码检查配置
   - Android Kotlin 代码风格
   - 启用标准规则集

3. **detekt.yml** - Detekt 静态代码分析配置
   - 风格检查（复杂度、命名等）
   - 异常处理检查
   - 潜在 Bug 检测
   - 性能检查

### Gradle 配置

已在 `gradle.properties` 中配置：
```properties
kotlin.code.style=official
```

## 代码示例

### 正确示例

```kotlin
// 数据类示例
data class VideoItem(
    val id: String,
    val title: String,
    val url: String,
    val duration: Long,
    val createdAt: Long = System.currentTimeMillis()
)

// 函数示例
fun parseVideoUrl(url: String): Result<VideoItem> {
    if (url.isBlank()) {
        return Result.failure(IllegalArgumentException("URL 不能为空"))
    }

    return try {
        val videoItem = fetchVideoData(url)
        Result.success(videoItem)
    } catch (e: Exception) {
        Result.failure(ParseException("解析失败: ${e.message}", e))
    }
}

// 类示例
class VideoRepository @Inject constructor(
    private val apiService: VideoApiService,
    private val database: VideoDatabase
) : VideoRepository {

    override suspend fun getVideoList(): List<VideoItem> {
        return database.videoDao().getAllVideos()
    }
}

// 测试示例
class VideoRepositoryTest {

    private lateinit var repository: VideoRepository
    private val mockApiService = mockk<VideoApiService>()
    private val mockDatabase = mockk<VideoDatabase>()

    @Before
    fun setup() {
        repository = VideoRepositoryImpl(mockApiService, mockDatabase)
    }

    @Test
    fun `getVideoList should return list of videos`() = runTest {
        // Given
        val expectedVideos = listOf(
            VideoItem("1", "视频1", "http://example.com/video1.mp4", 120),
            VideoItem("2", "视频2", "http://example.com/video2.mp4", 180)
        )
        coEvery { mockDatabase.videoDao().getAllVideos() } returns expectedVideos

        // When
        val actualVideos = repository.getVideoList()

        // Then
        assertEquals(expectedVideos, actualVideos)
    }
}
```

### 错误示例

```kotlin
// ❌ 错误：使用 any 类型
fun processData(data: any): any {
    return data
}

// ❌ 错误：函数内部有过多空行
fun processVideo() {

    val url = "http://example.com"


    parseUrl(url)

}

// ❌ 错误：使用魔法数字
fun calculateProgress(value: Int): Int {
    return value * 100 / 256
}

// ✅ 正确：使用常量
const val MAX_PROGRESS = 256

fun calculateProgress(value: Int): Int {
    return value * 100 / MAX_PROGRESS
}

// ❌ 错误：过度嵌套
fun processUser(user: User?) {
    if (user != null) {
        if (user.isActive) {
            if (user.hasPermission) {
                if (user.isValid) {
                    executeAction(user)
                }
            }
        }
    }
}

// ✅ 正确：使用 Guard Clauses
fun processUser(user: User?) {
    if (user == null) return
    if (!user.isActive) return
    if (!user.hasPermission) return
    if (!user.isValid) return

    executeAction(user)
}
```

## 检查和验证

### 运行代码检查

```bash
# 运行 ktlint 检查
./gradlew ktlintCheck

# 自动修复 ktlint 问题
./gradlew ktlintFormat

# 运行 detekt 检查
./gradlew detekt

# 运行 Android lint
./gradlew lint
```

### 集成到 CI/CD

建议在 CI/CD 流程中包含这些检查，确保所有代码符合规范：

```yaml
# 示例 GitHub Actions
- name: Run ktlint
  run: ./gradlew ktlintCheck

- name: Run detekt
  run: ./gradlew detekt

- name: Run Android lint
  run: ./gradlew lint
```

## 参考资料

- [Kotlin 编码规范](https://kotlinlang.org/docs/coding-conventions.html)
- [Android Kotlin 指南](https://developer.android.com/kotlin/style-guide)
- [Clean Architecture](https://blog.cleancoder.com/uncle-bob/2012/08/13/the-clean-architecture.html)
- [MVI 模式](https://medium.com/hackernoon/introduction-to-model-view-intent-architecture-on-android-d43b7606b93a)

## 版本历史

- **v1.0** (2026-01-19): 初始版本，基于 Kotlin 官方规范和 Android 最佳实践
