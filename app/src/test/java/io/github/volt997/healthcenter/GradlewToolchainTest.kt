package io.github.volt997.healthcenter

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

/**
 * A Gradle wrapper bump regenerates `gradlew` from the distribution and silently drops the
 * workspace-toolchain block. This test is the guard `gradlew`'s comment refers to.
 */
class GradlewToolchainTest {
    private val gradlew: File = sequenceOf(
        File("gradlew"),
        File("../gradlew"),
    ).first { it.exists() }

    @Test
    fun theWrapperKeepsTheWorkspaceToolchainBootstrap() {
        val script = gradlew.readText()

        assertThat(script).contains("ANDROID_ENV_ROOT")
        assertThat(script).contains("tools/android-env.sh")
        assertThat(script).contains(". \"\$APP_HOME/tools/android-env.sh\"")
    }
}
