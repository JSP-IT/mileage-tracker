package fi.jspit.mileagetracker.android

import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The same interface as on the desktop, where it is tested more closely. Here: that it works on a phone. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class PhoneTest {
    @get:Rule
    val phone = createAndroidComposeRule<MainActivity>()

    private fun type(
        field: String,
        text: String,
    ) = phone.onNode(hasSetTextAction() and hasText(field)).performScrollTo().performTextInput(text)

    private fun press(text: String) = phone.onNodeWithText(text).performClick()

    private fun see(text: String) = phone.waitUntilAtLeastOneExists(hasText(text, substring = true), timeoutMillis = 10_000)

    @Test
    fun aJourneyIsSavedAndAFormSurvivesTurningThePhone() {
        see("Journeys")
        press("Vehicles")
        press("Add vehicle")
        type("Name", "Van")
        press("Save")
        see("Van")

        press("Journeys")
        press("Add journey")
        type("From", "Office")
        phone.activityRule.scenario.recreate()
        see("Office")
        type("To", "Customer")
        type("Purpose", "Visit")
        type("Distance (km)", "12.5")
        phone.onNodeWithText("Save").performScrollTo().performClick()
        see("Office – Customer")

        press("Settings")
        see("Language")
        phone.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        see("Office – Customer")
    }

    /** The system's own dialog is left out: it answers with a file of the test. Writing and reading go the real way. */
    @Test
    fun aBackupIsMadeAndRestored() {
        val file = File(phone.activity.cacheDir, "backup.json").apply { delete() }
        phone.activityRule.scenario.onActivity { activity ->
            val platform = (activity.application as MileageTrackerApp).platform
            platform.askWhereToSave = { name, type ->
                check(name.endsWith(".json") && type == AndroidPlatform.JSON)
                platform.fileChosen(Uri.fromFile(file))
            }
            platform.askWhatToOpen = { platform.fileChosen(Uri.fromFile(file)) }
        }
        see("Journeys")
        press("Vehicles")
        press("Add vehicle")
        type("Name", "Truck")
        press("Save")
        see("Truck")
        gone("Saved")
        press("Settings")
        pressBelow("Make a backup")
        see("The file was saved")
        gone("The file was saved")
        pressBelow("Delete everything")
        press("Delete")
        see("Deleted")
        gone("Deleted")
        press("Vehicles")
        see("No vehicles yet.")

        press("Settings")
        pressBelow("Restore a backup")
        see("The log is empty.")
        pressBelow("Restore")
        see("The backup was restored")
        press("Vehicles")
        see("Truck")
        // The application keeps its screen for the next test.
        press("Journeys")
        file.delete()
    }

    /** A message covers the buttons at the bottom of the screen for a moment. */
    private fun gone(text: String) = phone.waitUntilDoesNotExist(hasText(text), timeoutMillis = 10_000)

    private fun pressBelow(text: String) = phone.onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun theApplicationAsksForNoPermissions() {
        val app = phone.activity.packageManager.getPackageInfo(phone.activity.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
        val own = "${phone.activity.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
        assertNull(app.requestedPermissions?.firstOrNull { it != own })
    }
}
