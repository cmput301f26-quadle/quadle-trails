// bugs were fixed by chitkarsh rathi
package com.example.trails

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.trails.data.testing.FirebaseTestSeeder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// bug fixed by chitkarsh rathi: instrumented test to physically seed firebase documents on demand
@RunWith(AndroidJUnit4::class)
class SeedFirebaseDataTest {

    @Test
    fun seedLotteriesAndWinnerNotifications() = runBlocking {
        val result = FirebaseTestSeeder.seedAll()
        assertTrue(result.getOrNull() ?: result.exceptionOrNull()?.message, result.isSuccess)
    }

    // bug fixed by chitkarsh rathi: instrumented test to clean test firebase documents on demand
    @Test
    fun cleanTestLotteriesAndWinnerNotifications() = runBlocking {
        val result = FirebaseTestSeeder.cleanAll()
        assertTrue(result.getOrNull() ?: result.exceptionOrNull()?.message, result.isSuccess)
    }
}
