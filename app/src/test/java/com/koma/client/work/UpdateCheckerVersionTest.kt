package com.koma.client.work

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UpdateCheckerVersionTest {

    private fun apk(name: String = "Koma.apk") =
        GithubAsset(name = name, downloadUrl = "https://example/$name", size = 1)

    @Test
    fun extractVersion_strips_v_and_preview_decoration() {
        assertThat(UpdateChecker.extractVersion("v0.1.8")).isEqualTo("0.1.8")
        assertThat(UpdateChecker.extractVersion("preview-0.3.0")).isEqualTo("0.3.0")
        assertThat(UpdateChecker.extractVersion("V0.1.2")).isEqualTo("0.1.2")
    }

    @Test
    fun compareVersions_handles_missing_trailing_parts() {
        assertThat(UpdateChecker.compareVersions("1.2", "1.2.0")).isEqualTo(0)
        assertThat(UpdateChecker.compareVersions("0.3.0", "0.2.0")).isGreaterThan(0)
        assertThat(UpdateChecker.compareVersions("0.1.8", "0.2.0")).isLessThan(0)
    }

    @Test
    fun isVersionNewer_true_only_when_strictly_greater() {
        // The exact bug the user hit: preview 0.3.0 must beat installed 0.2.0.
        assertThat(UpdateChecker.isVersionNewer("0.3.0", "0.2.0")).isTrue()
        // Stable 0.1.8 must NOT look newer than an installed preview 0.2.0.
        assertThat(UpdateChecker.isVersionNewer("0.1.8", "0.2.0")).isFalse()
        assertThat(UpdateChecker.isVersionNewer("0.3.0", "0.3.0")).isFalse()
    }

    @Test
    fun pickBest_prefers_newest_release_that_ships_an_apk() {
        val releases = listOf(
            GithubRelease("preview-0.3.0", "u", prerelease = true, assets = listOf(apk())),
            GithubRelease("v0.1.8", "u", prerelease = false, assets = listOf(apk())),
            GithubRelease("v0.2.5", "u", prerelease = false, assets = emptyList()), // no apk -> skipped
        )
        assertThat(UpdateChecker.pickBest(releases)?.tagName).isEqualTo("preview-0.3.0")
    }

    @Test
    fun pickBest_skips_drafts_and_apk_less_releases() {
        val releases = listOf(
            GithubRelease("v9.9.9", "u", draft = true, assets = listOf(apk())),   // draft -> skipped
            GithubRelease("preview-0.4.0", "u", prerelease = true, assets = emptyList()), // no apk -> skipped
            GithubRelease("v0.1.8", "u", prerelease = false, assets = listOf(apk())),
        )
        assertThat(UpdateChecker.pickBest(releases)?.tagName).isEqualTo("v0.1.8")
    }

    @Test
    fun pickBest_null_when_nothing_installable() {
        assertThat(UpdateChecker.pickBest(emptyList())).isNull()
        assertThat(
            UpdateChecker.pickBest(listOf(GithubRelease("v1.0.0", "u", assets = emptyList()))),
        ).isNull()
    }
}
