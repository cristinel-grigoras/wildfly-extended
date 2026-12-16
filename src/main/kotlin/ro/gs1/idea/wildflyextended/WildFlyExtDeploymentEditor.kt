package ro.gs1.idea.wildflyextended

import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.ui.popup.PopupStep
import com.intellij.openapi.ui.popup.util.BaseListPopupStep
import com.intellij.packaging.artifacts.Artifact
import com.intellij.packaging.artifacts.ArtifactManager
import com.intellij.packaging.impl.run.BuildArtifactsBeforeRunTaskProvider
import com.intellij.ui.table.JBTable
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.FlowLayout
import javax.swing.*
import javax.swing.table.DefaultTableModel

class WildFlyExtDeploymentEditor(private val project: Project) : SettingsEditor<WildFlyExtRunConfiguration>() {

    private val tableModel = object : DefaultTableModel(arrayOf("Artifact", "Type", "Output Path"), 0) {
        override fun isCellEditable(row: Int, column: Int) = false
    }
    private val table = JBTable(tableModel)

    // Track artifact names for persistence
    private val artifactNames = mutableListOf<String>()

    override fun resetEditorFrom(config: WildFlyExtRunConfiguration) {
        tableModel.rowCount = 0
        artifactNames.clear()
        val manager = ArtifactManager.getInstance(project)
        for (name in config.settings.deploymentArtifacts) {
            val artifact = manager.findArtifact(name)
            if (artifact != null) {
                addArtifactRow(artifact)
            } else {
                // Artifact no longer exists — show as missing
                artifactNames.add(name)
                tableModel.addRow(arrayOf(name, "?", "<not found>"))
            }
        }
    }

    override fun applyEditorTo(config: WildFlyExtRunConfiguration) {
        config.settings.deploymentArtifacts.clear()
        config.settings.deploymentArtifacts.addAll(artifactNames)

        // Ensure "Build Artifact" before-run tasks are set for each deployed artifact
        val manager = ArtifactManager.getInstance(project)
        for (name in artifactNames) {
            val artifact = manager.findArtifact(name) ?: continue
            BuildArtifactsBeforeRunTaskProvider.setBuildArtifactBeforeRun(project, config, artifact)
        }
    }

    override fun createEditor(): JComponent {
        val panel = JPanel(BorderLayout(5, 5))
        panel.border = BorderFactory.createEmptyBorder(10, 10, 10, 10)

        // Info label
        val info = JLabel("Deploy project artifacts to standalone/deployments/ before server start.")
        panel.add(info, BorderLayout.NORTH)

        // Table
        table.preferredScrollableViewportSize = Dimension(500, table.rowHeight * 5)
        table.tableHeader.reorderingAllowed = false
        panel.add(JScrollPane(table), BorderLayout.CENTER)

        // Buttons
        val buttonPanel = JPanel(FlowLayout(FlowLayout.LEFT, 5, 5))
        val addButton = JButton("+")
        addButton.toolTipText = "Add artifact"
        addButton.addActionListener { showAddArtifactPopup(addButton) }
        val removeButton = JButton("-")
        removeButton.toolTipText = "Remove artifact"
        removeButton.addActionListener { removeSelectedArtifact() }
        buttonPanel.add(addButton)
        buttonPanel.add(removeButton)
        panel.add(buttonPanel, BorderLayout.SOUTH)

        return panel
    }

    private fun showAddArtifactPopup(component: JComponent) {
        val manager = ArtifactManager.getInstance(project)
        val allArtifacts = manager.sortedArtifacts
        val available = allArtifacts.filter { it.name !in artifactNames }

        if (available.isEmpty()) {
            JBPopupFactory.getInstance()
                .createMessage("No artifacts available. Create artifacts in Project Structure → Artifacts.")
                .showUnderneathOf(component)
            return
        }

        val step = object : BaseListPopupStep<Artifact>("Select Artifact to Deploy", available) {
            override fun getTextFor(value: Artifact): String {
                return "${value.name} (${value.artifactType.presentableName})"
            }

            override fun getIconFor(value: Artifact): Icon? {
                return value.artifactType.icon
            }

            override fun onChosen(selectedValue: Artifact, finalChoice: Boolean): PopupStep<*>? {
                if (finalChoice) {
                    SwingUtilities.invokeLater { addArtifact(selectedValue) }
                }
                return FINAL_CHOICE
            }
        }

        JBPopupFactory.getInstance()
            .createListPopup(step)
            .showUnderneathOf(component)
    }

    private fun addArtifact(artifact: Artifact) {
        if (artifact.name in artifactNames) return
        addArtifactRow(artifact)
        fireEditorStateChanged()
    }

    private fun addArtifactRow(artifact: Artifact) {
        artifactNames.add(artifact.name)
        tableModel.addRow(arrayOf(
            artifact.name,
            artifact.artifactType.presentableName,
            artifact.outputFilePath ?: artifact.outputPath ?: ""
        ))
    }

    private fun removeSelectedArtifact() {
        val row = table.selectedRow
        if (row >= 0) {
            artifactNames.removeAt(row)
            tableModel.removeRow(row)
            fireEditorStateChanged()
        }
    }
}
