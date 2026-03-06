package ro.gs1.idea.wildflyextended

import com.intellij.openapi.util.Disposer
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.io.File
import java.nio.file.Files

class WildFlyExtSettingsEditorTest : BasePlatformTestCase() {

    private lateinit var configType: WildFlyExtRunConfigurationType
    private lateinit var editor: WildFlyExtSettingsEditor

    override fun setUp() {
        super.setUp()
        configType = WildFlyExtRunConfigurationType()
        editor = WildFlyExtSettingsEditor(project)
        // Force the UI component to be created
        editor.component
    }

    override fun tearDown() {
        try {
            Disposer.dispose(editor)
        } finally {
            super.tearDown()
        }
    }

    private fun createConfig(): WildFlyExtRunConfiguration {
        val factory = configType.configurationFactories[0]
        return WildFlyExtRunConfiguration(project, factory, "Test")
    }

    fun testEditorCreatesUiComponent() {
        val component = editor.component
        assertNotNull("Editor component should not be null", component)
    }

    fun testRoundTripMemorySettings() {
        val config = createConfig()
        config.xms = "256m"
        config.xmx = "2048m"

        editor.resetFrom(config)

        val result = createConfig()
        editor.applyTo(result)

        assertEquals("256m", result.xms)
        assertEquals("2048m", result.xmx)
    }

    fun testRoundTripHomePath() {
        val config = createConfig()
        config.wildFlyHome = "/opt/wildfly-30"

        editor.resetFrom(config)

        val result = createConfig()
        editor.applyTo(result)

        assertEquals("/opt/wildfly-30", result.wildFlyHome)
    }

    fun testRoundTripProfileWithRealDirectory() {
        val tempDir = Files.createTempDirectory("wildfly-test")
        val configDir = File(tempDir.toFile(), "standalone/configuration")
        configDir.mkdirs()
        File(configDir, "standalone.xml").writeText("<server/>")
        File(configDir, "standalone-full.xml").writeText("<server/>")
        File(configDir, "standalone-ha.xml").writeText("<server/>")

        try {
            val config = createConfig()
            config.wildFlyHome = tempDir.toString()
            config.profile = "standalone-full.xml"

            editor.resetFrom(config)

            val result = createConfig()
            editor.applyTo(result)

            assertEquals("standalone-full.xml", result.profile)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    fun testRoundTripSystemProperties() {
        val config = createConfig()
        config.systemProperties.add(WildFlyExtRunConfiguration.DParam("jboss.bind.address", "0.0.0.0"))
        config.systemProperties.add(WildFlyExtRunConfiguration.DParam("env", "dev"))

        editor.resetFrom(config)

        val result = createConfig()
        editor.applyTo(result)

        assertEquals(2, result.systemProperties.size)
        assertEquals("jboss.bind.address", result.systemProperties[0].key)
        assertEquals("0.0.0.0", result.systemProperties[0].value)
        assertEquals("env", result.systemProperties[1].key)
        assertEquals("dev", result.systemProperties[1].value)
    }

    fun testRoundTripEmptyConfig() {
        val config = createConfig()

        editor.resetFrom(config)

        val result = createConfig()
        editor.applyTo(result)

        assertEquals("", result.wildFlyHome)
        assertEquals("128m", result.xms)
        assertEquals("512m", result.xmx)
        assertTrue(result.systemProperties.isEmpty())
    }

    fun testProfileDefaultsToStandaloneXml() {
        val config = createConfig()
        config.wildFlyHome = "/nonexistent/path"
        config.profile = "standalone.xml"

        editor.resetFrom(config)

        val result = createConfig()
        editor.applyTo(result)

        assertEquals("standalone.xml", result.profile)
    }

    fun testDetectsOnlyXmlProfiles() {
        val tempDir = Files.createTempDirectory("wildfly-detect")
        val configDir = File(tempDir.toFile(), "standalone/configuration")
        configDir.mkdirs()
        File(configDir, "standalone.xml").writeText("<server/>")
        File(configDir, "standalone-full.xml").writeText("<server/>")
        File(configDir, "not-xml.txt").writeText("ignore me")

        try {
            val config = createConfig()
            config.wildFlyHome = tempDir.toString()

            editor.resetFrom(config)

            val result = createConfig()
            editor.applyTo(result)

            // Should default to standalone.xml
            assertEquals("standalone.xml", result.profile)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }
}
