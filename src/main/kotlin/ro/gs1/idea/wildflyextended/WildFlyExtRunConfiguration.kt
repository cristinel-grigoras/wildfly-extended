package ro.gs1.idea.wildflyextended

import com.intellij.credentialStore.CredentialAttributes
import com.intellij.credentialStore.Credentials
import com.intellij.execution.Executor
import com.intellij.execution.configurations.*
import com.intellij.execution.runners.ExecutionEnvironment
import com.intellij.ide.passwordSafe.PasswordSafe
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.options.SettingsEditorGroup
import com.intellij.openapi.project.Project
import org.jdom.Element
import java.io.File

class WildFlyExtRunConfiguration(
    project: Project,
    factory: ConfigurationFactory,
    name: String
) : RunConfigurationBase<WildFlyExtRunConfigurationOptions>(project, factory, name) {

    var settings = WildFlyExtSettings()

    override fun getConfigurationEditor(): SettingsEditor<out RunConfiguration> {
        val group = SettingsEditorGroup<WildFlyExtRunConfiguration>()
        group.addEditor(MyMessageBundle.message("editor.tab.server"), WildFlyExtSettingsEditor(project))
        group.addEditor(MyMessageBundle.message("editor.tab.wildfly"), WildFlyExtWildFlyEditor())
        group.addEditor(MyMessageBundle.message("editor.deployment.title"), WildFlyExtDeploymentEditor(project))
        group.addEditor(MyMessageBundle.message("editor.logs.title"), WildFlyExtLogsEditor())
        return group
    }

    override fun getState(executor: Executor, environment: ExecutionEnvironment): RunProfileState {
        return WildFlyExtRunState(this, environment)
    }

    override fun checkConfiguration() {
        val home = settings.wildFlyHome
        if (home.isBlank()) {
            throw RuntimeConfigurationError(MyMessageBundle.message("validation.wildfly.home.empty"))
        }
        if (!File(home).isDirectory) {
            throw RuntimeConfigurationError(MyMessageBundle.message("validation.wildfly.home.not.found", home))
        }
        if (WildFlyDetector.detect(home) == ServerType.UNKNOWN) {
            throw RuntimeConfigurationError(MyMessageBundle.message("validation.jboss.modules.not.found", home))
        }
        val xms = settings.xms.removeSuffix("m").toIntOrNull() ?: 0
        val xmx = settings.xmx.removeSuffix("m").toIntOrNull() ?: 0
        if (xmx < xms) {
            throw RuntimeConfigurationWarning(
                MyMessageBundle.message("validation.memory", xmx, xms)
            )
        }
    }

    override fun readExternal(element: Element) {
        super.readExternal(element)
        val ext = element.getChild(ELEMENT_NAME) ?: return
        val username = ext.getAttributeValue("username") ?: ""
        settings = WildFlyExtSettings(
            wildFlyHome = ext.getAttributeValue("wildFlyHome") ?: "",
            jdkHome = ext.getAttributeValue("jdkHome") ?: "",
            xms = ext.getAttributeValue("xms") ?: "128m",
            xmx = ext.getAttributeValue("xmx") ?: "512m",
            profile = ext.getAttributeValue("profile") ?: "standalone.xml",
            managementPort = ext.getAttributeValue("managementPort")?.toIntOrNull() ?: 9990,
            username = username,
            password = loadPassword(username),
            openBrowserAfterLaunch = ext.getAttributeValue("openBrowser")?.toBooleanStrictOrNull() ?: true,
            openBrowserUrl = ext.getAttributeValue("openBrowserUrl") ?: "http://localhost:8080",
            onUpdateAction = ext.getAttributeValue("onUpdate")?.let {
                try { WildFlyExtSettings.UpdateAction.valueOf(it) } catch (_: Exception) { null }
            } ?: WildFlyExtSettings.UpdateAction.REDEPLOY,
            onFrameDeactivation = ext.getAttributeValue("onFrameDeactivation")?.let {
                try { WildFlyExtSettings.FrameDeactivationAction.valueOf(it) } catch (_: Exception) { null }
            } ?: WildFlyExtSettings.FrameDeactivationAction.DO_NOTHING
        )
        ext.getChild("systemProperties")?.getChildren("param")?.forEach { param ->
            val key = param.getAttributeValue("key") ?: ""
            val value = param.getAttributeValue("value") ?: ""
            if (key.isNotBlank()) {
                settings.systemProperties.add(WildFlyExtSettings.DParam(key, value))
            }
        }
        ext.getChild("deployments")?.getChildren("artifact")?.forEach { artifact ->
            val name = artifact.getAttributeValue("name") ?: ""
            if (name.isNotBlank()) {
                settings.deploymentArtifacts.add(name)
            }
        }
    }

    override fun writeExternal(element: Element) {
        super.writeExternal(element)
        val ext = Element(ELEMENT_NAME)
        ext.setAttribute("wildFlyHome", settings.wildFlyHome)
        ext.setAttribute("jdkHome", settings.jdkHome)
        ext.setAttribute("xms", settings.xms)
        ext.setAttribute("xmx", settings.xmx)
        ext.setAttribute("profile", settings.profile)
        ext.setAttribute("managementPort", settings.managementPort.toString())
        ext.setAttribute("username", settings.username)
        savePassword(settings.username, settings.password)
        ext.setAttribute("openBrowser", settings.openBrowserAfterLaunch.toString())
        ext.setAttribute("openBrowserUrl", settings.openBrowserUrl)
        ext.setAttribute("onUpdate", settings.onUpdateAction.name)
        ext.setAttribute("onFrameDeactivation", settings.onFrameDeactivation.name)
        if (settings.systemProperties.isNotEmpty()) {
            val propsElement = Element("systemProperties")
            for (dp in settings.systemProperties) {
                if (dp.key.isNotBlank()) {
                    val paramElement = Element("param")
                    paramElement.setAttribute("key", dp.key)
                    paramElement.setAttribute("value", dp.value)
                    propsElement.addContent(paramElement)
                }
            }
            ext.addContent(propsElement)
        }
        if (settings.deploymentArtifacts.isNotEmpty()) {
            val deploymentsElement = Element("deployments")
            for (artifactName in settings.deploymentArtifacts) {
                if (artifactName.isNotBlank()) {
                    val artifactElement = Element("artifact")
                    artifactElement.setAttribute("name", artifactName)
                    deploymentsElement.addContent(artifactElement)
                }
            }
            ext.addContent(deploymentsElement)
        }
        element.addContent(ext)
    }

    override fun getAllLogFiles(): ArrayList<LogFileOptions> {
        val logs = super.getAllLogFiles()
        if (settings.wildFlyHome.isNotBlank()) {
            val logDir = if (WildFlyDetector.detect(settings.wildFlyHome) == ServerType.JBOSS_LEGACY)
                "server/default/log" else "standalone/log"
            val serverLogPath = "${settings.wildFlyHome}/$logDir/server.log"
            logs.add(LogFileOptions("Server Log", serverLogPath, true, true, true))
        }
        return logs
    }

    private fun credentialAttributes(username: String): CredentialAttributes {
        return CredentialAttributes("WildFlyExtended:${project.name}:${name}", username)
    }

    private fun savePassword(username: String, password: String) {
        if (username.isNotBlank()) {
            PasswordSafe.instance.set(credentialAttributes(username), Credentials(username, password))
        }
    }

    private fun loadPassword(username: String): String {
        if (username.isBlank()) return ""
        val credentials = PasswordSafe.instance.get(credentialAttributes(username))
        return credentials?.getPasswordAsString() ?: ""
    }

    companion object {
        const val ELEMENT_NAME = "wildfly-extended"
    }
}
