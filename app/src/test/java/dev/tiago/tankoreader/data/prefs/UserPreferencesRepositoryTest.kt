package dev.tiago.tankoreader.data.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UserPreferencesRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `lock orientation is off by default and persists when set`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            tmp.newFile("prefs.preferences_pb")
        }
        val repository = UserPreferencesRepository(dataStore)

        assertFalse(repository.preferences.first().lockOrientation)

        repository.setLockOrientation(true)

        assertTrue(repository.preferences.first().lockOrientation)
    }
}
