package app.katari.entry.interactions.anime.download

import android.content.Context
import app.katari.entry.interactions.anime.download.model.AnimeDownloadManifest
import app.katari.entry.interactions.anime.download.model.DownloadedArtifact
import app.katari.entry.interactions.anime.download.model.DownloadedSubtitle
import app.katari.entry.interactions.anime.download.model.DownloadedVideo
import app.katari.entry.interactions.anime.download.model.EpisodePackage
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.storage.UniFileStorageFile
import tachiyomi.core.common.storage.openOutputStream
import tachiyomi.domain.library.service.GlobalLibraryPreferences
import tachiyomi.domain.storage.service.StorageManager
import java.nio.file.Files

// Host tests see the module's manifest, so Robolectric would follow its target SDK; its sandboxes from SDK 36 on fail to
// set up on this JDK (FileDescriptor internals).
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AnimeDownloadProviderTest {

    @Test
    fun `exposes a package only while every recorded artifact is intact`() {
        val videoBytes = "downloaded video".encodeToByteArray()
        val manifest = manifest(
            artifacts = listOf(
                DownloadedArtifact("video.mp4", videoBytes.size.toLong()),
            ),
        )

        playable(packageDirectory(manifest, videoBytes)).manifest shouldBe manifest
        val _ = provider().readEpisodePackage(packageDirectory(manifest, "truncated".encodeToByteArray()))
            .shouldBeInstanceOf<EpisodePackage.Damaged>()
    }

    @Test
    fun `an episode whose subtitle file is gone still plays, without that subtitle`() {
        val videoBytes = "video".encodeToByteArray()
        val manifest = manifest(
            artifacts = listOf(
                DownloadedArtifact("video.mp4", videoBytes.size.toLong()),
                DownloadedArtifact("en.vtt", 3L),
                DownloadedArtifact("es.vtt", 3L),
            ),
        ).copy(subtitles = listOf(subtitle("en.vtt"), subtitle("es.vtt")))
        val directory = packageDirectory(manifest, videoBytes).apply { write("en.vtt", "sub".encodeToByteArray()) }

        val read = playable(directory)

        read.subtitlesMissing shouldBe true
        ("en.vtt" in read.files) shouldBe true
        ("es.vtt" in read.files) shouldBe false
    }

    @Test
    fun `a package downloaded before servers and external audio still opens`() {
        // As written by the release before them, field for field.
        val manifest = """
            {"animeId":1,"episodeId":2,"animeTitle":"Anime","episodeTitle":"Episode",
            "originalEpisodeUrl":"/episode/2","qualityMode":"BALANCED",
            "selection":{"dubKey":"ja","streamKey":"1080p","sourceQualityKey":null},
            "video":{"fileName":"video.mp4","sourceUrl":"https://example.com/video.mp4","headers":{},
            "label":"1080p","streamType":"PROGRESSIVE","mimeType":"video/mp4"},
            "subtitles":[],"artifacts":[{"fileName":"video.mp4","storedSize":5}]}
        """.trimIndent().encodeToByteArray()

        val read = playable(packageDirectory(manifest, "video".encodeToByteArray())).manifest

        read?.selection shouldBe PlaybackSelection(dubKey = "ja", streamKey = "1080p")
        read?.audioTracks shouldBe emptyList()
    }

    @Test
    fun `keeps legacy video packages discoverable`() {
        val directory = temporaryDirectory()
        directory.write("episode.MKV", "legacy".encodeToByteArray())

        val _ = playable(directory)
    }

    @Test
    fun `reindex recovery restores a package preserved during interrupted publication`() {
        val root = temporaryDirectory()
        val animeDirectory = root.createDirectory("Anime")!!
        val completed = animeDirectory.createDirectory("Episode")!!
        completed.createFile("video.mp4")!!.openOutputStream().use {
            it.write("offline video".encodeToByteArray())
        }
        completed.renameTo("Episode" + AnimeDownloadProvider.BACKUP_DIR_SUFFIX).shouldNotBeNull()

        provider(root).recoverEpisodePackages(animeDirectory)

        val recovered = animeDirectory.findFile("Episode")!!
        val _ = playable(recovered)
        animeDirectory.findFile("Episode" + AnimeDownloadProvider.BACKUP_DIR_SUFFIX) shouldBe null
    }

    private fun subtitle(fileName: String) = DownloadedSubtitle(
        key = fileName,
        label = fileName,
        language = null,
        mimeType = "text/vtt",
        fileName = fileName,
        isDefault = false,
        isForced = false,
    )

    private fun playable(directory: StorageFile): EpisodePackage.Playable =
        provider().readEpisodePackage(directory).shouldBeInstanceOf<EpisodePackage.Playable>()

    private fun provider(): AnimeDownloadProvider {
        return provider(downloadsDirectory = null)
    }

    private fun provider(downloadsDirectory: StorageFile?): AnimeDownloadProvider {
        val preferences = mockk<GlobalLibraryPreferences> {
            every { disallowNonAsciiFilenames.get() } returns false
        }
        val storageManager = mockk<StorageManager> {
            every { getDownloadsDirectory() } returns downloadsDirectory
        }
        return AnimeDownloadProvider(
            context = mockk<Context>(relaxed = true),
            storageManager = storageManager,
            libraryPreferences = preferences,
            json = json,
        )
    }

    private fun packageDirectory(manifest: AnimeDownloadManifest, videoBytes: ByteArray): StorageFile {
        return packageDirectory(json.encodeToString(manifest).encodeToByteArray(), videoBytes)
    }

    private fun packageDirectory(manifestBytes: ByteArray, videoBytes: ByteArray): StorageFile {
        return temporaryDirectory().apply {
            write(AnimeDownloader.MANIFEST_FILE_NAME, manifestBytes)
            write("video.mp4", videoBytes)
        }
    }

    private fun temporaryDirectory(): StorageFile =
        UniFileStorageFile(UniFile.fromFile(Files.createTempDirectory("katari-anime-package").toFile())!!)

    private fun StorageFile.write(name: String, bytes: ByteArray) {
        createFile(name)!!.openOutputStream().use { it.write(bytes) }
    }

    private fun manifest(artifacts: List<DownloadedArtifact>) = AnimeDownloadManifest(
        animeId = 1L,
        episodeId = 2L,
        animeTitle = "Anime",
        episodeTitle = "Episode",
        originalEpisodeUrl = "/episode/2",
        qualityMode = "BALANCED",
        selection = PlaybackSelection(streamKey = "stream"),
        video = DownloadedVideo(
            fileName = "video.mp4",
            sourceUrl = "https://example.com/video.mp4",
            headers = emptyMap(),
            label = "Video",
            streamType = VideoStreamType.PROGRESSIVE,
            mimeType = "video/mp4",
        ),
        subtitles = emptyList(),
        artifacts = artifacts,
    )

    private companion object {
        val json = Json { encodeDefaults = true }
    }
}
