package ro.gs1.idea.wildflyextended

import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.projectRoots.ProjectJdkTable
import com.intellij.openapi.projectRoots.Sdk
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.components.JBTextField
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.Insets
import java.io.File
import javax.swing.*

class WildFlyExtSettingsEditor(private val project: Project) : SettingsEditor<WildFlyExtRunConfiguration>() {

    private val wildFlyHomeField = TextFieldWithBrowseButton()
    private val jdkCombo = ComboBox<JdkItem>()
    private val managementPortField = JBTextField("9990", 6).apply { document = NumericDocument() }
    private val usernameField = JBTextField(15)
    private val passwordField = JPasswordField(15)
    private val openBrowserCheckbox = JCheckBox(MyMessageBundle.message("editor.open.browser"), true)
    private val browserUrlField = JBTextField("http://localhost:8080", 30)
    private val onUpdateCombo = ComboBox(WildFlyExtSettings.UpdateAction.entries.toTypedArray())
    private val onFrameDeactivationCombo = ComboBox(WildFlyExtSettings.FrameDeactivationAction.entries.toTypedArray())

    init {
        wildFlyHomeField.addBrowseFolderListener(
            project,
            FileChooserDescriptorFactory.createSingleFolderDescriptor()
                .withTitle(MyMessageBundle.message("editor.wildfly.home.label"))
        )
        openBrowserCheckbox.addActionListener { browserUrlField.isEnabled = openBrowserCheckbox.isSelected }
        populateJdkCombo()
    }

    private fun populateJdkCombo() {
        jdkCombo.removeAllItems()
        jdkCombo.addItem(JdkItem(null, MyMessageBundle.message("editor.jdk.project")))
        for (sdk in ProjectJdkTable.getInstance().allJdks.sortedBy { it.name }) {
            jdkCombo.addItem(JdkItem(sdk, "${sdk.name} (${sdk.homePath})"))
        }
    }

    override fun resetEditorFrom(config: WildFlyExtRunConfiguration) {
        val s = config.settings
        wildFlyHomeField.text = s.wildFlyHome

        populateJdkCombo()
        if (s.jdkHome.isBlank()) {
            jdkCombo.selectedIndex = 0
        } else {
            for (i in 0 until jdkCombo.itemCount) {
                val item = jdkCombo.getItemAt(i)
                if (item.sdk?.homePath == s.jdkHome) {
                    jdkCombo.selectedIndex = i
                    break
                }
            }
        }

        managementPortField.text = s.managementPort.toString()
        usernameField.text = s.username
        passwordField.text = s.password
        openBrowserCheckbox.isSelected = s.openBrowserAfterLaunch
        browserUrlField.text = s.openBrowserUrl
        browserUrlField.isEnabled = s.openBrowserAfterLaunch
        onUpdateCombo.selectedItem = s.onUpdateAction
        onFrameDeactivationCombo.selectedItem = s.onFrameDeactivation
    }

    override fun applyEditorTo(config: WildFlyExtRunConfiguration) {
        val selectedJdk = (jdkCombo.selectedItem as? JdkItem)?.sdk
        config.settings.wildFlyHome = wildFlyHomeField.text.trim()
        config.settings.jdkHome = selectedJdk?.homePath ?: ""
        config.settings.managementPort = managementPortField.text.trim().toIntOrNull() ?: 9990
        config.settings.username = usernameField.text.trim()
        config.settings.password = String(passwordField.password)
        config.settings.openBrowserAfterLaunch = openBrowserCheckbox.isSelected
        config.settings.openBrowserUrl = browserUrlField.text.trim()
        config.settings.onUpdateAction = onUpdateCombo.selectedItem as? WildFlyExtSettings.UpdateAction
            ?: WildFlyExtSettings.UpdateAction.REDEPLOY
        config.settings.onFrameDeactivation = onFrameDeactivationCombo.selectedItem as? WildFlyExtSettings.FrameDeactivationAction
            ?: WildFlyExtSettings.FrameDeactivationAction.DO_NOTHING
    }

    override fun createEditor(): JComponent {
        val panel = JPanel()
        panel.layout = BoxLayout(panel, BoxLayout.Y_AXIS)

        // === Server Section ===
        val serverPanel = JPanel(GridBagLayout())
        serverPanel.border = BorderFactory.createTitledBorder(MyMessageBundle.message("editor.tab.server"))
        val gbc = GridBagConstraints().apply {
            insets = Insets(2, 5, 2, 5)
            anchor = GridBagConstraints.WEST
        }

        // WildFly Home
        gbc.gridx = 0; gbc.gridy = 0; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0.0
        serverPanel.add(JLabel(MyMessageBundle.message("editor.wildfly.home.label")), gbc)
        gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0
        serverPanel.add(wildFlyHomeField, gbc)
        gbc.gridx = 2; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0.0
        val autoDetect = JButton(MyMessageBundle.message("editor.autodetect.button"))
        autoDetect.addActionListener {
            val envHome = System.getenv("WILDFLY_HOME") ?: System.getenv("JBOSS_HOME")
            if (!envHome.isNullOrBlank() && File(envHome).isDirectory) {
                wildFlyHomeField.text = envHome
            }
        }
        serverPanel.add(autoDetect, gbc)

        // JRE
        gbc.gridx = 0; gbc.gridy = 1; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0.0
        serverPanel.add(JLabel(MyMessageBundle.message("editor.jdk.label")), gbc)
        gbc.gridx = 1; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0
        serverPanel.add(jdkCombo, gbc)
        gbc.gridwidth = 1

        // Management port
        gbc.gridx = 0; gbc.gridy = 2; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0.0
        serverPanel.add(JLabel(MyMessageBundle.message("editor.management.port")), gbc)
        gbc.gridx = 1; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0.0
        serverPanel.add(managementPortField, gbc)
        gbc.gridwidth = 1

        // Username
        gbc.gridx = 0; gbc.gridy = 3
        serverPanel.add(JLabel(MyMessageBundle.message("editor.username")), gbc)
        gbc.gridx = 1; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.NONE
        serverPanel.add(usernameField, gbc)
        gbc.gridwidth = 1

        // Password
        gbc.gridx = 0; gbc.gridy = 4
        serverPanel.add(JLabel(MyMessageBundle.message("editor.password")), gbc)
        gbc.gridx = 1; gbc.gridwidth = 2; gbc.fill = GridBagConstraints.NONE
        serverPanel.add(passwordField, gbc)
        gbc.gridwidth = 1

        serverPanel.maximumSize = Dimension(Int.MAX_VALUE, serverPanel.preferredSize.height)
        panel.add(serverPanel)
        panel.add(Box.createVerticalStrut(5))

        // === Open Browser ===
        val browserPanel = JPanel(FlowLayout(FlowLayout.LEFT, 5, 2))
        browserPanel.border = BorderFactory.createTitledBorder(MyMessageBundle.message("editor.after.launch"))
        browserPanel.add(openBrowserCheckbox)
        browserPanel.add(JLabel("URL:"))
        browserPanel.add(browserUrlField)
        browserPanel.maximumSize = Dimension(Int.MAX_VALUE, browserPanel.preferredSize.height)
        panel.add(browserPanel)
        panel.add(Box.createVerticalStrut(5))

        // === On Update / On Frame Deactivation ===
        val actionsPanel = JPanel(GridBagLayout())
        actionsPanel.border = BorderFactory.createTitledBorder(MyMessageBundle.message("editor.update.actions"))
        val agbc = GridBagConstraints().apply { insets = Insets(2, 5, 2, 5); anchor = GridBagConstraints.WEST }
        agbc.gridx = 0; agbc.gridy = 0
        actionsPanel.add(JLabel(MyMessageBundle.message("editor.on.update")), agbc)
        agbc.gridx = 1; agbc.fill = GridBagConstraints.HORIZONTAL; agbc.weightx = 1.0
        actionsPanel.add(onUpdateCombo, agbc)
        agbc.gridx = 0; agbc.gridy = 1; agbc.fill = GridBagConstraints.NONE; agbc.weightx = 0.0
        actionsPanel.add(JLabel(MyMessageBundle.message("editor.on.frame.deactivation")), agbc)
        agbc.gridx = 1; agbc.fill = GridBagConstraints.HORIZONTAL; agbc.weightx = 1.0
        actionsPanel.add(onFrameDeactivationCombo, agbc)
        actionsPanel.maximumSize = Dimension(Int.MAX_VALUE, actionsPanel.preferredSize.height)
        panel.add(actionsPanel)

        return panel
    }

    data class JdkItem(val sdk: Sdk?, private val label: String) {
        override fun toString() = label
    }

    private class NumericDocument : javax.swing.text.PlainDocument() {
        override fun insertString(offs: Int, str: String?, a: javax.swing.text.AttributeSet?) {
            if (str != null && str.all { it.isDigit() }) {
                super.insertString(offs, str, a)
            }
        }
    }
}
