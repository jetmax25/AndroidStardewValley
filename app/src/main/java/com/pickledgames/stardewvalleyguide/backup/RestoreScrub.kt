package com.pickledgames.stardewvalleyguide.backup

import android.content.Context
import com.pickledgames.stardewvalleyguide.StardewApp
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement

/**
 * Removes what a restore must not bring back (ASV-620). The saved Pro flag shares a file with the selected farm and
 * settings, so backup rules cannot leave it out; the app never clears it (BACKLOG 17.3), so a restored flag would give
 * Pro to a device whose Play account never bought it. Google Play's purchase query gives Pro back to a buyer.
 *
 * A new entitlement value stored in a backed-up file needs its key here.
 */
object RestoreScrub {

    private val ENTITLEMENT_KEYS = listOf(ProEntitlement.KEY)

    fun scrub(context: Context) {
        val editor = context.getSharedPreferences(StardewApp.PREFS, Context.MODE_PRIVATE).edit()
        ENTITLEMENT_KEYS.forEach { editor.remove(it) }
        // commit: the restore process is killed right after this returns.
        editor.commit()
    }
}
