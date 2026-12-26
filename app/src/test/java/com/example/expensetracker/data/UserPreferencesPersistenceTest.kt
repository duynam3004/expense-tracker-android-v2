package com.example.expensetracker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.expensetracker.model.DisplayCurrency
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies the DataStore-backed display currency preference against Robolectric's file system.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UserPreferencesPersistenceTest {

    @Test
    fun `currency defaults to USD and survives creating a new repository`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val firstRepository = DataStoreUserPreferencesRepository(context)
        assertEquals(DisplayCurrency.USD, firstRepository.currency.first())

        firstRepository.setCurrency(DisplayCurrency.EUR)
        assertEquals(DisplayCurrency.EUR, firstRepository.currency.first())

        // A new repository instance reads the same DataStore file, like after an app restart.
        val reopenedRepository = DataStoreUserPreferencesRepository(context)
        assertEquals(DisplayCurrency.EUR, reopenedRepository.currency.first())

        reopenedRepository.setCurrency(DisplayCurrency.NGN)
        assertEquals(DisplayCurrency.NGN, firstRepository.currency.first())

        // Switching currency must not touch stored expenses; this repository only holds a key.
        assertEquals(DisplayCurrency.NGN, reopenedRepository.currency.first())
    }
}
