package ro.gs1.idea.wildflyextended

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.jdom.Element

class WildFlyExtRunConfigurationTest : BasePlatformTestCase() {

    private lateinit var configType: WildFlyExtRunConfigurationType
    private lateinit var config: WildFlyExtRunConfiguration

    override fun setUp() {
        super.setUp()
        configType = WildFlyExtRunConfigurationType()
        val factory = configType.configurationFactories[0]
        config = WildFlyExtRunConfiguration(project, factory, "Test")
    }

    fun testDefaultValues() {
        assertEquals("", config.wildFlyHome)
        assertEquals("standalone.xml", config.profile)
        assertEquals("128m", config.xms)
        assertEquals("512m", config.xmx)
        assertTrue(config.systemProperties.isEmpty())
    }

    fun testWriteAndReadExternal() {
        config.serverName = "MyServer"
        config.wildFlyHome = "/opt/wildfly"
        config.profile = "standalone-full.xml"
        config.xms = "256m"
        config.xmx = "1024m"
        config.systemProperties.add(WildFlyExtRunConfiguration.DParam("foo.bar", "baz"))
        config.systemProperties.add(WildFlyExtRunConfiguration.DParam("debug", "true"))

        val element = Element("configuration")
        config.writeExternal(element)

        // Create a fresh config and read back
        val factory = configType.configurationFactories[0]
        val restored = WildFlyExtRunConfiguration(project, factory, "Restored")
        restored.readExternal(element)

        assertEquals("MyServer", restored.serverName)
        assertEquals("/opt/wildfly", restored.wildFlyHome)
        assertEquals("standalone-full.xml", restored.profile)
        assertEquals("256m", restored.xms)
        assertEquals("1024m", restored.xmx)
        assertEquals(2, restored.systemProperties.size)
        assertEquals("foo.bar", restored.systemProperties[0].key)
        assertEquals("baz", restored.systemProperties[0].value)
        assertEquals("debug", restored.systemProperties[1].key)
        assertEquals("true", restored.systemProperties[1].value)
    }

    fun testReadExternalWithNoSystemProperties() {
        config.wildFlyHome = "/opt/wildfly"

        val element = Element("configuration")
        config.writeExternal(element)

        val factory = configType.configurationFactories[0]
        val restored = WildFlyExtRunConfiguration(project, factory, "Restored")
        restored.readExternal(element)

        assertTrue(restored.systemProperties.isEmpty())
    }

    fun testBlankKeySystemPropertiesAreSkipped() {
        config.systemProperties.add(WildFlyExtRunConfiguration.DParam("", "ignored"))
        config.systemProperties.add(WildFlyExtRunConfiguration.DParam("valid", "kept"))

        val element = Element("configuration")
        config.writeExternal(element)

        val factory = configType.configurationFactories[0]
        val restored = WildFlyExtRunConfiguration(project, factory, "Restored")
        restored.readExternal(element)

        assertEquals(1, restored.systemProperties.size)
        assertEquals("valid", restored.systemProperties[0].key)
    }
}
