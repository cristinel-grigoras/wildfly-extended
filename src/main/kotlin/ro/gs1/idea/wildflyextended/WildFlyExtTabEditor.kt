package ro.gs1.idea.wildflyextended

import com.intellij.execution.configurations.RunConfigurationBase
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.ui.ComboBox
import com.intellij.ui.components.JBTextField
import com.intellij.ui.table.JBTable
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.FlowLayout
import java.io.File
import javax.swing.*
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import javax.swing.table.DefaultTableModel
import javax.swing.text.AttributeSet
import javax.swing.text.PlainDocument


class WildFlyExtTabEditor : SettingsEditor<RunConfigurationBase<*>>() {

    private val profileCombo = ComboBox<String>()
    private val detectButton = JButton("Detect")
    private val xmsField = JBTextField("128", 6).apply { document = NumericDocument() }
    private val xmxField = JBTextField("512", 6).apply { document = NumericDocument() }
    private val paramsTableModel = DefaultTableModel(arrayOf("Key", "Value"), 0)
    private val paramsTable = JBTable(paramsTableModel)
    private val commandPreview = JTextArea(4, 80)
    private var currentWildFlyHome: String = ""
    private var updatingPreview = false
    private var currentServerType: ServerType = ServerType.UNKNOWN
    private val serverTypeLabel = JLabel()
    private lateinit var profileRow: JPanel
    private lateinit var profileStrut: java.awt.Component

    init {
        detectButton.addActionListener {
            updateServerType()
            if (currentServerType != ServerType.JBOSS_LEGACY) {
                detectProfiles()
            }
        }
        commandPreview.isEditable = false
        commandPreview.lineWrap = true
        commandPreview.wrapStyleWord = true
        commandPreview.font = commandPreview.font.deriveFont(11f)

        val onChange = Runnable {
            if (!updatingPreview) {
                updateCommandPreview()
                SwingUtilities.invokeLater { fireEditorStateChanged() }
            }
        }
        xmsField.document.addDocumentListener(SimpleDocListener(onChange))
        xmxField.document.addDocumentListener(SimpleDocListener(onChange))
        profileCombo.addActionListener { onChange.run() }
        paramsTableModel.addTableModelListener { onChange.run() }
    }

    private fun updateServerType() {
        currentServerType = WildFlyDetector.detect(currentWildFlyHome)
        serverTypeLabel.text = when (currentServerType) {
            ServerType.WILDFLY -> MyMessageBundle.message("editor.server.type.wildfly")
            ServerType.JBOSS_LEGACY -> MyMessageBundle.message("editor.server.type.jboss.legacy")
            ServerType.UNKNOWN -> MyMessageBundle.message("editor.server.type.unknown")
        }
        val showProfile = currentServerType != ServerType.JBOSS_LEGACY
        profileRow.isVisible = showProfile
        profileStrut.isVisible = showProfile
    }

    private fun detectProfiles() {
        val configDir = File(currentWildFlyHome, "standalone/configuration")
        val selected = profileCombo.selectedItem as? String
        profileCombo.removeAllItems()
        if (configDir.isDirectory) {
            configDir.listFiles { f -> f.isFile && f.extension == "xml" }
                ?.sortedBy { it.name }
                ?.forEach { profileCombo.addItem(it.name) }
        }
        if (selected != null) {
            profileCombo.selectedItem = selected
        }
        if (profileCombo.selectedItem == null && profileCombo.itemCount > 0) {
            for (i in 0 until profileCombo.itemCount) {
                if (profileCombo.getItemAt(i) == "standalone.xml") {
                    profileCombo.selectedIndex = i
                    return
                }
            }
            profileCombo.selectedIndex = 0
        }
    }

    private fun updateCommandPreview() {
        updatingPreview = true
        try {
            val settings = WildFlyExtSettings(
                xms = xmsField.text.trim() + "m",
                xmx = xmxField.text.trim() + "m",
                profile = profileCombo.selectedItem as? String ?: "standalone.xml"
            )
            for (i in 0 until paramsTableModel.rowCount) {
            val key = paramsTableModel.getValueAt(i, 0)?.toString() ?: ""
            val value = paramsTableModel.getValueAt(i, 1)?.toString() ?: ""
            if (key.isNotBlank()) {
                settings.systemProperties.add(WildFlyExtSettings.DParam(key, value))
            }
        }
        commandPreview.text = settings.buildCommandPreview(currentWildFlyHome, currentServerType)
        } finally {
            updatingPreview = false
        }
    }

    override fun resetEditorFrom(config: RunConfigurationBase<*>) {
        val settings = config.getUserData(WildFlyExtRunConfigExtension.SETTINGS_KEY)
            ?: WildFlyExtSettings()
        currentWildFlyHome = WildFlyDetector.resolveHome(config)
        updateServerType()
        xmsField.text = settings.xms.removeSuffix("m")
        xmxField.text = settings.xmx.removeSuffix("m")
        if (currentServerType != ServerType.JBOSS_LEGACY) {
            detectProfiles()
        }
        profileCombo.selectedItem = settings.profile
        paramsTableModel.rowCount = 0
        for (dp in settings.systemProperties) {
            paramsTableModel.addRow(arrayOf(dp.key, dp.value))
        }
        updateCommandPreview()
    }

    override fun applyEditorTo(config: RunConfigurationBase<*>) {
        val settings = WildFlyExtSettings()
        settings.xms = xmsField.text.trim() + "m"
        settings.xmx = xmxField.text.trim() + "m"
        settings.profile = profileCombo.selectedItem as? String ?: "standalone.xml"
        if (paramsTable.isEditing) {
            paramsTable.cellEditor.stopCellEditing()
        }
        for (i in 0 until paramsTableModel.rowCount) {
            val key = paramsTableModel.getValueAt(i, 0)?.toString() ?: ""
            val value = paramsTableModel.getValueAt(i, 1)?.toString() ?: ""
            if (key.isNotBlank()) {
                settings.systemProperties.add(WildFlyExtSettings.DParam(key, value))
            }
        }
        config.putUserData(WildFlyExtRunConfigExtension.SETTINGS_KEY, settings)
    }

    override fun createEditor(): JComponent {
        val panel = JPanel()
        panel.layout = BoxLayout(panel, BoxLayout.Y_AXIS)

        // Server type label
        serverTypeLabel.border = BorderFactory.createEmptyBorder(0, 0, 5, 0)
        panel.add(serverTypeLabel)

        // Profile row (stored as field for visibility toggling)
        profileRow = JPanel(BorderLayout(5, 0))
        profileRow.add(JLabel(MyMessageBundle.message("editor.profile.label")), BorderLayout.WEST)
        val profilePanel = JPanel(BorderLayout(5, 0))
        profilePanel.add(profileCombo, BorderLayout.CENTER)
        profilePanel.add(detectButton, BorderLayout.EAST)
        profileRow.add(profilePanel, BorderLayout.CENTER)
        profileRow.maximumSize = Dimension(Int.MAX_VALUE, profileCombo.preferredSize.height)
        panel.add(profileRow)
        profileStrut = Box.createVerticalStrut(10)
        panel.add(profileStrut)

        // Memory section
        val memoryPanel = JPanel(FlowLayout(FlowLayout.LEFT, 5, 0))
        memoryPanel.border = BorderFactory.createTitledBorder(
            MyMessageBundle.message("editor.memory.title")
        )
        memoryPanel.add(JLabel("Xms:"))
        memoryPanel.add(xmsField)
        memoryPanel.add(JLabel("MB"))
        memoryPanel.add(Box.createHorizontalStrut(15))
        memoryPanel.add(JLabel("Xmx:"))
        memoryPanel.add(xmxField)
        memoryPanel.add(JLabel("MB"))
        memoryPanel.maximumSize = Dimension(Int.MAX_VALUE, memoryPanel.preferredSize.height)
        panel.add(memoryPanel)
        panel.add(Box.createVerticalStrut(10))

        // -D Parameters section
        val paramsPanel = JPanel(BorderLayout(5, 5))
        paramsPanel.border = BorderFactory.createTitledBorder(
            MyMessageBundle.message("editor.params.title")
        )
        paramsTable.preferredScrollableViewportSize = Dimension(400, 120)
        paramsPanel.add(JScrollPane(paramsTable), BorderLayout.CENTER)

        val buttonPanel = JPanel(FlowLayout(FlowLayout.LEFT, 5, 0))
        val addButton = JButton("+")
        addButton.addActionListener { paramsTableModel.addRow(arrayOf("", "")) }
        val removeButton = JButton("-")
        removeButton.addActionListener {
            val row = paramsTable.selectedRow
            if (row >= 0) {
                paramsTableModel.removeRow(row)
            }
        }
        buttonPanel.add(addButton)
        buttonPanel.add(removeButton)
        paramsPanel.add(buttonPanel, BorderLayout.SOUTH)
        panel.add(paramsPanel)
        panel.add(Box.createVerticalStrut(10))

        // Command preview
        val previewPanel = JPanel(BorderLayout(5, 5))
        previewPanel.border = BorderFactory.createTitledBorder(
            MyMessageBundle.message("editor.preview.title")
        )
        previewPanel.add(JScrollPane(commandPreview), BorderLayout.CENTER)
        panel.add(previewPanel)

        return panel
    }

    private class SimpleDocListener(private val action: Runnable) : DocumentListener {
        override fun insertUpdate(e: DocumentEvent?) = action.run()
        override fun removeUpdate(e: DocumentEvent?) = action.run()
        override fun changedUpdate(e: DocumentEvent?) = action.run()
    }

    private class NumericDocument : PlainDocument() {
        override fun insertString(offs: Int, str: String?, a: AttributeSet?) {
            if (str != null && str.all { it.isDigit() }) {
                super.insertString(offs, str, a)
            }
        }
    }
}
