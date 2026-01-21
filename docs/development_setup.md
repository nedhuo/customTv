# 开发环境配置文档

## 开发环境要求

### 系统要求
- **操作系统**: Windows 10/11, macOS 10.14+, Linux (Ubuntu 18.04+)
- **内存**: 至少8GB RAM
- **存储**: 至少50GB可用空间

### 开发工具
- **IDE**: Android Studio Arctic Fox (2020.3.1) 或更高版本
- **JDK**: JDK 11 或 JDK 17
- **Android SDK**: API 21+ (Android 5.0)
- **Android TV SDK**: 包含TV开发工具

## 项目配置

### Gradle配置
```gradle
// Project-level build.gradle
plugins {
    id 'com.android.application' version '7.4.2'
    id 'org.jetbrains.kotlin.android' version '1.8.0'
    id 'dagger.hilt.android.plugin' version '2.44'
    id 'kotlin-kapt' version '1.8.0'
}

android {
    compileSdk 33
    
    defaultConfig {
        applicationId "com.example.customtv"
        minSdk 21
        targetSdk 33
        versionCode 1
        versionName "1.0"
        
        testInstrumentationRunner "androidx.test.runner.AndroidJUnitRunner"
    }
    
    buildTypes {
        release {
            minifyEnabled true
            proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
        }
    }
    
    compileOptions {
        sourceCompatibility JavaVersion.VERSION_11
        targetCompatibility JavaVersion.VERSION_11
    }
    
    kotlinOptions {
        jvmTarget = '11'
    }
}
```

### 依赖管理
```gradle
dependencies {
    // Core Android
    implementation 'androidx.core:core-ktx:1.9.0'
    implementation 'androidx.appcompat:appcompat:1.6.1'
    
    // UI
    implementation 'androidx.recyclerview:recyclerview:1.3.0'
    implementation 'com.google.android.material:material:1.8.0'
    
    // Architecture
    implementation 'androidx.lifecycle:lifecycle-viewmodel-ktx:2.6.1'
    implementation 'androidx.activity:activity-ktx:1.7.1'
    
    // Database
    implementation 'androidx.room:room-runtime:2.5.1'
    implementation 'androidx.room:room-ktx:2.5.1'
    kapt 'androidx.room:room-compiler:2.5.1'
    
    // Network
    implementation 'com.squareup.retrofit2:retrofit:2.9.0'
    implementation 'com.squareup.retrofit2:converter-gson:2.9.0'
    implementation 'com.squareup.okhttp3:logging-interceptor:4.10.0'
    
    // Player
    implementation 'com.google.android.exoplayer:exoplayer-core:2.18.1'
    implementation 'com.google.android.exoplayer:exoplayer-ui:2.18.1'
    
    // Dependency Injection
    implementation 'com.google.dagger:hilt-android:2.44'
    kapt 'com.google.dagger:hilt-compiler:2.44'
    
    // Work Manager
    implementation 'androidx.work:work-runtime-ktx:2.8.1'
    
    // Testing
    testImplementation 'junit:junit:4.13.2'
    androidTestImplementation 'androidx.test.ext:junit:1.1.5'
    androidTestImplementation 'androidx.test.espresso:espresso-core:3.5.1'
}
```

## 代码规范

### Kotlin代码风格
- 使用Kotlin官方代码风格
- 变量命名使用驼峰式
- 函数名使用动词开头
- 类名使用PascalCase

### 代码结构
```
app/src/main/java/com/example/customtv/
├── data/
│   ├── local/          # 本地数据源
│   ├── remote/         # 远程数据源
│   └── repository/     # 数据仓库
├── domain/
│   ├── model/          # 数据模型
│   ├── usecase/        # 用例
│   └── repository/     # 领域仓库接口
├── presentation/
│   ├── ui/             # UI层
│   ├── viewmodel/      # ViewModel
│   └── adapter/        # 适配器
└── di/                 # 依赖注入
```

### Git工作流
- **主分支**: main (生产代码)
- **开发分支**: develop (开发中代码)
- **功能分支**: feature/* (新功能开发)
- **修复分支**: hotfix/* (紧急修复)

## 测试配置

### 单元测试
- 使用JUnit + Mockito进行单元测试
- 测试覆盖率目标: 80%+
- 测试文件位置: src/test/java/

### 集成测试
- 使用Espresso进行UI测试
- 测试文件位置: src/androidTest/java/

### 测试运行
```bash
# 运行单元测试
./gradlew test

# 运行集成测试
./gradlew connectedAndroidTest

# 生成测试覆盖率报告
./gradlew jacocoTestReport
```

## 构建和部署

### 构建命令
```bash
# 调试版本
./gradlew assembleDebug

# 发布版本
./gradlew assembleRelease

# 构建并安装到设备
./gradlew installDebug
```

### 签名配置
在 `app/build.gradle` 中配置签名:
```gradle
android {
    signingConfigs {
        release {
            storeFile file('path/to/keystore.jks')
            storePassword 'store_password'
            keyAlias 'key_alias'
            keyPassword 'key_password'
        }
    }
}
```

## CI/CD配置
- 使用GitHub Actions进行自动化构建
- 每次推送自动运行测试
- 发布分支自动构建APK

## 调试配置
- **ADB**: 启用USB调试
- **Logcat**: 使用过滤器查看应用日志
- **Layout Inspector**: 调试UI布局
- **Profiler**: 性能分析工具