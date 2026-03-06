package ro.gs1.idea.wildflyextended

data class WildFlyExtSettings(
    var xms: String = "128m",
    var xmx: String = "512m",
    var profile: String = "standalone.xml",
    var systemProperties: MutableList<DParam> = mutableListOf()
) {
    data class DParam(var key: String = "", var value: String = "")

    fun buildCommandPreview(wildFlyHome: String): String {
        val home = wildFlyHome.ifBlank { "<WILDFLY_HOME>" }
        val sb = StringBuilder("JAVA_OPTS=\"-Xms$xms -Xmx$xmx")
        sb.append(" -Djboss.server.default.config=$profile")
        for (dp in systemProperties) {
            if (dp.key.isNotBlank()) {
                sb.append(" -D${dp.key}=${dp.value}")
            }
        }
        sb.append("\"")
        sb.append(" $home/bin/standalone.sh")
        return sb.toString()
    }
}
