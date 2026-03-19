package ro.gs1.idea.wildflyextended

import com.intellij.execution.RunConfigurationExtension
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.configurations.JavaParameters
import com.intellij.execution.configurations.RunConfigurationBase
import com.intellij.execution.configurations.RuntimeConfigurationWarning
import com.intellij.execution.configurations.RunnerSettings
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.util.Key
import org.jdom.Element

class WildFlyExtRunConfigExtension : RunConfigurationExtension() {

    private val log = Logger.getInstance(WildFlyExtRunConfigExtension::class.java)

    override fun isApplicableFor(configuration: RunConfigurationBase<*>): Boolean {
        return configuration.type.id == "JBossConfiguration"
    }

    override fun getEditorTitle(): String = MyMessageBundle.message("extension.tab.title")

    override fun <P : RunConfigurationBase<*>> createEditor(configuration: P): SettingsEditor<P>? {
        @Suppress("UNCHECKED_CAST")
        return WildFlyExtTabEditor() as SettingsEditor<P>
    }

    override fun readExternal(runConfiguration: RunConfigurationBase<*>, element: Element) {
        val settings = WildFlyExtSettings()
        val ext = element.getChild(ELEMENT_NAME)
        if (ext != null) {
            settings.xms = ext.getAttributeValue("xms") ?: "128m"
            settings.xmx = ext.getAttributeValue("xmx") ?: "512m"
            settings.profile = ext.getAttributeValue("profile") ?: "standalone.xml"
            settings.systemProperties.clear()
            ext.getChild("systemProperties")?.getChildren("param")?.forEach { param ->
                val key = param.getAttributeValue("key") ?: ""
                val value = param.getAttributeValue("value") ?: ""
                if (key.isNotBlank()) {
                    settings.systemProperties.add(WildFlyExtSettings.DParam(key, value))
                }
            }
        }
        runConfiguration.putUserData(SETTINGS_KEY, settings)
    }

    override fun writeExternal(runConfiguration: RunConfigurationBase<*>, element: Element) {
        val settings = runConfiguration.getUserData(SETTINGS_KEY)
            ?: WildFlyExtSettings()
        val ext = Element(ELEMENT_NAME)
        ext.setAttribute("xms", settings.xms)
        ext.setAttribute("xmx", settings.xmx)
        ext.setAttribute("profile", settings.profile)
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
        element.addContent(ext)
    }

    override fun <T : RunConfigurationBase<*>> updateJavaParameters(
        configuration: T,
        params: JavaParameters,
        runnerSettings: RunnerSettings?
    ) {
        val settings = configuration.getUserData(SETTINGS_KEY) ?: return
        val home = WildFlyDetector.resolveHome(configuration)
        val serverType = WildFlyDetector.detect(home)
        log.info("updateJavaParameters called for ${configuration.name}, profile=${settings.profile}, serverType=$serverType")
        params.vmParametersList.add("-Xms${settings.xms}")
        params.vmParametersList.add("-Xmx${settings.xmx}")
        if (serverType != ServerType.JBOSS_LEGACY && settings.profile.isNotBlank()) {
            params.vmParametersList.add("-Djboss.server.default.config=${settings.profile}")
        }
        for (dp in settings.systemProperties) {
            if (dp.key.isNotBlank()) {
                params.vmParametersList.add("-D${dp.key}=${dp.value}")
            }
        }
    }

    override fun patchCommandLine(
        configuration: RunConfigurationBase<*>,
        runnerSettings: RunnerSettings?,
        cmdLine: GeneralCommandLine,
        runnerId: String
    ) {
        val settings = configuration.getUserData(SETTINGS_KEY) ?: return
        val home = WildFlyDetector.resolveHome(configuration)
        val serverType = WildFlyDetector.detect(home)
        log.info("patchCommandLine called for ${configuration.name}, serverType=$serverType")

        val javaOpts = buildString {
            append("-Xms${settings.xms} -Xmx${settings.xmx}")
            if (serverType != ServerType.JBOSS_LEGACY && settings.profile.isNotBlank()) {
                append(" -Djboss.server.default.config=${settings.profile}")
            }
            for (dp in settings.systemProperties) {
                if (dp.key.isNotBlank()) {
                    append(" -D${dp.key}=${dp.value}")
                }
            }
        }
        val existing = cmdLine.environment["JAVA_OPTS"] ?: ""
        cmdLine.environment["JAVA_OPTS"] = if (existing.isBlank()) javaOpts else "$existing $javaOpts"

        log.info("JAVA_OPTS=${cmdLine.environment["JAVA_OPTS"]}")
    }

    override fun validateConfiguration(configuration: RunConfigurationBase<*>, isExecution: Boolean) {
        val settings = configuration.getUserData(SETTINGS_KEY) ?: return
        val xms = settings.xms.removeSuffix("m").toIntOrNull() ?: 0
        val xmx = settings.xmx.removeSuffix("m").toIntOrNull() ?: 0
        if (xmx < xms) {
            throw RuntimeConfigurationWarning("Xmx (${xmx}m) must be greater than or equal to Xms (${xms}m)")
        }
    }

    override fun getSerializationId(): String = SERIALIZATION_ID

    companion object {
        const val ELEMENT_NAME = "wildfly-extended"
        const val SERIALIZATION_ID = "ro.gs1.idea.wildfly-extended"
        val SETTINGS_KEY = Key<WildFlyExtSettings>("WildFlyExtSettings")
    }
}
