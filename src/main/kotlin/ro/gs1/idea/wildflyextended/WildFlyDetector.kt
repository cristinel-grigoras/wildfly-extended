package ro.gs1.idea.wildflyextended

import java.io.File

enum class ServerType { WILDFLY, JBOSS_LEGACY, UNKNOWN }

object WildFlyDetector {

    fun detect(home: String): ServerType {
        if (home.isBlank()) return ServerType.UNKNOWN
        val homeDir = File(home)
        if (!homeDir.isDirectory) return ServerType.UNKNOWN
        if (File(homeDir, "bin/standalone.sh").exists() || File(homeDir, "jboss-modules.jar").isFile) {
            return ServerType.WILDFLY
        }
        if (File(homeDir, "bin/run.sh").exists() || File(homeDir, "bin/run.jar").isFile) {
            return ServerType.JBOSS_LEGACY
        }
        return ServerType.UNKNOWN
    }
}
