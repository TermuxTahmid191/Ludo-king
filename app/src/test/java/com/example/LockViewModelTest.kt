package com.example

import com.example.data.ConfigSyncStatus
import com.example.data.LockPreferencesRepository
import com.example.data.RemoteKeyConfig
import com.example.data.RemoteKeyConfigService
import com.example.ui.LockErrorType
import com.example.ui.LockViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class LockViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `startup unlocks directly when now is before saved expiry`() = runTest {
        val now = 1_000_000L
        val repo = FakeLockPreferencesRepository(
            savedKey = "5678",
            savedHours = 24,
            expiryMs = now + TimeUnit.HOURS.toMillis(5),
        )
        val service = FakeRemoteKeyConfigService(
            Result.success(RemoteKeyConfig(key = "5678", hours = 24)),
        )

        val vm = LockViewModel(
            repository = repo,
            configService = service,
            clock = { now },
            enableCountdownTicker = false,
        )
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.isUnlocked)
        assertEquals(ConfigSyncStatus.SYNCED, state.syncStatus)
    }

    @Test
    fun `startup stays locked when saved expiry is in the past`() = runTest {
        val now = 2_000_000L
        val repo = FakeLockPreferencesRepository(
            savedKey = "1234",
            savedHours = 24,
            expiryMs = now - 1_000L,
        )
        val service = FakeRemoteKeyConfigService(
            Result.success(RemoteKeyConfig(key = "5678", hours = 48)),
        )

        val vm = LockViewModel(
            repository = repo,
            configService = service,
            clock = { now },
            enableCountdownTicker = false,
        )
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isUnlocked)
        assertEquals("5678", state.onlineKey)
        assertEquals(48, state.onlineHours)
        assertEquals("5678", repo.getSavedKey())
        assertEquals(48, repo.getSavedHours())
    }

    @Test
    fun `offline fallback uses cached key and unlocks with valid cached key`() = runTest {
        val now = 5_000_000L
        val repo = FakeLockPreferencesRepository(
            savedKey = "9999",
            savedHours = 72,
            expiryMs = 0L,
        )
        val service = FakeRemoteKeyConfigService(
            Result.failure(RuntimeException("No internet")),
        )

        val vm = LockViewModel(
            repository = repo,
            configService = service,
            clock = { now },
            enableCountdownTicker = false,
        )
        advanceUntilIdle()

        assertEquals(ConfigSyncStatus.OFFLINE_CACHED, vm.uiState.value.syncStatus)

        vm.onKeyInputChanged("9999")
        vm.onUnlockClicked()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.isUnlocked)
        assertNull(state.errorType)
        assertEquals(now + TimeUnit.HOURS.toMillis(72), repo.getExpiryMs())
    }

    @Test
    fun `invalid key shows error and manual lock clears expiry`() = runTest {
        val now = 10_000_000L
        val repo = FakeLockPreferencesRepository(savedKey = "5678", savedHours = 24)
        val service = FakeRemoteKeyConfigService(
            Result.success(RemoteKeyConfig(key = "5678", hours = 24)),
        )

        val vm = LockViewModel(
            repository = repo,
            configService = service,
            clock = { now },
            enableCountdownTicker = false,
        )
        advanceUntilIdle()

        vm.onKeyInputChanged("0000")
        vm.onUnlockClicked()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isUnlocked)
        assertEquals(LockErrorType.INVALID_KEY, vm.uiState.value.errorType)

        vm.onKeyInputChanged("5678")
        vm.onUnlockClicked()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isUnlocked)
        assertEquals(now + TimeUnit.HOURS.toMillis(24), repo.getExpiryMs())

        vm.onLockSessionClicked()
        assertFalse(vm.uiState.value.isUnlocked)
        assertEquals(0L, repo.getExpiryMs())
        assertEquals("", vm.uiState.value.keyInput)
    }

    private class FakeLockPreferencesRepository(
        private var savedKey: String = "1234",
        private var savedHours: Int = 24,
        private var expiryMs: Long = 0L,
    ) : LockPreferencesRepository {
        override fun getSavedKey(): String = savedKey
        override fun getSavedHours(): Int = savedHours
        override fun getExpiryMs(): Long = expiryMs
        override fun saveConfig(key: String, hours: Int) {
            savedKey = key
            savedHours = hours
        }
        override fun saveExpiryMs(expiryMs: Long) {
            this.expiryMs = expiryMs
        }
        override fun clearExpiry() {
            this.expiryMs = 0L
        }
    }

    private class FakeRemoteKeyConfigService(
        private val result: Result<RemoteKeyConfig>,
    ) : RemoteKeyConfigService {
        override suspend fun fetchLatestConfig(nowMs: Long): Result<RemoteKeyConfig> = result
    }
}
