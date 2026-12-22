package com.litemark.app.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.litemark.app.model.WatermarkConfig
import com.litemark.app.model.WatermarkLayout
import com.litemark.app.model.WatermarkPresetColors
import com.litemark.app.model.WatermarkTemplate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TemplateRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun addAndDeleteCustomTemplate_persistsCorrectly() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { tempFolder.newFile("test_prefs.preferences_pb") }
        )
        val repo = TemplateRepository(dataStore)

        val custom = WatermarkTemplate(
            id = "custom_1",
            title = "车管所",
            text = "仅供车管所过户使用",
            layout = WatermarkLayout.CENTER_STAMP,
            colorArgb = WatermarkPresetColors.Celadon.argb
        )
        repo.addCustomTemplate(custom)
        val afterAdd = repo.customTemplatesFlow.first()
        assertEquals(1, afterAdd.size)
        assertEquals("车管所", afterAdd[0].title)
        assertTrue(afterAdd[0].isCustom)

        val all = repo.allTemplatesFlow.first()
        assertEquals(TemplateRepository.builtInTemplates.size + 1, all.size)

        repo.deleteCustomTemplate("custom_1")
        val afterDelete = repo.customTemplatesFlow.first()
        assertTrue(afterDelete.isEmpty())
    }

    @Test
    fun saveAndLoadLastConfig_roundTripsAllFields() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { tempFolder.newFile("config_prefs.preferences_pb") }
        )
        val repo = TemplateRepository(dataStore)

        val expected = WatermarkConfig(
            text = "仅供测试核验",
            layout = WatermarkLayout.ANTI_CROP_GRID,
            fontSizeSp = 44f,
            opacity = 0.55f,
            rotationDegrees = -15f,
            spacingFactor = 1.8f,
            colorArgb = WatermarkPresetColors.Celadon.argb,
            includeDate = false,
            enableContrastOutline = true
        )
        repo.saveLastConfig(expected)
        assertEquals(expected, repo.loadLastConfig())
    }
}
