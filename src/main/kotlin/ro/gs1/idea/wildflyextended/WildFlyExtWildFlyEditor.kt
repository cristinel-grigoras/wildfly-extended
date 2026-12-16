package ro.gs1.idea.wildflyextended

import com.intellij.openapi.options.SettingsEditor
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
import com.intellij.openapi.ui.ComboBox

class WildFlyExtWildFlyEditor : SettingsEditor<WildFlyExtRunConfiguration>() {

    private val profileCombo = ComboBox<String>()
    private val detectButton = JButton(MyMessageBundle.message("editor.detect.button"))
    private val xmsField = JBTextField("128", 6).apply { document = NumericDocument() }
    private val xmxField = JBTextField("512", 6).apply { document = NumericDocument() }
    private val paramsTableModel = DefaultTableModel(arrayOf("Key", "Value"), 0)
    private val paramsTable = JBTable(paramsTableModel)
    private val commandPreview = JTextArea(8, 80)
    private var updating = false
    private var wildFlyHome = ""
    private var serverType = ServerType.UNKNOWN
    private val serverTypeLabel = JLabel()
    private val profilePanel = JPanel(FlowLayout(FlowLayout.LEFT, 5, 2))

    init {
        profileCombo.isEditable = true
        detectButton.addActionListener { detectProfiles() }
        commandPreview.isEditable = false
        commandPreview.lineWrap = true
        commandPreview.wrapStyleWord = true
        commandPreview.font = commandPreview.font.deriveFont(11f)

        val onChange = Runnable {
            if (!updating) updateCommandPreview()
        }
        xmsField.document.addDocumentListener(SimpleDocListener(onChange))
        xmxField.document.addDocumentListener(SimpleDocListener(onChange))
        profileCombo.addActionListener { onChange.run() }
        paramsTableModel.addTableModelListener { onChange.run() }
    }

    private fun detectProfiles() {
        val configDir = File(wildFlyHome, "standalone/configuration")
        val selected = profileCombo.selectedItem as? String
        profileCombo.removeAllItems()
        if (configDir.isDirectory) {
            configDir.listFiles { f -> f.isFile && f.extension == "xml" }
                ?.sortedBy { it.name }
                ?.forEach { profileCombo.addItem(it.name) }
        }
        if (selected != null) profileCombo.selectedItem = selected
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
        updating = true
        try {
            val settings = WildFlyExtSettings(
                wildFlyHome = wildFlyHome,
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
            commandPreview.text = settings.buildCommandPreview(serverType)
        } finally {
            updating = false
        }
    }

    private fun updateServerType() {
        serverType = WildFlyDetector.detect(wildFlyHome)
        serverTypeLabel.text = when (serverType) {
            ServerType.WILDFLY -> MyMessageBundle.message("editor.server.type.wildfly")
            ServerType.JBOSS_LEGACY -> MyMessageBundle.message("editor.server.type.jboss.legacy")
            ServerType.UNKNOWN -> MyMessageBundle.message("editor.server.type.unknown")
        }
        // Legacy JBoss AS has no standalone/configuration profiles
        profilePanel.isVisible = serverType != ServerType.JBOSS_LEGACY
    }

    override fun resetEditorFrom(config: WildFlyExtRunConfiguration) {
        updating = true
        try {
            val s = config.settings
            wildFlyHome = s.wildFlyHome
            updateServerType()
            xmsField.text = s.xms.removeSuffix("m")
            xmxField.text = s.xmx.removeSuffix("m")
            if (s.wildFlyHome.isNotBlank() && serverType != ServerType.JBOSS_LEGACY) detectProfiles()
            profileCombo.selectedItem = s.profile
            paramsTableModel.rowCount = 0
            for (dp in s.systemProperties) {
                paramsTableModel.addRow(arrayOf(dp.key, dp.value))
            }
        } finally {
            updating = false
        }
        updateCommandPreview()
    }

    override fun applyEditorTo(config: WildFlyExtRunConfiguration) {
        if (paramsTable.isEditing) paramsTable.cellEditor.stopCellEditing()
        config.settings.profile = profileCombo.selectedItem as? String ?: "standalone.xml"
        config.settings.xms = xmsField.text.trim() + "m"
        config.settings.xmx = xmxField.text.trim() + "m"
        config.settings.systemProperties.clear()
        for (i in 0 until paramsTableModel.rowCount) {
            val key = paramsTableModel.getValueAt(i, 0)?.toString() ?: ""
            val value = paramsTableModel.getValueAt(i, 1)?.toString() ?: ""
            if (key.isNotBlank()) {
                config.settings.systemProperties.add(WildFlyExtSettings.DParam(key, value))
            }
        }
    }

    override fun createEditor(): JComponent {
        val panel = JPanel()
        panel.layout = BoxLayout(panel, BoxLayout.Y_AXIS)

        // === Server type ===
        val serverTypeRow = JPanel(FlowLayout(FlowLayout.LEFT, 5, 2))
        serverTypeRow.add(serverTypeLabel)
        serverTypeRow.maximumSize = Dimension(Int.MAX_VALUE, serverTypeRow.preferredSize.height)
        panel.add(serverTypeRow)

        // === Profile ===
        profilePanel.border = BorderFactory.createTitledBorder(MyMessageBundle.message("editor.profile.label"))
        profileCombo.preferredSize = Dimension(300, profileCombo.preferredSize.height)
        profilePanel.add(profileCombo)
        profilePanel.add(detectButton)
        profilePanel.maximumSize = Dimension(Int.MAX_VALUE, profilePanel.preferredSize.height)
        panel.add(profilePanel)
        panel.add(Box.createVerticalStrut(5))

        // === Memory ===
        val memoryPanel = JPanel(FlowLayout(FlowLayout.LEFT, 5, 0))
        memoryPanel.border = BorderFactory.createTitledBorder(MyMessageBundle.message("editor.memory.title"))
        memoryPanel.add(JLabel("Xms:"))
        memoryPanel.add(xmsField)
        memoryPanel.add(JLabel("MB"))
        memoryPanel.add(Box.createHorizontalStrut(15))
        memoryPanel.add(JLabel("Xmx:"))
        memoryPanel.add(xmxField)
        memoryPanel.add(JLabel("MB"))
        memoryPanel.maximumSize = Dimension(Int.MAX_VALUE, memoryPanel.preferredSize.height)
        panel.add(memoryPanel)
        panel.add(Box.createVerticalStrut(5))

        // === -D Parameters ===
        val paramsPanel = JPanel(BorderLayout(5, 5))
        paramsPanel.border = BorderFactory.createTitledBorder(MyMessageBundle.message("editor.params.title"))
        paramsTable.preferredScrollableViewportSize = Dimension(400, paramsTable.rowHeight * 5)
        paramsPanel.add(JScrollPane(paramsTable), BorderLayout.CENTER)
        val buttonPanel = JPanel(FlowLayout(FlowLayout.LEFT, 5, 0))
        val addButton = JButton("+")
        addButton.addActionListener { paramsTableModel.addRow(arrayOf("", "")) }
        val removeButton = JButton("-")
        removeButton.addActionListener {
            val row = paramsTable.selectedRow
            if (row >= 0) paramsTableModel.removeRow(row)
        }
        val defaultsButton = JButton("Defaults")
        defaultsButton.toolTipText = "Add missing default WildFly system properties"
        defaultsButton.addActionListener { addMissingDefaults() }
        buttonPanel.add(addButton)
        buttonPanel.add(removeButton)
        buttonPanel.add(defaultsButton)
        paramsPanel.add(buttonPanel, BorderLayout.SOUTH)
        panel.add(paramsPanel)
        panel.add(Box.createVerticalStrut(5))

        // === Command Preview ===
        val previewPanel = JPanel(BorderLayout(5, 5))
        previewPanel.border = BorderFactory.createTitledBorder(MyMessageBundle.message("editor.preview.title"))
        previewPanel.add(JScrollPane(commandPreview), BorderLayout.CENTER)
        panel.add(previewPanel)

        return panel
    }

    private fun addMissingDefaults() {
        val existingKeys = mutableSetOf<String>()
        for (i in 0 until paramsTableModel.rowCount) {
            existingKeys.add(paramsTableModel.getValueAt(i, 0)?.toString() ?: "")
        }
        for (dp in WildFlyExtSettings.DEFAULT_SYSTEM_PROPERTIES) {
            if (dp.key !in existingKeys) {
                paramsTableModel.addRow(arrayOf(dp.key, dp.value))
            }
        }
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
