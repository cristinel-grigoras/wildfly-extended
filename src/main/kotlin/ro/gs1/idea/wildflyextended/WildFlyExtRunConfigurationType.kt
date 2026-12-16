package ro.gs1.idea.wildflyextended

import com.intellij.execution.configurations.ConfigurationFactory
import com.intellij.execution.configurations.ConfigurationType
import com.intellij.execution.configurations.ConfigurationTypeBase
import com.intellij.execution.configurations.RunConfiguration
import com.intellij.icons.AllIcons
import com.intellij.openapi.project.Project

class WildFlyExtRunConfigurationType : ConfigurationTypeBase(
    ID,
    DISPLAY_NAME,
    DESCRIPTION,
    AllIcons.RunConfigurations.Application
) {
    init {
        addFactory(WildFlyExtConfigurationFactory(this))
    }

    companion object {
        const val ID = "WildFlyExtConfiguration"
        const val DISPLAY_NAME = "WildFly Extended"
        const val DESCRIPTION = "Launch WildFly via java + jboss-modules.jar (bypassing standalone.sh)"
    }
}

class WildFlyExtConfigurationFactory(type: ConfigurationType) : ConfigurationFactory(type) {

    override fun getId(): String = WildFlyExtRunConfigurationType.ID

    override fun createTemplateConfiguration(project: Project): RunConfiguration {
        val config = WildFlyExtRunConfiguration(project, this, "WildFly Extended")
        config.settings.systemProperties.addAll(
            WildFlyExtSettings.DEFAULT_SYSTEM_PROPERTIES.map { it.copy() }
        )
        return config
    }

    override fun getOptionsClass() = WildFlyExtRunConfigurationOptions::class.java
}
