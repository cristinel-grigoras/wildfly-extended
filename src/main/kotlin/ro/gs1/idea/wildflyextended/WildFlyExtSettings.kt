package ro.gs1.idea.wildflyextended

import java.io.File

data class WildFlyExtSettings(
    var wildFlyHome: String = "",
    var jdkHome: String = "",
    var xms: String = "128m",
    var xmx: String = "512m",
    var profile: String = "standalone.xml",
    var managementPort: Int = 9990,
    var username: String = "",
    var password: String = "",
    var openBrowserAfterLaunch: Boolean = true,
    var openBrowserUrl: String = "http://localhost:8080",
    var onUpdateAction: UpdateAction = UpdateAction.REDEPLOY,
    var onFrameDeactivation: FrameDeactivationAction = FrameDeactivationAction.DO_NOTHING,
    var systemProperties: MutableList<DParam> = mutableListOf(),
    var deploymentArtifacts: MutableList<String> = mutableListOf(),
    var externalDeployments: MutableList<String> = mutableListOf(),
    var envVarsRun: MutableMap<String, String> = mutableMapOf(),
    var envVarsDebug: MutableMap<String, String> = mutableMapOf(),
    var envVarsCoverage: MutableMap<String, String> = mutableMapOf(),
    var passParentEnvs: Boolean = true
) {
    data class DParam(var key: String = "", var value: String = "")

    companion object {
        val DEFAULT_SYSTEM_PROPERTIES = listOf(
            DParam("java.net.preferIPv4Stack", "true"),
            DParam("jboss.modules.system.pkgs", "org.jboss.byteman"),
            DParam("java.awt.headless", "true"),
            DParam("org.jboss.logmanager.nocolor", "true"),
            DParam("org.jboss.resolver.warning", "true"),
            DParam("sun.rmi.dgc.client.gcInterval", "3600000"),
            DParam("sun.rmi.dgc.server.gcInterval", "3600000"),
        )
    }

    enum class StartupMode(val displayName: String) {
        RUN("Run"),
        DEBUG("Debug"),
        COVERAGE("Code Coverage");

        override fun toString() = displayName
    }

    enum class UpdateAction(val displayName: String) {
        DO_NOTHING("Do nothing"),
        REDEPLOY("Redeploy"),
        RESTART_SERVER("Restart server");

        override fun toString() = displayName
    }

    enum class FrameDeactivationAction(val displayName: String) {
        DO_NOTHING("Do nothing"),
        UPDATE_RESOURCES("Update resources"),
        UPDATE_CLASSES_AND_RESOURCES("Update classes and resources");

        override fun toString() = displayName
    }

    /** Builds the java launch command for the given server type (shared by run state and preview). */
    fun buildLaunchSpec(serverType: ServerType, jdk17OrNewer: Boolean = false): LaunchSpec {
        val home = wildFlyHome.ifBlank { "<WILDFLY_HOME>" }
        val vmArgs = mutableListOf("-Xms$xms", "-Xmx$xmx")
        val userArgs = systemProperties.filter { it.key.isNotBlank() }.map { "-D${it.key}=${it.value}" }

        if (serverType == ServerType.JBOSS_LEGACY) {
            // Mirrors bin/run.sh of JBoss AS 4-6
            vmArgs += "-Dprogram.name=run.sh"
            vmArgs += "-Djava.endorsed.dirs=$home/lib/endorsed"
            vmArgs += userArgs
            return LaunchSpec(
                mainClass = "org.jboss.Main",
                classPath = listOf("$home/bin/run.jar"),
                vmArgs = vmArgs,
                programArgs = emptyList(),
                workingDirectory = "$home/bin"
            )
        }

        // WildFly / JBoss AS 7+ (UNKNOWN falls back to this): mirrors bin/standalone.sh
        vmArgs += "-Djboss.home.dir=$home"
        vmArgs += "-Dorg.jboss.boot.log.file=$home/standalone/log/boot.log"
        vmArgs += "-Dlogging.configuration=file:$home/standalone/configuration/logging.properties"
        vmArgs += "-Djboss.server.base.dir=$home/standalone"
        vmArgs += "-Djboss.server.config.dir=$home/standalone/configuration"
        if (profile.isNotBlank()) vmArgs += "-Djboss.server.default.config=$profile"
        vmArgs += "-Djboss.bind.address.management=localhost"
        vmArgs += userArgs
        if (jdk17OrNewer) {
            vmArgs += "--add-exports=java.base/sun.nio.ch=ALL-UNNAMED"
            vmArgs += "--add-exports=jdk.unsupported/sun.misc=ALL-UNNAMED"
            vmArgs += "--add-exports=jdk.unsupported/sun.reflect=ALL-UNNAMED"
            vmArgs += "--add-modules=java.se"
        }
        return LaunchSpec(
            mainClass = "org.jboss.modules.Main",
            classPath = listOf("$home/jboss-modules.jar"),
            vmArgs = vmArgs,
            programArgs = listOf("-mp", "$home/modules", "org.jboss.as.standalone"),
            workingDirectory = home
        )
    }

    fun buildCommandPreview(serverType: ServerType = WildFlyDetector.detect(wildFlyHome)): String {
        val spec = buildLaunchSpec(serverType)
        val jdk = jdkHome.ifBlank { "<PROJECT_JDK>" }
        val lines = mutableListOf("$jdk/bin/java")
        spec.vmArgs.forEach { lines += "  $it" }
        lines += "  -cp ${spec.classPath.joinToString(File.pathSeparator)}"
        lines += "  ${spec.mainClass}"
        spec.programArgs.forEach { lines += "  $it" }
        return lines.joinToString(" \\\n")
    }

    data class LaunchSpec(
        val mainClass: String,
        val classPath: List<String>,
        val vmArgs: List<String>,
        val programArgs: List<String>,
        val workingDirectory: String
    )
}
