// Advice from the crew: which tip to show, and which ones this user has already seen.
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the tip rules.
package com.example.trails.ui.mascot

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.trails.R

/**
 * One piece of advice. Each screen's character is fixed, as in the brand kit; it has
 * nothing to do with the mascot on someone's profile.
 *
 * @property image who says it.
 * @property text what they say: two short sentences at most.
 * @property mutedText said instead to someone who turned notifications off, so nobody is
 *  promised a message they won't get.
 * @property repeats true if it shows on every visit, not once ever: it says how things stand.
 * @property celebrates true for good news: one hop, then it goes away by itself.
 */
enum class MascotTip(
    @DrawableRes val image: Int,
    @StringRes val text: Int,
    @StringRes val mutedText: Int = text,
    val celebrates: Boolean = false,
    val repeats: Boolean = false
) {
    BROWSE(R.drawable.crew_fox, R.string.tip_browse),
    CAMPSITE_LOTTERY(R.drawable.crew_frog, R.string.tip_campsite_lottery, repeats = true),
    CAMPSITE_SOON(R.drawable.crew_frog, R.string.tip_campsite_soon, repeats = true),
    CAMPSITE_CLOSED(R.drawable.crew_frog, R.string.tip_campsite_closed, repeats = true),
    CAMPSITE_JOINED(R.drawable.crew_raccoon, R.string.tip_campsite_joined, repeats = true),
    CAMPSITE_NO_LOTTERY(R.drawable.crew_fox, R.string.tip_campsite_no_lottery, repeats = true),
    JOINED(R.drawable.crew_raccoon, R.string.tip_joined, R.string.tip_joined_muted, celebrates = true),
    MY_LOTTERIES(R.drawable.crew_raccoon, R.string.tip_my_lotteries),
    WON(R.drawable.crew_frog, R.string.tip_won, celebrates = true),
    BOOKED(R.drawable.crew_frog, R.string.tip_booked, celebrates = true),
    NOT_SELECTED(R.drawable.crew_frog, R.string.tip_not_selected),
    NOTIFICATIONS(R.drawable.crew_goat, R.string.tip_notifications, R.string.tip_notifications_muted),
    HOSTING(R.drawable.crew_beaver, R.string.tip_hosting),
    LOTTERY_SETUP(R.drawable.crew_frog, R.string.tip_lottery_setup),
    ENTRANTS(R.drawable.crew_raccoon, R.string.tip_entrants),

    /** Said after switching modes, every time. */
    NOW_CAMPER(R.drawable.crew_bear, R.string.tip_now_camper),
    NOW_OWNER(R.drawable.crew_bear, R.string.tip_now_owner)
}

/** Remembers which tips were seen, and whether tips are on. */
interface TipStore {
    /** Whether tips are shown at all. */
    var enabled: Boolean

    /** Keep characters and loaders still. */
    var lessAnimation: Boolean

    /** True if [tip] was already seen. */
    fun isSeen(tip: MascotTip): Boolean

    /** Never show [tip] again. */
    fun markSeen(tip: MascotTip)

    /** Forget what was seen, so every tip can show again. */
    fun reset()
}

/**
 * Keeps tips on this phone, separately for each user.
 *
 * @param userId whose tips these are.
 */
class PrefsTipStore(context: Context, userId: String) : TipStore {
    private val prefs = context.applicationContext.getSharedPreferences("mascot_tips_$userId", Context.MODE_PRIVATE)

    override var enabled: Boolean
        get() = prefs.getBoolean(ENABLED, true)
        set(value) = prefs.edit().putBoolean(ENABLED, value).apply()

    override var lessAnimation: Boolean
        get() = prefs.getBoolean(LESS_ANIMATION, false)
        set(value) = prefs.edit().putBoolean(LESS_ANIMATION, value).apply()

    override fun isSeen(tip: MascotTip): Boolean = prefs.getBoolean(tip.name, false)

    override fun markSeen(tip: MascotTip) = prefs.edit().putBoolean(tip.name, true).apply()

    override fun reset() {
        val on = enabled
        val still = lessAnimation
        prefs.edit().clear().putBoolean(ENABLED, on).putBoolean(LESS_ANIMATION, still).apply()
    }

    private companion object {
        const val ENABLED = "enabled"
        const val LESS_ANIMATION = "less_animation"
    }
}

/** A tip left on screen at least this long counts as seen when the user moves on. */
const val TIP_SEEN_AFTER_MS = 3_000L

/**
 * Decides which tip is showing: one at a time, each once, and no second one after the
 * user closes the first until they go somewhere else.
 *
 * @param store what was seen.
 * @param clock current time in milliseconds.
 */
class MascotGuide(private val store: TipStore, private val clock: () -> Long = System::currentTimeMillis) {

    // A list, because two screens can ask for the same tip while one replaces the other.
    private val waiting = mutableListOf<MascotTip>()
    private var shownAt = 0L

    /** The tip on screen, or null. */
    var current by mutableStateOf<MascotTip?>(null)
        private set

    /** True while [current] is an announcement, which goes away by itself. */
    var isAnnouncement by mutableStateOf(false)
        private set

    private var lessAnimationState by mutableStateOf(store.lessAnimation)

    /** Keep characters and loaders still; the Settings switch. */
    var lessAnimation: Boolean
        get() = lessAnimationState
        set(value) {
            lessAnimationState = value
            store.lessAnimation = value
        }

    private var enabledState by mutableStateOf(store.enabled)

    /** Whether tips are shown at all; the Settings switch. */
    var enabled: Boolean
        get() = enabledState
        set(value) {
            enabledState = value
            store.enabled = value
            if (!value) clear() else showNext()
        }

    /** A screen asks for [tip] while it is showing. */
    fun request(tip: MascotTip) {
        if (isDone(tip)) return
        waiting += tip
        showNext()
    }

    /** The screen that asked for [tip] went away. */
    fun withdraw(tip: MascotTip) {
        waiting.remove(tip)
        if (tip in waiting || current != tip || isAnnouncement) return
        if (clock() - shownAt >= TIP_SEEN_AFTER_MS) store.markSeen(tip)
        clear()
        showNext()
    }

    private var advisedCampsite: String? = null
    private var campsiteTip: MascotTip? = null

    /**
     * Advises about a campsite once per visit. Its preview and its page are one visit, so
     * moving between them neither repeats nor interrupts the popup.
     */
    fun adviseCampsite(campsiteId: String, tip: MascotTip) {
        val showing = campsiteTip
        if (advisedCampsite != campsiteId) {
            hideCampsiteAdvice()
            advisedCampsite = campsiteId
            campsiteTip = tip
            request(tip)
        } else if (showing != null && showing != tip && current == showing) {
            // Better information arrived while it was on screen: change the words in place.
            waiting.remove(showing)
            waiting += tip
            campsiteTip = tip
            show(tip, announcement = false)
        }
    }

    /** The user went past the campsite, e.g. to its waitlist; coming back does not repeat it. */
    fun hideCampsiteAdvice() {
        campsiteTip?.let(::withdraw)
        campsiteTip = null
    }

    /** The user is back at a list, so opening a campsite is a new visit. */
    fun endCampsiteVisit() {
        hideCampsiteAdvice()
        advisedCampsite = null
    }

    /** Says [tip] now, whatever is showing and however often it was said before. */
    fun announce(tip: MascotTip) {
        if (enabled) show(tip, announcement = true)
    }

    /** The user closed the tip. */
    fun dismiss() {
        val tip = current ?: return
        if (isAnnouncement) {
            endAnnouncement()
        } else {
            store.markSeen(tip)
            waiting.removeAll { it == tip }
            clear()
        }
    }

    /** Ends an announcement, so a tip that was waiting behind it can show. */
    fun endAnnouncement() {
        if (!isAnnouncement) return
        clear()
        showNext()
    }

    /** Lets every tip show again. */
    fun reset() {
        store.reset()
    }

    private fun isDone(tip: MascotTip) = !tip.repeats && store.isSeen(tip)

    private fun showNext() {
        if (!enabled || current != null) return
        waiting.firstOrNull { !isDone(it) }?.let { show(it, announcement = false) }
    }

    private fun show(tip: MascotTip, announcement: Boolean) {
        current = tip
        isAnnouncement = announcement
        shownAt = clock()
    }

    private fun clear() {
        current = null
        isAnnouncement = false
    }
}

/** The app's guide; null in previews and tests of single screens, which then show no tips. */
val LocalMascotGuide = staticCompositionLocalOf<MascotGuide?> { null }

/**
 * Offers [tip] while this is on screen.
 *
 * @param tip the advice.
 * @param visible false while it does not apply yet.
 */
@Composable
fun ShowTip(tip: MascotTip, visible: Boolean = true) {
    val guide = LocalMascotGuide.current ?: return
    DisposableEffect(guide, tip, visible) {
        if (visible) guide.request(tip)
        onDispose { guide.withdraw(tip) }
    }
}
