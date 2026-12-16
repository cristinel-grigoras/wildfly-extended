package ro.gs1.idea.wildflyextended

import com.intellij.openapi.options.SettingsEditor
import java.awt.BorderLayout
import java.awt.FlowLayout
import javax.swing.*

class WildFlyExtLogsEditor : SettingsEditor<WildFlyExtRunConfiguration>() {

    private val serverLogEnabled = JCheckBox("Show server.log in console", true)
    private val skipPreviousContent = JCheckBox("Skip previous content", true)
    private val showAllContent = JCheckBox("Show all file content", false)

    override fun resetEditorFrom(config: WildFlyExtRunConfiguration) {
        val home = config.settings.wildFlyHome
        if (home.isNotBlank()) {
            serverLogEnabled.text = "server.log  ($home/standalone/log/server.log)"
            serverLogEnabled.isEnabled = true
        } else {
            serverLogEnabled.text = "server.log (configure WildFly Home first)"
            serverLogEnabled.isEnabled = false
        }
    }

    override fun applyEditorTo(config: WildFlyExtRunConfiguration) {
        // Log files are managed via RunConfigurationBase.getAllLogFiles()
    }

    override fun createEditor(): JComponent {
        val panel = JPanel(BorderLayout(5, 10))
        panel.border = BorderFactory.createEmptyBorder(10, 10, 10, 10)

        val logsPanel = JPanel()
        logsPanel.layout = BoxLayout(logsPanel, BoxLayout.Y_AXIS)
        logsPanel.border = BorderFactory.createTitledBorder("Log Files")
        logsPanel.add(serverLogEnabled)
        logsPanel.add(Box.createVerticalStrut(5))

        val optionsPanel = JPanel(FlowLayout(FlowLayout.LEFT, 10, 0))
        optionsPanel.add(skipPreviousContent)
        optionsPanel.add(showAllContent)
        logsPanel.add(optionsPanel)

        panel.add(logsPanel, BorderLayout.NORTH)

        val infoPanel = JPanel(BorderLayout())
        infoPanel.border = BorderFactory.createTitledBorder("Info")
        val info = JTextArea(
            "The server.log file is automatically tailed in the 'Log' tab when WildFly is running.\n" +
            "Log output is also visible in the main console via stdout/stderr."
        )
        info.isEditable = false
        info.lineWrap = true
        info.wrapStyleWord = true
        info.isOpaque = false
        infoPanel.add(info, BorderLayout.CENTER)
        panel.add(infoPanel, BorderLayout.CENTER)

        return panel
    }
}
