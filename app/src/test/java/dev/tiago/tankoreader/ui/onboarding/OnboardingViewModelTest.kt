package dev.tiago.tankoreader.ui.onboarding

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.tiago.tankoreader.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `double tap completes only once`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            tmp.newFile("prefs.preferences_pb")
        }
        val repository = UserPreferencesRepository(dataStore)
        val viewModel = OnboardingViewModel(repository)
        val emissions = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.completed.drop(1).toList(emissions)
        }

        viewModel.complete()
        viewModel.complete()
        viewModel.completed.first { it }
        advanceUntilIdle()

        assertEquals(listOf(true), emissions)
        assertTrue(repository.preferences.first().onboardingCompleted)
    }
}
