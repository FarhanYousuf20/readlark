// SPDX-License-Identifier: Apache-2.0
package com.publicshare.readlark.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest
import com.android.tools.lint.checks.infrastructure.TestFile
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Issue

/** F03-AT08 (lint half): no `play()` outside a `@UserCommand` function (I5). */
class AutoPlayDetectorTest : LintDetectorTest() {
    override fun getDetector(): Detector = AutoPlayDetector()
    override fun getIssues(): List<Issue> = listOf(AutoPlayDetector.ISSUE)

    private val stubs: Array<TestFile> = arrayOf(
        java(
            """
            package androidx.media3.common;
            public interface Player {
                void play();
                void pause();
                void setPlayWhenReady(boolean playWhenReady);
                boolean getPlayWhenReady();
            }
            """,
        ).indented(),
        kotlin(
            """
            package com.publicshare.readlark.playback
            annotation class UserCommand
            """,
        ).indented(),
    )

    fun testPlayOutsideAUserCommandIsAnError() {
        lint().files(
            *stubs,
            kotlin(
                """
                package com.publicshare.readlark.playback
                import androidx.media3.common.Player
                class Engine(private val player: Player) {
                    fun onReady() { player.play() }
                    fun onFocusBack() { player.playWhenReady = true }
                    fun later() { listOf(1).forEach { player.setPlayWhenReady(true) } }
                }
                """,
            ).indented(),
        ).run().expectErrorCount(3).expectContains("Automatic playback (I5)")
    }

    /** BS-05: a value that is not plainly false, and a reference to play, can start playback too. */
    fun testAVariableOrAReferenceIsAnErrorToo() {
        lint().files(
            *stubs,
            kotlin(
                """
                package com.publicshare.readlark.playback
                import androidx.media3.common.Player
                class Engine(private val player: Player) {
                    fun restore(was: Boolean) { player.playWhenReady = was }
                    fun hand(): () -> Unit = player::play
                    fun stop() { player.playWhenReady = false }
                }
                """,
            ).indented(),
        ).run().expectErrorCount(2)
    }

    fun testAUserCommandMayPlay() {
        lint().files(
            *stubs,
            kotlin(
                """
                package com.publicshare.readlark.nowplaying
                import androidx.media3.common.Player
                import com.publicshare.readlark.playback.UserCommand
                class Controls(private val player: Player) {
                    @UserCommand fun onPlayTapped() { player.play() }
                    @UserCommand fun onResumeTapped() { player.playWhenReady = true }
                    @UserCommand fun onTap() { listOf(1).forEach { player.play() } }
                }
                """,
            ).indented(),
        ).run().expectClean()
    }

    fun testPausingAndOtherPlayMethodsAreFine() {
        lint().files(
            *stubs,
            kotlin(
                """
                package com.publicshare.readlark.playback
                import androidx.media3.common.Player
                class Song { fun play(times: Int) = Unit }
                class Engine(private val player: Player, private val song: Song) {
                    fun stop() {
                        player.pause()
                        player.playWhenReady = false
                        player.setPlayWhenReady(false)
                        song.play(2)
                    }
                }
                """,
            ).indented(),
        ).run().expectClean()
    }

    fun testASubclassOfPlayerCountsToo() {
        lint().files(
            *stubs,
            kotlin(
                """
                package com.publicshare.readlark.playback
                import androidx.media3.common.Player
                abstract class SessionPlayer : Player {
                    fun resumeByItself() { play() }
                }
                """,
            ).indented(),
        ).run().expectErrorCount(1)
    }
}
