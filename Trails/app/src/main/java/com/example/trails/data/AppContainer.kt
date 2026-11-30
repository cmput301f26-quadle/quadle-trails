// Single place that decides which repository implementation the app uses.
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// edited by chitkarsh rathi for campmatch and rolling lottery features for wow factor
package com.example.trails.data

import android.content.Context
import com.example.trails.data.fake.FakeUserRepository
import com.example.trails.data.firestore.FirebaseImageRepository
import com.example.trails.data.firestore.FirestoreCampsiteRepository
import com.example.trails.data.firestore.FirestoreLotteryRepository
import com.example.trails.data.firestore.FirestoreNotificationRepository
import com.example.trails.data.firestore.FirestoreMessageRepository
import com.example.trails.data.firestore.FirestoreRatingRepository
import com.example.trails.data.firestore.FirestoreReportRepository
import com.example.trails.data.firestore.FirestoreReservationContactRepository
import com.example.trails.data.firestore.FirestoreReservationRepository
import com.example.trails.data.firestore.FirestoreUserRepository
import com.example.trails.data.firestore.FirestoreWaitlistRepository
import com.example.trails.data.repository.CampsiteRepository
import com.example.trails.data.repository.ImageRepository
import com.example.trails.data.repository.LotteryRepository
import com.example.trails.data.repository.NotificationRepository
import com.example.trails.data.repository.MessageRepository
import com.example.trails.data.repository.RatingRepository
import com.example.trails.data.repository.ReportRepository
import com.example.trails.data.repository.ReservationContactRepository
import com.example.trails.data.repository.ReservationRepository
import com.example.trails.data.repository.UserRepository
import com.example.trails.data.repository.WaitlistRepository
import com.example.trails.matcher.data.LocalPreferencesRepository
import com.example.trails.matcher.data.PreferencesRepository

/** Holds the one repository of each kind that the whole app uses. */
object AppContainer {
    val lotteryCollaborationRepository: com.example.trails.data.repository.LotteryCollaborationRepository by lazy {
        com.example.trails.data.firestore.FirestoreLotteryCollaborationRepository()
    }
    // User — Aarav. Profiles live in Firestore at users/{deviceId}.
    val userRepository: UserRepository by lazy { FirestoreUserRepository() }

    // Campsites, lotteries and waitlists are on Firestore together, since campsites point at
    // lottery ids and waitlist entries live under each lottery. Lazy so code that never uses
    // one of them, like JVM unit tests that pass fakes, never starts Firebase.

    // Campsite — Ibrahim.
    val campsiteRepository: CampsiteRepository by lazy { FirestoreCampsiteRepository() }

    // Images (campsite and profile photos, admin image moderation) — Ibrahim. Firebase Storage.
    val imageRepository: ImageRepository by lazy { FirebaseImageRepository() }

    // Lottery — Skanda.
    val lotteryRepository: LotteryRepository by lazy { FirestoreLotteryRepository() }

    // Waitlist — Chitkarsh.
    val waitlistRepository: WaitlistRepository by lazy { FirestoreWaitlistRepository() }

    // Reservation — Chitkarsh.
    val reservationRepository: ReservationRepository by lazy { FirestoreReservationRepository() }

    // Booking contact details — shared.
    val reservationContactRepository: ReservationContactRepository by lazy { FirestoreReservationContactRepository() }

    // Rating — Zainab (Firestore)
    val ratingRepository: RatingRepository by lazy { FirestoreRatingRepository() }

    // Report — Zainab swaps this for the Firestore version when reports exist in Firestore.
    val reportRepository: ReportRepository by lazy { FirestoreReportRepository() }

    //Temporary version made by Kasey, can be changed/removed
    val notificationRepository: NotificationRepository by lazy { FirestoreNotificationRepository() }
    // Messages — Neaz.
    val messageRepository: MessageRepository by lazy { FirestoreMessageRepository() }

    // campmatch feature: shared preferences repository persisted across home and selection screens
    private var cachedPreferencesRepository: PreferencesRepository? = null

    /** Returns the shared persistent CampMatch [PreferencesRepository] backed by SharedPreferences. */
    fun preferencesRepository(context: Context): PreferencesRepository =
        cachedPreferencesRepository ?: LocalPreferencesRepository(context.applicationContext).also {
            cachedPreferencesRepository = it
        }
}
