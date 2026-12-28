package com.pvmarcon.amp.updater

import com.pvmarcon.amp.data.remote.github.GitHubReleaseApi
import com.pvmarcon.amp.data.repository.UpdateRepositoryImpl
import com.pvmarcon.amp.domain.model.AppRelease
import com.pvmarcon.amp.domain.model.UpdateState
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var okHttpClient: OkHttpClient
    private lateinit var api: GitHubReleaseApi
    private var dismissedTag: String? = null

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        okHttpClient = OkHttpClient.Builder().build()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GitHubReleaseApi::class.java)
        dismissedTag = null
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun createRepository(
        currentVersion: String = "0.1.0-dev"
    ): UpdateRepositoryImpl = UpdateRepositoryImpl(
        api = api,
        okHttpClient = okHttpClient,
        updatesDirProvider = { File(tempFolder.root, "updates") },
        getDismissedTag = { dismissedTag },
        saveDismissedTag = { dismissedTag = it },
        githubRepo = "pvmarcon/amp",
        currentVersion = currentVersion,
        ioDispatcher = UnconfinedTestDispatcher()
    )

    @Test
    fun `checkForUpdate detects newer release with apk and sha256 assets`() = runTest {
        val apkUrl = server.url("/downloads/amp-0.2.0.apk").toString()
        val shaUrl = server.url("/downloads/amp-0.2.0.apk.sha256").toString()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "tag_name": "v0.2.0",
                      "name": "amp 0.2.0",
                      "body": "Melhorias de desempenho e letras sincronizadas.",
                      "html_url": "https://github.com/pvmarcon/amp/releases/tag/v0.2.0",
                      "published_at": "2026-12-28T00:00:00Z",
                      "draft": false,
                      "prerelease": false,
                      "assets": [
                        {
                          "name": "amp-0.2.0.apk",
                          "browser_download_url": "$apkUrl",
                          "size": 1024
                        },
                        {
                          "name": "amp-0.2.0.apk.sha256",
                          "browser_download_url": "$shaUrl",
                          "size": 80
                        }
                      ]
                    }
                    """.trimIndent()
                )
        )

        val repo = createRepository(currentVersion = "0.1.0-dev")
        val state = repo.checkForUpdate(force = false)

        assertTrue(state is UpdateState.Available)
        val release = (state as UpdateState.Available).release
        assertEquals("0.2.0", release.versionName)
        assertEquals("v0.2.0", release.tagName)
        assertEquals(apkUrl, release.apkDownloadUrl)
        assertEquals(shaUrl, release.sha256DownloadUrl)
        assertEquals("Melhorias de desempenho e letras sincronizadas.", release.releaseNotes)
    }

    @Test
    fun `checkForUpdate returns UpToDate when current version is equal or newer`() = runTest {
        val apkUrl = server.url("/downloads/amp-0.2.0.apk").toString()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "tag_name": "v0.2.0",
                      "html_url": "https://github.com/pvmarcon/amp/releases/tag/v0.2.0",
                      "assets": [
                        {
                          "name": "amp-0.2.0.apk",
                          "browser_download_url": "$apkUrl",
                          "size": 1024
                        }
                      ]
                    }
                    """.trimIndent()
                )
        )

        val repo = createRepository(currentVersion = "0.2.0")
        val state = repo.checkForUpdate(force = true)

        assertEquals(UpdateState.UpToDate, state)
        assertEquals(UpdateState.UpToDate, repo.updateState.value)
    }

    @Test
    fun `checkForUpdate respects dismissed tag unless forced`() = runTest {
        val apkUrl = server.url("/downloads/amp-0.2.0.apk").toString()
        val releaseJson = """
            {
              "tag_name": "v0.2.0",
              "html_url": "https://github.com/pvmarcon/amp/releases/tag/v0.2.0",
              "assets": [
                {
                  "name": "amp-0.2.0.apk",
                  "browser_download_url": "$apkUrl",
                  "size": 1024
                }
              ]
            }
        """.trimIndent()

        val repo = createRepository(currentVersion = "0.1.0")
        repo.dismissUpdate("v0.2.0")

        server.enqueue(MockResponse().setResponseCode(200).setBody(releaseJson))
        assertEquals(UpdateState.Idle, repo.checkForUpdate(force = false))

        server.enqueue(MockResponse().setResponseCode(200).setBody(releaseJson))
        assertTrue(repo.checkForUpdate(force = true) is UpdateState.Available)
    }

    @Test
    fun `checkForUpdate treats HTTP 404 as UpToDate`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"message":"Not Found"}"""))

        val repo = createRepository(currentVersion = "0.1.0-dev")
        val state = repo.checkForUpdate(force = true)

        assertEquals(UpdateState.UpToDate, state)
    }

    @Test
    fun `downloadUpdate verifies sha256 and emits ReadyToInstall on match`() = runTest {
        val fakeApkBytes = "fake-amp-apk-binary-payload-for-testing".repeat(512).toByteArray()
        val expectedSha256 = sha256Hex(fakeApkBytes)

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(Buffer().write(fakeApkBytes))
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("$expectedSha256  amp-0.2.0.apk\n")
        )

        val release = AppRelease(
            versionName = "0.2.0",
            tagName = "v0.2.0",
            releaseNotes = "Release notes",
            apkDownloadUrl = server.url("/downloads/amp-0.2.0.apk").toString(),
            sha256DownloadUrl = server.url("/downloads/amp-0.2.0.apk.sha256").toString(),
            htmlUrl = "https://github.com/pvmarcon/amp/releases/tag/v0.2.0",
            publishedAt = null
        )

        val repo = createRepository()
        repo.downloadUpdate(release)

        val finalState = repo.updateState.value
        assertTrue("Expected ReadyToInstall but got $finalState", finalState is UpdateState.ReadyToInstall)
        val ready = finalState as UpdateState.ReadyToInstall
        val downloadedFile = File(ready.apkFilePath)
        assertTrue(downloadedFile.exists())
        assertEquals("amp-0.2.0.apk", downloadedFile.name)
        assertArrayEquals(fakeApkBytes, downloadedFile.readBytes())
    }

    @Test
    fun `downloadUpdate deletes apk and emits Error on sha256 mismatch`() = runTest {
        val fakeApkBytes = "corrupted-or-tampered-apk-payload".toByteArray()
        val wrongSha256 = "0".repeat(64)

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(Buffer().write(fakeApkBytes))
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("$wrongSha256  amp-0.2.0.apk")
        )

        val release = AppRelease(
            versionName = "0.2.0",
            tagName = "v0.2.0",
            releaseNotes = "Release notes",
            apkDownloadUrl = server.url("/downloads/amp-0.2.0.apk").toString(),
            sha256DownloadUrl = server.url("/downloads/amp-0.2.0.apk.sha256").toString(),
            htmlUrl = "https://github.com/pvmarcon/amp/releases/tag/v0.2.0",
            publishedAt = null
        )

        val repo = createRepository()
        repo.downloadUpdate(release)

        val finalState = repo.updateState.value
        assertTrue("Expected Error but got $finalState", finalState is UpdateState.Error)
        val expectedApkFile = File(File(tempFolder.root, "updates"), "amp-0.2.0.apk")
        assertFalse("Tampered APK file must be deleted", expectedApkFile.exists())
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString(separator = "") { "%02x".format(it) }
}
