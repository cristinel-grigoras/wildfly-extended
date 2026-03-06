package ro.gs1.idea.wildflyextended

import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.openapi.extensions.PluginId
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class PluginLoadTest : BasePlatformTestCase() {

    fun testListInstalledPlugins() {
        val plugins = PluginManagerCore.plugins
        println("=== Installed Plugins (${plugins.size}) ===")
        for (plugin in plugins.sortedBy { it.name }) {
            @Suppress("DEPRECATION")
            val status = if (plugin.isEnabled) "enabled" else "DISABLED"
            println("  [$status] ${plugin.name} (${plugin.pluginId})")
            if (!plugin.isEnabled) {
                val reason = PluginManagerCore.getLoadingError(plugin.pluginId)
                if (reason != null) {
                    println("           reason: $reason")
                }
            }
        }
        println("=== End ===")
    }

    fun testWildFlyExtendedPluginIsRegistered() {
        val pluginId = PluginId.getId("ro.gs1.idea.wildfly-extended")
        val descriptor = PluginManagerCore.getPlugin(pluginId)
        assertNotNull(
            "WildFly Extended plugin should be registered in the test sandbox",
            descriptor
        )
        println("WildFly Extended: version=${descriptor!!.version}, path=${descriptor.pluginPath}")

        val loadingError = PluginManagerCore.getLoadingError(pluginId)
        if (loadingError != null) {
            println("Loading error: $loadingError")
        }
    }
}
