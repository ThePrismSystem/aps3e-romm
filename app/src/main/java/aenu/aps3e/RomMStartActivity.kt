// SPDX-License-Identifier: GPL-2.0-or-later

package aenu.aps3e

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Starts a game for a frontend or a shortcut. The intent has an extra of [EmulatorActivity], or the
 * address of a game in RomM as its data: romm://<file ID>/<name>.
 */
class RomMStartActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val game = Intent()
        for (name in listOf(EmulatorActivity.EXTRA_ISO_URI, EmulatorActivity.EXTRA_GAME_DIR, EmulatorActivity.EXTRA_SAVESTATE_PATH)) {
            intent.getStringExtra(name)?.let { game.putExtra(name, it) }
        }
        intent.dataString?.let { game.putExtra(EmulatorActivity.EXTRA_ISO_URI, it) }
        @Suppress("DEPRECATION")
        intent.getSerializableExtra(EmulatorActivity.EXTRA_META_INFO)?.let { game.putExtra(EmulatorActivity.EXTRA_META_INFO, it) }
        startActivity(RomMGames.start(this, game))
        finish()
    }
}
