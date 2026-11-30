// Handles sign up, loading, editing and deleting the profile, switching modes, becoming a host and the
// notification opt-out (US 01.09.01, 01.07.03, 01.08.01, 01.10.01, 03.11.01).
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: None currently known.
// AI assistance: Used AI to help implement sign up, profile updates, deletion, mode switching and becoming a host.
package com.example.trails.ui.profile

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.trails.data.AppContainer
import com.example.trails.data.device.formatDeviceId
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Role
import com.example.trails.data.model.User
import com.example.trails.data.repository.ImageFolder
import com.example.trails.data.repository.ImageRepository
import com.example.trails.data.repository.LotteryRepository
import com.example.trails.data.repository.ReservationContactRepository
import com.example.trails.data.repository.ReservationRepository
import com.example.trails.data.repository.UserRepository
import com.example.trails.data.repository.WaitlistRepository
import com.example.trails.ui.reservation.isActiveReservation
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** How long signing up may take before it counts as failed. */
const val SIGN_UP_TIMEOUT_MS = 15_000L

/**
 * Signs up this device, loads its profile and carries out the profile stories.
 *
 * @param repository where profiles are stored.
 * @param deviceId the current user's id.
 * @param lotteryRepository used to find the lotteries the user may have joined.
 * @param waitlistRepository used to remove the user's waitlist entries on deletion.
 * @param deleteIdentity removes the user's identity after the profile is deleted.
 * @param startNewSession ends the current session, so a new identity is established.
 * @param images where profile photos are uploaded (US 01.08.02).
 * @param reservations supplies the reservation store, used to remove the user's reservations
 *  on deletion; only asked for when a profile is deleted.
 * @param contacts supplies the booking contact details, removed with the reservations.
 * @param makeIdentity makes up a name and mascot for Sign up that differ from the ones given.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    private val repository: UserRepository = AppContainer.userRepository,
    private val deviceId: String = CurrentUser.id(),
    private val lotteryRepository: LotteryRepository = AppContainer.lotteryRepository,
    private val waitlistRepository: WaitlistRepository = AppContainer.waitlistRepository,
    private val deleteIdentity: suspend () -> Unit = { CurrentUser.deleteIdentity() },
    private val startNewSession: () -> Unit = { CurrentUser.endSession() },
    private val images: ImageRepository = AppContainer.imageRepository,
    private val reservations: () -> ReservationRepository = { AppContainer.reservationRepository },
    private val contacts: () -> ReservationContactRepository = { AppContainer.reservationContactRepository },
    private val makeIdentity: (GeneratedIdentity?) -> GeneratedIdentity = { NameGenerator.next(it) }
) : ViewModel() {

    private val reloads = MutableStateFlow(0)
    private val deleted = MutableStateFlow(false)

    /** The profile screen state; starts as [ProfileUiState.Loading]. */
    val uiState: StateFlow<ProfileUiState> =
        combine(reloads.flatMapLatest { profileStates() }, deleted, ::withDeletion)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState.Loading)

    /** The masked id for the "Device identifier" row. */
    val deviceIdLabel: String = formatDeviceId(deviceId)

    private val _form = MutableStateFlow(ProfileForm())

    /** The values currently typed into Edit Profile. */
    val form: StateFlow<ProfileForm> = _form.asStateFlow()

    private val _errors = MutableStateFlow(ProfileFormErrors())

    /** Validation problems; empty until Save is pressed. */
    val errors: StateFlow<ProfileFormErrors> = _errors.asStateFlow()

    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)

    /** Progress of the latest save. */
    val saveState: StateFlow<SaveState> = _saveState.asStateFlow()

    private val _deleteState = MutableStateFlow<DeleteState>(DeleteState.Idle)

    /** Progress of deleting the profile. */
    val deleteState: StateFlow<DeleteState> = _deleteState.asStateFlow()

    private val _photoState = MutableStateFlow<PhotoState>(PhotoState.Idle)

    /** Progress of adding, changing or removing the profile photo (US 01.08.02). */
    val photoState: StateFlow<PhotoState> = _photoState.asStateFlow()

    private val _modeSwitch = MutableStateFlow<ModeSwitchState>(ModeSwitchState.Idle)

    /** Progress of switching modes. */
    val modeSwitch: StateFlow<ModeSwitchState> = _modeSwitch.asStateFlow()

    private fun profileStates(): Flow<ProfileUiState> {
        if (deviceId.isBlank()) return flowOf(ProfileUiState.Error(null))
        return flow { emitAll(repository.observe(deviceId)) }
            .map { user -> stateOf(user) }
            .onStart { emit(ProfileUiState.Loading) }
            .catch { emit(ProfileUiState.Error(it.message)) }
    }

    /**
     * Offline, a profile that was never read on this device looks missing, so the server
     * has to agree before a returning user could be sent to Sign up. If it cannot be
     * asked, this throws and the screen offers a retry.
     */
    private suspend fun stateOf(user: User?): ProfileUiState =
        if (user == null && repository.existsOnServer(deviceId)) ProfileUiState.Loading
        else buildProfileState(user)

    /** Loads the profile again after [ProfileUiState.Error]. */
    fun retry() {
        reloads.value += 1
    }

    private val _signUpIdentity = MutableStateFlow(makeIdentity(null))

    /** The made-up name and mascot on Sign up. Nothing is saved until Sign up is pressed. */
    val signUpIdentity: StateFlow<GeneratedIdentity> = _signUpIdentity.asStateFlow()

    private val _signUpState = MutableStateFlow<SaveState>(SaveState.Idle)

    /** Progress of signing up. */
    val signUpState: StateFlow<SaveState> = _signUpState.asStateFlow()

    /** Offers a different name and mascot on Sign up. */
    fun onReroll() {
        if (!isSigningUp()) _signUpIdentity.value = makeIdentity(_signUpIdentity.value)
    }

    /**
     * Signs up this device (US 01.09.01) with the name and mascot on screen. Nothing is typed and no
     * password is involved; the device id comes from Firebase anonymous sign-in. Safe to
     * retry: a device that already has a profile keeps it.
     */
    fun onSignUpClicked() {
        if (isSigningUp() || deviceId.isBlank()) return

        val profile = newProfileFor(deviceId, _signUpIdentity.value, Timestamp.now())
        _signUpState.value = SaveState.Saving
        viewModelScope.launch {
            _signUpState.value = try {
                // Firestore can wait for a connection for a long time, so give up and offer a retry.
                withTimeoutOrNull(SIGN_UP_TIMEOUT_MS) {
                    repository.signUp(profile)
                    SaveState.Saved
                } ?: SaveState.Failed(null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SaveState.Failed(e.message)
            }
        }
    }

    private fun isSigningUp(): Boolean =
        _signUpState.value == SaveState.Saving || _signUpState.value == SaveState.Saved

    /**
     * Loads the profile's current values into the form.
     *
     * @param user the profile being edited.
     */
    fun startEditing(user: User) {
        _form.value = user.toProfileForm()
        _errors.value = ProfileFormErrors()
        _saveState.value = SaveState.Idle
    }

    /** @param value the new name. Clears any name error. */
    fun onNameChange(value: String) {
        _form.value = _form.value.copy(name = value)
        if (_errors.value.name != null) _errors.value = _errors.value.copy(name = null)
    }

    /** @param value the new email. Clears any email error. */
    fun onEmailChange(value: String) {
        _form.value = _form.value.copy(email = value)
        if (_errors.value.email != null) _errors.value = _errors.value.copy(email = null)
    }

    /** @param value the new phone. Clears any phone error. */
    fun onPhoneChange(value: String) {
        _form.value = _form.value.copy(phone = value)
        if (_errors.value.phone != null) _errors.value = _errors.value.copy(phone = null)
    }

    /**
     * Validates the form and saves the name, email and phone (US 01.07.03).
     * Nothing else on the profile is written. On failure the typed values are kept.
     */
    fun onSaveClicked() {
        if (_saveState.value == SaveState.Saving) return
        if (uiState.value !is ProfileUiState.Loaded) return

        val found = validateProfileForm(_form.value)
        _errors.value = found
        if (found.hasErrors) return

        val values = _form.value.trimmed()
        _saveState.value = SaveState.Saving
        viewModelScope.launch {
            _saveState.value = try {
                repository.updateProfile(deviceId, values.name, values.email, values.phone)
                SaveState.Saved
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SaveState.Failed(e.message)
            }
        }
    }

    /** Clears a finished or failed save once the screen has shown it. */
    fun onSaveStateShown() {
        if (_saveState.value != SaveState.Saving) _saveState.value = SaveState.Idle
    }

    /**
     * Deletes the profile (US 01.08.01): the user's waitlist entries and reservations
     * first, then the profile, then the identity. If any step fails the profile stays available.
     */
    fun onDeleteConfirmed() {
        if (_deleteState.value == DeleteState.Deleting) return
        _deleteState.value = DeleteState.Deleting
        val photo = (uiState.value as? ProfileUiState.Loaded)?.user?.profileImageUrl
        viewModelScope.launch {
            _deleteState.value = try {
                removeWaitlistEntries()
                removeReservations()
                repository.delete(deviceId)
                photo?.let { deletePhotoQuietly(it) }
                deleteIdentity()
                deleted.value = true
                DeleteState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DeleteState.Failed(e.message)
            }
        }
    }

    private suspend fun removeWaitlistEntries() {
        lotteryRepository.observeAll().first().forEach { lottery ->
            waitlistRepository.deleteEntry(lottery.id, deviceId)
        }
    }

    private val _activeReservations = MutableStateFlow(0)

    /** Bookings that deleting the profile would cancel; counted by [countActiveReservations]. */
    val activeReservations: StateFlow<Int> = _activeReservations.asStateFlow()

    /** Counts upcoming bookings for the delete warning; stays at the last count if it fails. */
    fun countActiveReservations() {
        viewModelScope.launch {
            try {
                _activeReservations.value = reservations().observeForUser(deviceId).first().count { isActiveReservation(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The warning still says reservations are removed.
            }
        }
    }

    private suspend fun removeReservations() {
        val store = reservations()
        store.observeForUser(deviceId).first().forEach { reservation ->
            contacts().delete(reservation.id)
            store.delete(reservation.id)
        }
    }

    /**
     * Uploads a newly picked photo and makes it the profile photo (US 01.08.02). The old
     * photo is deleted from storage only once the new one is saved, so a failure keeps it.
     *
     * @param localUri the picked image, e.g. a "content://" URI as a string.
     */
    fun onPhotoPicked(localUri: String) {
        if (isPhotoBusy()) return
        val user = (uiState.value as? ProfileUiState.Loaded)?.user ?: return
        _photoState.value = PhotoState.Uploading
        viewModelScope.launch {
            _photoState.value = try {
                val url = images.upload(localUri, ImageFolder.PROFILES)
                try {
                    repository.updateProfileImage(deviceId, url)
                } catch (e: Exception) {
                    deletePhotoQuietly(url) // don't leave the unused upload behind
                    throw e
                }
                user.profileImageUrl?.takeIf { it != url }?.let { deletePhotoQuietly(it) }
                PhotoState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ProfilePhoto", "Profile photo change failed", e)
                PhotoState.Failed(e.message)
            }
        }
    }

    /** Removes the profile photo (US 01.08.02). Does nothing if there is no photo. */
    fun onPhotoRemoved() {
        if (isPhotoBusy()) return
        val photo = (uiState.value as? ProfileUiState.Loaded)?.user?.profileImageUrl ?: return
        _photoState.value = PhotoState.Removing
        viewModelScope.launch {
            _photoState.value = try {
                repository.updateProfileImage(deviceId, null)
                deletePhotoQuietly(photo)
                PhotoState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ProfilePhoto", "Profile photo change failed", e)
                PhotoState.Failed(e.message)
            }
        }
    }

    private fun isPhotoBusy(): Boolean =
        _photoState.value == PhotoState.Uploading || _photoState.value == PhotoState.Removing

    /** Deletes a photo from storage; if that fails it is left for admin image moderation. */
    private suspend fun deletePhotoQuietly(url: String) {
        try {
            images.delete(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The profile no longer points at it, so nothing breaks.
        }
    }

    /** Clears a failed deletion once the screen has shown it. */
    fun onDeleteStateShown() {
        if (_deleteState.value != DeleteState.Deleting) _deleteState.value = DeleteState.Idle
    }

    /** After deletion, starts over as a new user on this device. */
    fun onStartOver() {
        deleted.value = false
        _deleteState.value = DeleteState.Idle
        _signUpState.value = SaveState.Idle
        _signUpIdentity.value = makeIdentity(_signUpIdentity.value)
        startNewSession()
    }

    /**
     * Switches which role the app acts as (US 03.11.01). A role the user does not
     * hold, or the mode already in use, is ignored.
     *
     * @param role the mode to act as.
     */
    fun onModeSelected(role: Role) {
        if (_modeSwitch.value == ModeSwitchState.Switching) return
        val current = (uiState.value as? ProfileUiState.Loaded)?.user ?: return
        if (!canSwitchTo(current, role) || effectiveMode(current) == role) return

        _modeSwitch.value = ModeSwitchState.Switching
        viewModelScope.launch {
            _modeSwitch.value = try {
                repository.updateActiveMode(deviceId, role)
                ModeSwitchState.Switched(role)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ModeSwitchState.Failed(e.message)
            }
        }
    }

    /**
     * Starts hosting (US 03.11.01): gives this camper the OWNER role and switches to
     * Owner mode. Reported through [modeSwitch], so the screen goes to Hosting once saved.
     * Ignored for users who are already owners.
     */
    fun onBecomeHost() {
        if (_modeSwitch.value == ModeSwitchState.Switching) return
        val current = (uiState.value as? ProfileUiState.Loaded)?.user ?: return
        if (!canBecomeHost(current)) return // already an owner

        // Same progress state as a mode switch, so the screen navigates to Hosting when done.
        _modeSwitch.value = ModeSwitchState.Switching
        viewModelScope.launch {
            _modeSwitch.value = try {
                repository.becomeHost(deviceId)
                ModeSwitchState.Switched(Role.OWNER)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ModeSwitchState.Failed(e.message)
            }
        }
    }

    private val _notificationUpdateFailed = MutableStateFlow(false)

    /** True after turning notifications on or off failed, until the next attempt. */
    val notificationUpdateFailed: StateFlow<Boolean> = _notificationUpdateFailed.asStateFlow()

    /**
     * Turns notifications on or off for this user (US 01.10.01). The switch follows the
     * stored profile, so it only moves once the change is saved.
     *
     * @param enabled true to receive notifications, false to opt out.
     */
    fun onNotificationsEnabledChange(enabled: Boolean) {
        if (uiState.value !is ProfileUiState.Loaded) return
        _notificationUpdateFailed.value = false
        viewModelScope.launch {
            try {
                repository.updateNotificationsOptOut(deviceId, optOut = !enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _notificationUpdateFailed.value = true
            }
        }
    }

    /** Clears [modeSwitch] once the screen has navigated or shown the error. */
    fun onModeSwitchHandled() {
        if (_modeSwitch.value != ModeSwitchState.Switching) _modeSwitch.value = ModeSwitchState.Idle
    }
}
