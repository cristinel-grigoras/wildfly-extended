package ro.gs1.idea.wildflyextended

data class WildFlyExtSettings(
    var xms: String = "128m",
    var xmx: String = "512m",
    var profile: String = "standalone.xml",
    var systemProperties: MutableList<DParam> = mutableListOf()
) {
    data class DParam(var key: String = "", var value: String = "")

    fun buildCommandPreview(wildFlyHome: String, serverType: ServerType = ServerType.WILDFLY): String {
        val home = wildFlyHome.ifBlank { "<WILDFLY_HOME>" }
        val isLegacy = serverType == ServerType.JBOSS_LEGACY
        val sb = StringBuilder("JAVA_OPTS=\"-Xms$xms -Xmx$xmx")
        if (!isLegacy && profile.isNotBlank()) {
            sb.append(" -Djboss.server.default.config=$profile")
        }
        for (dp in systemProperties) {
            if (dp.key.isNotBlank()) {
                sb.append(" -D${dp.key}=${dp.value}")
            }
        }
        sb.append("\"")
        val script = if (isLegacy) "run.sh" else "standalone.sh"
        sb.append(" $home/bin/$script")
        return sb.toString()
    }
}
