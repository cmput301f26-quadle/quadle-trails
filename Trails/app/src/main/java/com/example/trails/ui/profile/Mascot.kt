// The crew characters used as profile photos (US 01.08.02, 01.09.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the mascot list and fallback.
package com.example.trails.ui.profile

import androidx.annotation.DrawableRes
import com.example.trails.R
import com.example.trails.data.model.User
import kotlin.math.absoluteValue

/**
 * A character that stands in for a profile photo. Baldwin is not here: he is the app's
 * own guide.
 *
 * @property id what is stored on the profile; never change one that is in use.
 * @property species how generated names end, e.g. "Mossy Fox".
 * @property image the artwork.
 */
enum class Mascot(val id: String, val species: String, @DrawableRes val image: Int) {
    BEAR("bear", "Bear", R.drawable.crew_bear),
    BEAVER("beaver", "Beaver", R.drawable.crew_beaver),
    FOX("fox", "Fox", R.drawable.crew_fox),
    FROG("frog", "Frog", R.drawable.crew_frog),
    GOAT("goat", "Goat", R.drawable.crew_goat),
    MOOSE("moose", "Moose", R.drawable.crew_moose),
    RACCOON("raccoon", "Raccoon", R.drawable.crew_raccoon);

    companion object {

        /**
         * The mascot of [user]. Profiles made before mascots get one from their device id,
         * so it is the same on every screen and every launch.
         */
        fun of(user: User): Mascot =
            entries.find { it.id == user.mascot }
                ?: entries[(user.deviceId.hashCode() % entries.size).absoluteValue]
    }
}
