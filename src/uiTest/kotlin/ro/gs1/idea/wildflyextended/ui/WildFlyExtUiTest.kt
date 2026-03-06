package ro.gs1.idea.wildflyextended.ui

import com.intellij.remoterobot.RemoteRobot
import com.intellij.remoterobot.fixtures.*
import com.intellij.remoterobot.search.locators.byXpath
import com.intellij.remoterobot.utils.keyboard
import com.intellij.remoterobot.utils.waitFor
import org.junit.After
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import java.awt.event.KeyEvent
import java.time.Duration

/**
 * UI test for the WildFly Extended run configuration editor.
 *
 * Prerequisites:
 *   1. Start the IDE with robot-server: ./gradlew runIdeForUiTests
 *   2. Open any project in the IDE
 *   3. Run this test:  ./gradlew uiTest
 */
class WildFlyExtUiTest {

    private lateinit var robot: RemoteRobot

    @Before
    fun setUp() {
        robot = RemoteRobot("http://127.0.0.1:8082")
        // Verify robot server is reachable and a project is open
        try {
            robot.find<ComponentFixture>(
                byXpath("//div[@class='IdeFrameImpl']"),
                Duration.ofSeconds(10)
            )
        } catch (e: Exception) {
            Assume.assumeNoException(
                "IDE project frame not found. Start IDE (./gradlew runIdeForUiTests) and open a project first.",
                e
            )
        }
    }

    @After
    fun tearDown() {
        if (::robot.isInitialized) {
            runCatching { closeDialog() }
        }
    }

    @Test
    fun testRunConfigurationDialogShowsWildFlyExtended() {
        openRunConfigurationsDialog()
        addWildFlyExtConfiguration()

        // Verify the settings editor fields are present
        waitFor(Duration.ofSeconds(10)) {
            robot.findAll<ComponentFixture>(byXpath("//div[@class='JComboBox']")).isNotEmpty()
        }

        val homeField = robot.find<ComponentFixture>(
            byXpath("//div[@class='TextFieldWithBrowseButton']"),
            Duration.ofSeconds(5)
        )
        assert(homeField.isShowing) { "WildFly Home field should be visible" }

        val textFields = robot.findAll<JTextFieldFixture>(byXpath("//div[@class='JBTextField']"))
        assert(textFields.size >= 2) { "Expected at least 2 text fields (Xms and Xmx), found ${textFields.size}" }

        val table = robot.find<ComponentFixture>(
            byXpath("//div[@class='JBTable']"),
            Duration.ofSeconds(5)
        )
        assert(table.isShowing) { "-D Parameters table should be visible" }

        closeDialog()
    }

    @Test
    fun testSetMemoryValues() {
        openRunConfigurationsDialog()
        addWildFlyExtConfiguration()

        val textFields = robot.findAll<JTextFieldFixture>(byXpath("//div[@class='JBTextField']"))
        assert(textFields.size >= 2) { "Expected at least 2 text fields, found ${textFields.size}" }

        textFields[0].click()
        textFields[0].text = "256m"
        textFields[1].click()
        textFields[1].text = "2048m"

        assert(textFields[0].text == "256m") { "Xms should be 256m, was ${textFields[0].text}" }
        assert(textFields[1].text == "2048m") { "Xmx should be 2048m, was ${textFields[1].text}" }

        closeDialog()
    }

    @Test
    fun testAddSystemProperty() {
        openRunConfigurationsDialog()
        addWildFlyExtConfiguration()

        val addParamButton = robot.find<ComponentFixture>(
            byXpath("//div[@class='JButton' and @text='+']"),
            Duration.ofSeconds(5)
        )
        addParamButton.click()

        val table = robot.find<ComponentFixture>(
            byXpath("//div[@class='JBTable']"),
            Duration.ofSeconds(5)
        )
        assert(table.isShowing) { "Parameters table should be visible after adding a row" }

        closeDialog()
    }

    // --- Helpers ---

    private fun openRunConfigurationsDialog() {
        val runMenu = robot.find<ComponentFixture>(
            byXpath("//div[@text='Run' and @class='ActionMenu']"),
            Duration.ofSeconds(10)
        )
        runMenu.click()

        val editConfigs = robot.find<ComponentFixture>(
            byXpath("//div[contains(@text,'Edit Configurations')]"),
            Duration.ofSeconds(5)
        )
        editConfigs.click()

        // Wait for dialog to appear
        waitFor(Duration.ofSeconds(10)) {
            runCatching {
                robot.find<ComponentFixture>(
                    byXpath("//div[@class='MyDialog']"),
                    Duration.ofSeconds(2)
                )
                true
            }.getOrDefault(false)
        }
    }

    private fun addWildFlyExtConfiguration() {
        val addButton = robot.find<ComponentFixture>(
            byXpath("//div[@tooltiptext='Add New Configuration']"),
            Duration.ofSeconds(10)
        )
        addButton.click()

        waitFor(Duration.ofSeconds(10)) {
            runCatching {
                robot.find<ComponentFixture>(
                    byXpath("//div[@text='WildFly Extended']"),
                    Duration.ofSeconds(3)
                ).click()
                true
            }.getOrDefault(false)
        }

        // Wait for editor to load
        waitFor(Duration.ofSeconds(5)) {
            robot.findAll<JTextFieldFixture>(byXpath("//div[@class='JBTextField']")).size >= 2
        }
    }

    private fun closeDialog() {
        runCatching {
            robot.find<ComponentFixture>(
                byXpath("//div[@text='Cancel']"),
                Duration.ofSeconds(3)
            ).click()
        }
    }
}
