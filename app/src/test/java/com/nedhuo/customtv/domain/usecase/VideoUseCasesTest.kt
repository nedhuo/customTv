package com.nedhuo.customtv.domain.usecase

import com.nedhuo.customtv.domain.model.*
import com.nedhuo.customtv.domain.repository.VideoRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for ParseVideoListUseCase
 */
class ParseVideoListUseCaseTest {

    private lateinit var videoRepository: VideoRepository
    private lateinit var useCase: ParseVideoListUseCase

    @Before
    fun setup() {
        videoRepository = mockk()
        useCase = ParseVideoListUseCase(videoRepository)
    }

    @Test
    fun `invoke with valid url returns success`() = runTest {
        // Given
        val url = "http://www.meowtv.vip/"
        val expectedResult = ParseResult(
            sourceUrl = url,
            videos = listOf(
                Video(
                    id = "1",
                    title = "Test Video",
                    url = "http://example.com/video/1",
                    thumbnailUrl = null,
                    duration = null,
                    description = null,
                    category = null,
                    playUrl = null,
                    sourceUrl = url
                )
            ),
            categories = emptyList(),
            pageInfo = null
        )
        coEvery { videoRepository.parseVideoList(url, 1) } returns Result.success(expectedResult)

        // When
        val result = useCase(url)

        // Then
        assertTrue(result.isSuccess)
        assertEquals(expectedResult, result.getOrNull())
        coVerify { videoRepository.parseVideoList(url, 1) }
    }

    @Test
    fun `invoke with blank url returns error`() = runTest {
        // Given
        val url = "   "

        // When
        val result = useCase(url)

        // Then
        assertTrue(result.isError)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun `invoke with empty url returns error`() = runTest {
        // Given
        val url = ""

        // When
        val result = useCase(url)

        // Then
        assertTrue(result.isError)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun `invoke with repository error returns error`() = runTest {
        // Given
        val url = "http://www.meowtv.vip/"
        val exception = RuntimeException("Network error")
        coEvery { videoRepository.parseVideoList(url, 1) } returns Result.error(exception)

        // When
        val result = useCase(url)

        // Then
        assertTrue(result.isError)
        assertEquals(exception, result.exceptionOrNull())
    }
}

/**
 * Unit tests for SearchVideosUseCase
 */
class SearchVideosUseCaseTest {

    private lateinit var videoRepository: VideoRepository
    private lateinit var useCase: SearchVideosUseCase

    @Before
    fun setup() {
        videoRepository = mockk()
        useCase = SearchVideosUseCase(videoRepository)
    }

    @Test
    fun `invoke with valid keyword returns success`() = runTest {
        // Given
        val keyword = "action movie"
        val expectedResult = ParseResult(
            sourceUrl = "",
            videos = listOf(
                Video(
                    id = "1",
                    title = "Action Movie",
                    url = "http://example.com/video/1",
                    thumbnailUrl = null,
                    duration = null,
                    description = null,
                    category = null,
                    playUrl = null,
                    sourceUrl = ""
                )
            ),
            categories = emptyList(),
            pageInfo = null
        )
        coEvery { videoRepository.searchVideos(keyword, 1) } returns Result.success(expectedResult)

        // When
        val result = useCase(keyword)

        // Then
        assertTrue(result.isSuccess)
        assertEquals(expectedResult, result.getOrNull())
    }

    @Test
    fun `invoke with blank keyword returns error`() = runTest {
        // Given
        val keyword = "   "

        // When
        val result = useCase(keyword)

        // Then
        assertTrue(result.isError)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }
}

/**
 * Unit tests for GetAllVideosUseCase
 */
class GetAllVideosUseCaseTest {

    private lateinit var videoRepository: VideoRepository
    private lateinit var useCase: GetAllVideosUseCase

    @Before
    fun setup() {
        videoRepository = mockk()
        useCase = GetAllVideosUseCase(videoRepository)
    }

    @Test
    fun `invoke returns flow of videos`() = runTest {
        // Given
        val videos = listOf(
            Video(
                id = "1",
                title = "Video 1",
                url = "http://example.com/1",
                thumbnailUrl = null,
                duration = null,
                description = null,
                category = null,
                playUrl = null,
                sourceUrl = ""
            ),
            Video(
                id = "2",
                title = "Video 2",
                url = "http://example.com/2",
                thumbnailUrl = null,
                duration = null,
                description = null,
                category = null,
                playUrl = null,
                sourceUrl = ""
            )
        )
        io.mockk.coEvery { videoRepository.getAllVideos() } returns kotlinx.coroutines.flow.flowOf(videos)

        // When
        val flow = useCase()

        // Then
        flow.collect { result ->
            assertEquals(2, result.size)
            assertEquals("Video 1", result[0].title)
            assertEquals("Video 2", result[1].title)
        }
    }
}
