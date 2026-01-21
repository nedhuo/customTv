package com.nedhuo.customtv

import android.app.Application
import com.nedhuo.customtv.domain.usecase.InitializeDefaultSourceUseCase
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * CustomTV 应用程序类
 * Hilt 依赖注入入口点
 */
@HiltAndroidApp
class CustomTvApplication : Application() {

    @Inject
    lateinit var initializeDefaultSourceUseCase: InitializeDefaultSourceUseCase

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        initializeDefaultVideoSource()
    }

    /**
     * 在首次启动时初始化默认视频源（MeowTV）
     */
    private fun initializeDefaultVideoSource() {
        applicationScope.launch {
            val result = initializeDefaultSourceUseCase()
            result.fold(
                onSuccess = { source ->
                    android.util.Log.d(
                        "CustomTvApplication",
                        "默认视频源已初始化: ${source.name} (${source.baseUrl})"
                    )
                },
                onFailure = { error ->
                    android.util.Log.e(
                        "CustomTvApplication",
                        "初始化默认视频源失败: ${error.message}"
                    )
                }
            )
        }
    }
}
