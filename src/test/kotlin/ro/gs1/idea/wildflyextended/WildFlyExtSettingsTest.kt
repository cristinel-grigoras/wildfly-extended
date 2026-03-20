package ro.gs1.idea.wildflyextended

import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class WildFlyExtSettingsTest {

    @Test
    fun `buildCommandPreview for WILDFLY includes profile and standalone sh`() {
        val settings = WildFlyExtSettings(xms = "128m", xmx = "512m", profile = "standalone-full.xml")
        val preview = settings.buildCommandPreview("/opt/wildfly", ServerType.WILDFLY)

        assertTrue(preview.contains("standalone.sh"))
        assertTrue(preview.contains("-Djboss.server.default.config=standalone-full.xml"))
        assertTrue(preview.contains("-Xms128m"))
        assertTrue(preview.contains("-Xmx512m"))
    }

    @Test
    fun `buildCommandPreview for JBOSS_LEGACY uses run sh and omits profile`() {
        val settings = WildFlyExtSettings(xms = "128m", xmx = "512m", profile = "standalone.xml")
        val preview = settings.buildCommandPreview("/opt/jboss", ServerType.JBOSS_LEGACY)

        assertTrue(preview.contains("run.sh"))
        assertFalse(preview.contains("standalone.sh"))
        assertFalse(preview.contains("-Djboss.server.default.config"))
        assertTrue(preview.contains("-Xms128m"))
        assertTrue(preview.contains("-Xmx512m"))
    }

    @Test
    fun `buildCommandPreview for UNKNOWN falls back to WildFly behavior`() {
        val settings = WildFlyExtSettings(xms = "256m", xmx = "1024m", profile = "standalone.xml")
        val preview = settings.buildCommandPreview("", ServerType.UNKNOWN)

        assertTrue(preview.contains("standalone.sh"))
        assertTrue(preview.contains("-Djboss.server.default.config=standalone.xml"))
    }

    @Test
    fun `buildCommandPreview includes system properties for all server types`() {
        val settings = WildFlyExtSettings(
            systemProperties = mutableListOf(WildFlyExtSettings.DParam("foo", "bar"))
        )

        val wildflyPreview = settings.buildCommandPreview("/opt/wf", ServerType.WILDFLY)
        assertTrue(wildflyPreview.contains("-Dfoo=bar"))

        val jbossPreview = settings.buildCommandPreview("/opt/jb", ServerType.JBOSS_LEGACY)
        assertTrue(jbossPreview.contains("-Dfoo=bar"))
    }
}
