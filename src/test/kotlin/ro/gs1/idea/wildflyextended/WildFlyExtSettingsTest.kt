package ro.gs1.idea.wildflyextended

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WildFlyExtSettingsTest {

    @Test
    fun `WILDFLY launches jboss-modules with profile`() {
        val settings = WildFlyExtSettings(wildFlyHome = "/opt/wildfly", xms = "128m", xmx = "512m", profile = "standalone-full.xml")
        val spec = settings.buildLaunchSpec(ServerType.WILDFLY)

        assertEquals("org.jboss.modules.Main", spec.mainClass)
        assertEquals(listOf("/opt/wildfly/jboss-modules.jar"), spec.classPath)
        assertEquals(listOf("-mp", "/opt/wildfly/modules", "org.jboss.as.standalone"), spec.programArgs)
        assertTrue(spec.vmArgs.containsAll(listOf("-Xms128m", "-Xmx512m", "-Djboss.home.dir=/opt/wildfly")))
        assertTrue(spec.vmArgs.contains("-Djboss.server.default.config=standalone-full.xml"))
        assertFalse(spec.vmArgs.any { it.startsWith("--add-exports") })
    }

    @Test
    fun `WILDFLY on JDK 17+ adds module exports`() {
        val spec = WildFlyExtSettings(wildFlyHome = "/opt/wf").buildLaunchSpec(ServerType.WILDFLY, jdk17OrNewer = true)
        assertTrue(spec.vmArgs.contains("--add-modules=java.se"))
    }

    @Test
    fun `JBOSS_LEGACY launches run jar and omits profile`() {
        val settings = WildFlyExtSettings(wildFlyHome = "/opt/jboss", profile = "standalone.xml")
        val spec = settings.buildLaunchSpec(ServerType.JBOSS_LEGACY, jdk17OrNewer = true)

        assertEquals("org.jboss.Main", spec.mainClass)
        assertEquals(listOf("/opt/jboss/bin/run.jar"), spec.classPath)
        assertEquals("/opt/jboss/bin", spec.workingDirectory)
        assertFalse(spec.vmArgs.any { it.startsWith("-Djboss.server.default.config") })
        assertFalse(spec.vmArgs.any { it.startsWith("--add-exports") })
    }

    @Test
    fun `UNKNOWN falls back to WildFly behavior`() {
        val spec = WildFlyExtSettings(profile = "standalone.xml").buildLaunchSpec(ServerType.UNKNOWN)
        assertEquals("org.jboss.modules.Main", spec.mainClass)
        assertTrue(spec.vmArgs.contains("-Djboss.server.default.config=standalone.xml"))
        assertTrue(spec.vmArgs.contains("-Djboss.home.dir=<WILDFLY_HOME>"))
    }

    @Test
    fun `system properties included for all server types`() {
        val settings = WildFlyExtSettings(
            systemProperties = mutableListOf(WildFlyExtSettings.DParam("foo", "bar"), WildFlyExtSettings.DParam("", "x"))
        )
        for (type in ServerType.entries) {
            val vmArgs = settings.buildLaunchSpec(type).vmArgs
            assertTrue(vmArgs.contains("-Dfoo=bar"))
            assertFalse(vmArgs.contains("-D=x"))
        }
    }

    @Test
    fun `preview renders java command`() {
        val preview = WildFlyExtSettings(wildFlyHome = "/opt/jboss", jdkHome = "/jdk").buildCommandPreview(ServerType.JBOSS_LEGACY)
        assertTrue(preview.startsWith("/jdk/bin/java \\\n"))
        assertTrue(preview.contains("-cp /opt/jboss/bin/run.jar"))
        assertTrue(preview.contains("org.jboss.Main"))
    }
}
