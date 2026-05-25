package com.example

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.ConnectionRepository
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.RemoteControlViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun setup_screen_screenshot() {
    val application = ApplicationProvider.getApplicationContext<Application>()
    val inMemoryDb = Room.inMemoryDatabaseBuilder(application, AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    val repository = ConnectionRepository(inMemoryDb.connectionDao())
    val viewModel = RemoteControlViewModel(application, repository)

    composeTestRule.setContent {
      MyApplicationTheme {
        SetupScreen(viewModel = viewModel)
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
    inMemoryDb.close()
  }
}
