package ro.gs1.idea.wildflyextended

import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.JavaCommandLineState
import com.intellij.execution.configurations.JavaParameters
import com.intellij.execution.runners.ExecutionEnvironment
import com.intellij.openapi.projectRoots.JavaSdk
import com.intellij.openapi.projectRoots.JavaSdkVersion
import com.intellij.openapi.projectRoots.ProjectJdkTable
import com.intellij.openapi.projectRoots.Sdk
import com.intellij.openapi.roots.ProjectRootManager
import com.intellij.packaging.artifacts.ArtifactManager
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Relative deployments folder: standalone/deployments (WildFly) or server/default/deploy (legacy JBoss). */
fun deploymentsPath(serverType: ServerType): String =
    if (serverType == ServerType.JBOSS_LEGACY) "server/default/deploy" else "standalone/deployments"

class WildFlyExtRunState(
    private val configuration: WildFlyExtRunConfiguration,
    environment: ExecutionEnvironment
) : JavaCommandLineState(environment) {

    override fun createJavaParameters(): JavaParameters {
        val settings = configuration.settings
        val home = settings.wildFlyHome

        if (home.isBlank() || !File(home).isDirectory) {
            throw ExecutionException("WildFly home directory not found: $home")
        }
        val serverType = WildFlyDetector.detect(home)
        if (serverType == ServerType.UNKNOWN) {
            throw ExecutionException("No WildFly (jboss-modules.jar) or legacy JBoss (bin/run.jar) found in: $home")
        }

        deployArtifacts(settings, serverType)

        val sdk = resolveJdk(settings.jdkHome)
        val spec = settings.buildLaunchSpec(serverType, jdk17OrNewer = isJdk17OrNewer(sdk))
        for (cp in spec.classPath) {
            if (!File(cp).isFile) throw ExecutionException("Launcher jar not found: $cp")
        }

        val params = JavaParameters()
        params.jdk = sdk
        params.mainClass = spec.mainClass
        spec.classPath.forEach { params.classPath.add(it) }
        params.vmParametersList.addAll(spec.vmArgs)
        params.programParametersList.addAll(spec.programArgs)
        params.workingDirectory = spec.workingDirectory
        return params
    }

    private fun resolveJdk(jdkHome: String): Sdk {
        if (jdkHome.isNotBlank()) {
            val sdk = ProjectJdkTable.getInstance().allJdks.find { it.homePath == jdkHome }
            if (sdk != null) return sdk
            throw ExecutionException("JDK not found at: $jdkHome")
        }
        return ProjectRootManager.getInstance(configuration.project).projectSdk
            ?: throw ExecutionException("No project JDK configured")
    }

    private fun isJdk17OrNewer(sdk: Sdk): Boolean {
        val javaSdk = JavaSdk.getInstance()
        val version = javaSdk.getVersion(sdk) ?: return false
        return version.isAtLeast(JavaSdkVersion.JDK_17)
    }

    private fun deployArtifacts(settings: WildFlyExtSettings, serverType: ServerType) {
        if (settings.deploymentArtifacts.isEmpty() && settings.externalDeployments.isEmpty()) return
        val deploymentsDir = File(settings.wildFlyHome, deploymentsPath(serverType))
        if (!deploymentsDir.isDirectory) {
            throw ExecutionException("Deployments directory not found: ${deploymentsDir.absolutePath}")
        }

        // Deploy project artifacts
        val manager = ArtifactManager.getInstance(configuration.project)
        for (name in settings.deploymentArtifacts) {
            val artifact = manager.findArtifact(name)
                ?: throw ExecutionException("Artifact '$name' not found in project. Check Project Structure → Artifacts.")
            val outputPath = artifact.outputFilePath
                ?: throw ExecutionException("Artifact '$name' has no output path configured.")
            val source = File(outputPath)
            if (!source.exists()) {
                throw ExecutionException("Artifact '$name' output not found at: $outputPath. Build the artifact first.")
            }
            copyToDeployments(source, deploymentsDir)
        }

        // Deploy external files/directories
        for (path in settings.externalDeployments) {
            val source = File(path)
            if (!source.exists()) {
                throw ExecutionException("External deployment not found: $path")
            }
            copyToDeployments(source, deploymentsDir)
        }
    }

    private fun copyToDeployments(source: File, deploymentsDir: File) {
        val target = File(deploymentsDir, source.name)
        if (source.isFile) {
            Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } else if (source.isDirectory) {
            source.copyRecursively(target, overwrite = true)
        }
    }
}
