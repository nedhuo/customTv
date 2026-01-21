# AGENTS.md - CustomTV Android Project Guide

## Project Overview
CustomTV is an Android TV streaming application similar to TVBox. It parses video websites, stores data locally, and provides video playback, download, and caching features with Xiaomi-style UI.

**Tech Stack**: Kotlin, Android (minSdk 24), Gradle, MVVM, Clean Architecture, Room, Retrofit, Hilt, ExoPlayer

## ⚠️ 重要：Kotlin 编码规范

**所有开发人员必须遵循项目的 Kotlin 编码规范**

📖 **完整的编码规范请参考：** [docs/CODING_STANDARDS.md](docs/CODING_STANDARDS.md)

### 核心编码规范要点：

- ✅ **所有代码和注释使用中文**
- ✅ **始终显式声明类型**（避免使用 `any`）
- ✅ **使用 PascalCase 命名类，camelCase 命名变量和函数**
- ✅ **函数不超过 20 行代码**
- ✅ **避免嵌套代码块**（使用 Guard Clauses）
- ✅ **遵循 SOLID 原则**
- ✅ **使用 Clean Architecture、Repository Pattern、MVI 模式**

### 自动化代码检查工具

项目已配置以下工具以确保代码质量：

1. **.editorconfig** - 基础代码风格（缩进、行长度等）
2. **.ktlintrc.yaml** - Ktlint 静态代码检查（命名、格式等）
3. **detekt.yml** - Detekt 代码分析（复杂度、潜在 Bug 等）

#### 运行代码检查命令：

```bash
# Ktlint 检查和格式化
./gradlew ktlintCheck    # 检查代码风格
./gradlew ktlintFormat   # 自动修复代码风格问题

# Detekt 静态分析
./gradlew detekt         # 检测代码问题和复杂度

# Android Lint
./gradlew lint           # 运行 Android lint 检查
./gradlew lintDebug      # 仅检查 Debug 构建
```

**建议在每次提交前运行这些检查，确保代码符合规范。**

## Build Commands

### Basic Build Operations
```bash
# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease

# Clean build
./gradlew clean

# Build and install debug to connected device
./gradlew installDebug

# Build and install release to connected device
./gradlew installRelease
```

### Testing Commands
```bash
# Run all unit tests
./gradlew test

# Run all instrumented tests (requires connected device/emulator)
./gradlew connectedAndroidTest

# Run specific test class
./gradlew testDebugUnitTest --tests="com.nedhuo.customtv.YourTestClass"

# Run specific test method
./gradlew testDebugUnitTest --tests="com.nedhuo.customtv.YourTestClass.testMethodName"

# Run instrumented test class
./gradlew connectedDebugAndroidTest --tests="com.nedhuo.customtv.YourInstrumentedTest"

# Generate test coverage report (requires jacoco plugin)
./gradlew jacocoTestReport
```

### Linting and Code Quality
```bash
# Run Android lint
./gradlew lint

# Run lint on specific variant
./gradlew lintDebug

# Run Kotlin lint (ktlint)
./gradlew ktlintCheck

# Auto-fix Kotlin lint issues
./gradlew ktlintFormat
```

## Code Style Guidelines

### Kotlin Code Style
- **Style**: Kotlin Official Code Style (`kotlin.code.style=official` in gradle.properties)
- **Indentation**: 4 spaces (no tabs)
- **Line Length**: 120 characters maximum
- **File Encoding**: UTF-8

### Naming Conventions

#### Classes and Interfaces
- **Classes**: PascalCase (`MainActivity`, `VideoRepository`)
- **Interfaces**: PascalCase with 'I' prefix (`IVideoParser`, `IRepository`)
- **Data Classes**: PascalCase (`VideoItem`, `ParseResult`)
- **Enums**: PascalCase (`VideoQuality`, `DownloadStatus`)

#### Functions and Variables
- **Functions**: camelCase with verb prefix (`parseVideoUrl()`, `getVideoList()`)
- **Variables**: camelCase (`videoTitle`, `isLoading`)
- **Constants**: UPPER_SNAKE_CASE (`MAX_RETRY_COUNT`, `DEFAULT_TIMEOUT`)
- **Properties**: camelCase (`videoUrl`, `downloadProgress`)

#### Packages
- **Base Package**: `com.nedhuo.customtv`
- **Subpackages**: lowercase (`data`, `domain`, `presentation`, `di`)

### Architecture Patterns

#### Clean Architecture Layers
```
com.nedhuo.customtv/
├── data/              # Data layer
│   ├── local/        # Room database, SharedPreferences
│   ├── remote/       # Retrofit API services
│   └── repository/   # Repository implementations
├── domain/           # Domain layer
│   ├── model/        # Data models (entities)
│   ├── usecase/      # Business logic use cases
│   └── repository/   # Repository interfaces
├── presentation/     # Presentation layer
│   ├── ui/          # Activities, Fragments, Composables
│   ├── viewmodel/   # ViewModels
│   ├── adapter/     # RecyclerView adapters
│   └── state/       # UI state classes
└── di/              # Dependency injection (Hilt modules)
```

#### MVVM Pattern Implementation
- **ViewModels**: Handle UI logic, expose LiveData/StateFlow
- **Views**: Observe ViewModel state, handle user interactions
- **Models**: Data classes for UI state representation

### Import Organization
```kotlin
// Group 1: Android imports
import android.content.Context
import android.os.Bundle
import androidx.activity.viewModels

// Group 2: Third-party imports (alphabetical)
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint

// Group 3: Project imports (alphabetical)
import com.nedhuo.customtv.domain.model.VideoItem
import com.nedhuo.customtv.presentation.viewmodel.VideoViewModel
```

### Error Handling Patterns

#### Try-Catch in Repository/Domain Layer
```kotlin
class VideoRepositoryImpl @Inject constructor(
    private val apiService: VideoApiService
) : VideoRepository {

    override suspend fun parseVideoUrl(url: String): Result<ParseResult> {
        return try {
            val response = apiService.parseUrl(url)
            if (response.isSuccessful) {
                Result.success(response.body()!!)
            } else {
                Result.failure(NetworkException("Parse failed: ${response.code()}"))
            }
        } catch (e: IOException) {
            Result.failure(NetworkException("Network error", e))
        } catch (e: Exception) {
            Result.failure(ParseException("Parse error", e))
        }
    }
}
```

#### ViewModel Error Handling
```kotlin
class VideoViewModel @HiltViewModel class constructor(
    private val parseVideoUseCase: ParseVideoUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<VideoUiState>(VideoUiState.Loading)
    val uiState: StateFlow<VideoUiState> = _uiState.asStateFlow()

    fun parseVideo(url: String) {
        viewModelScope.launch {
            _uiState.value = VideoUiState.Loading
            parseVideoUseCase(url).fold(
                onSuccess = { result ->
                    _uiState.value = VideoUiState.Success(result)
                },
                onFailure = { error ->
                    _uiState.value = VideoUiState.Error(error.localizedMessage ?: "Unknown error")
                }
            )
        }
    }
}
```

### Dependency Injection (Hilt)

#### Module Organization
```kotlin
// NetworkModule.kt
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideRetrofit(): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
}

// RepositoryModule.kt
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindVideoRepository(
        impl: VideoRepositoryImpl
    ): VideoRepository
}
```

### Database (Room) Patterns

#### Entity Definition
```kotlin
@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val url: String,
    val thumbnailUrl: String?,
    val duration: Long?,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)
```

#### DAO Interface
```kotlin
@Dao
interface VideoDao {

    @Query("SELECT * FROM videos ORDER BY created_at DESC")
    fun getAllVideos(): Flow<List<VideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideo(video: VideoEntity)

    @Delete
    suspend fun deleteVideo(video: VideoEntity)
}
```

### Testing Guidelines

#### Unit Test Structure
```kotlin
class ParseVideoUseCaseTest {

    private lateinit var useCase: ParseVideoUseCase
    private lateinit var repository: VideoRepository

    @Before
    fun setup() {
        repository = mockk()
        useCase = ParseVideoUseCase(repository)
    }

    @Test
    fun `parse video url returns success result`() = runTest {
        // Given
        val url = "http://example.com"
        val expectedResult = mockk<ParseResult>()
        coEvery { repository.parseVideoUrl(url) } returns Result.success(expectedResult)

        // When
        val result = useCase(url)

        // Then
        assertTrue(result.isSuccess)
        assertEquals(expectedResult, result.getOrNull())
    }
}
```

#### Instrumented Test Example
```kotlin
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @Rule
    @JvmField
    val activityRule = ActivityTestRule(MainActivity::class.java)

    @Test
    fun videoListDisplaysCorrectly() {
        // Given
        onView(withId(R.id.video_recycler_view))
            .check(matches(isDisplayed()))

        // When
        onView(withText("Sample Video"))
            .check(matches(isDisplayed()))
    }
}
```

### UI/UX Guidelines

#### Material Design 3 Implementation
- Use Material Theme Builder for consistent theming
- Implement dark mode support
- Follow accessibility guidelines (content descriptions, touch targets)

#### Xiaomi TV Style Guidelines
- Clean, minimal design
- Card-based layouts for video items
- Focus management for TV navigation
- Large touch targets (48dp minimum)

### File Structure Standards

#### Activity/Fragment Organization
```kotlin
class VideoListActivity : AppCompatActivity() {

    private val viewModel: VideoListViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_video_list)

        setupRecyclerView()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        // RecyclerView setup
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.uiState.collect { state ->
                handleUiState(state)
            }
        }
    }
}
```

### Git Workflow

#### Branch Naming
- `main`: Production releases
- `develop`: Development integration
- `feature/feature-name`: New features
- `bugfix/bug-description`: Bug fixes
- `hotfix/critical-fix`: Critical production fixes

#### Commit Message Format
```
type(scope): description

[optional body]

[optional footer]
```

Types: `feat`, `fix`, `docs`, `style`, `refactor`, `test`, `chore`

### Performance Guidelines

#### Memory Management
- Use `ViewModel` for data persistence across configuration changes
- Implement proper lifecycle management
- Use `WeakReference` for callbacks when necessary

#### Network Optimization
- Implement caching strategies
- Use pagination for large datasets
- Handle network state changes gracefully

#### Video Playback Optimization
- Use ExoPlayer with proper configuration
- Implement adaptive bitrate streaming
- Manage buffer sizes appropriately

### Security Guidelines

#### Data Storage
- Encrypt sensitive data in SharedPreferences
- Use Room with SQLCipher for encrypted databases
- Avoid storing API keys in code

#### Network Security
- Use HTTPS for all network requests
- Implement certificate pinning
- Validate input data from external sources

### Logging Guidelines

#### Log Levels
- `ERROR`: App crashes, unrecoverable errors
- `WARN`: Recoverable errors, unexpected states
- `INFO`: Important app lifecycle events
- `DEBUG`: Development debugging information

#### Log Format
```kotlin
class VideoParser {

    companion object {
        private const val TAG = "VideoParser"
    }

    fun parse(url: String) {
        Log.d(TAG, "Starting parse for URL: $url")

        try {
            // parsing logic
            Log.i(TAG, "Successfully parsed ${videos.size} videos")
        } catch (e: Exception) {
            Log.e(TAG, "Parse failed for URL: $url", e)
        }
    }
}
```

### Continuous Integration

#### GitHub Actions Workflow
- Run tests on every PR
- Build APKs for releases
- Run linting checks
- Generate coverage reports

### Tool Configuration

#### IDE Setup
- Android Studio Arctic Fox or later
- Enable Kotlin plugin
- Configure code style to match project standards
- Enable annotation processing for Hilt

#### Gradle Configuration
```kotlin
// gradle.properties
org.gradle.jvmargs=-Xmx4096m
kotlin.code.style=official
android.useAndroidX=true
android.enableJetifier=false
```

This guide ensures consistent code quality and architecture across the CustomTV project. All agents should follow these guidelines when implementing features or modifying existing code.