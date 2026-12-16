package ro.gs1.idea.wildflyextended

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WildFlyDetectorTest {

    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun `detect returns UNKNOWN for blank path`() {
        assertEquals(ServerType.UNKNOWN, WildFlyDetector.detect(""))
        assertEquals(ServerType.UNKNOWN, WildFlyDetector.detect("   "))
    }

    @Test
    fun `detect returns UNKNOWN for non-existent directory`() {
        assertEquals(ServerType.UNKNOWN, WildFlyDetector.detect("/no/such/path"))
    }

    @Test
    fun `detect returns WILDFLY when standalone sh exists`() {
        val home = tempDir.newFolder("wildfly")
        val bin = java.io.File(home, "bin")
        bin.mkdirs()
        java.io.File(bin, "standalone.sh").createNewFile()

        assertEquals(ServerType.WILDFLY, WildFlyDetector.detect(home.absolutePath))
    }

    @Test
    fun `detect returns JBOSS_LEGACY when run sh exists`() {
        val home = tempDir.newFolder("jboss")
        val bin = java.io.File(home, "bin")
        bin.mkdirs()
        java.io.File(bin, "run.sh").createNewFile()

        assertEquals(ServerType.JBOSS_LEGACY, WildFlyDetector.detect(home.absolutePath))
    }

    @Test
    fun `detect returns UNKNOWN when neither script exists`() {
        val home = tempDir.newFolder("empty")
        val bin = java.io.File(home, "bin")
        bin.mkdirs()

        assertEquals(ServerType.UNKNOWN, WildFlyDetector.detect(home.absolutePath))
    }

    @Test
    fun `detect prefers WILDFLY when both scripts exist`() {
        val home = tempDir.newFolder("both")
        val bin = java.io.File(home, "bin")
        bin.mkdirs()
        java.io.File(bin, "standalone.sh").createNewFile()
        java.io.File(bin, "run.sh").createNewFile()

        assertEquals(ServerType.WILDFLY, WildFlyDetector.detect(home.absolutePath))
    }

    @Test
    fun `detect returns WILDFLY when only jboss-modules jar exists`() {
        val home = tempDir.newFolder("wf-nosh")
        java.io.File(home, "jboss-modules.jar").writeText("")
        assertEquals(ServerType.WILDFLY, WildFlyDetector.detect(home.absolutePath))
    }

    @Test
    fun `detect returns JBOSS_LEGACY when only bin run jar exists`() {
        val home = tempDir.newFolder("jb-nosh")
        java.io.File(home, "bin").mkdirs()
        java.io.File(home, "bin/run.jar").writeText("")
        assertEquals(ServerType.JBOSS_LEGACY, WildFlyDetector.detect(home.absolutePath))
    }
}
