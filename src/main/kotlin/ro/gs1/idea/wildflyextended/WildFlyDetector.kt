package ro.gs1.idea.wildflyextended

import com.intellij.execution.configurations.RunConfigurationBase
import com.intellij.javaee.appServers.run.configuration.CommonModel
import com.intellij.javaee.oss.server.JavaeePersistentData
import java.io.File

enum class ServerType { WILDFLY, JBOSS_LEGACY, UNKNOWN }

object WildFlyDetector {

    fun detect(home: String): ServerType {
        if (home.isBlank()) return ServerType.UNKNOWN
        val homeDir = File(home)
        if (!homeDir.isDirectory) return ServerType.UNKNOWN
        if (File(homeDir, "bin/standalone.sh").exists()) return ServerType.WILDFLY
        if (File(homeDir, "bin/run.sh").exists()) return ServerType.JBOSS_LEGACY
        return ServerType.UNKNOWN
    }

    fun resolveHome(configuration: RunConfigurationBase<*>): String {
        try {
            if (configuration is CommonModel) {
                val server = configuration.applicationServer ?: return ""
                val data = server.persistentData
                if (data is JavaeePersistentData && !data.HOME.isNullOrBlank()) {
                    return data.HOME
                }
            }
        } catch (_: Exception) {
        }
        return ""
    }
}
