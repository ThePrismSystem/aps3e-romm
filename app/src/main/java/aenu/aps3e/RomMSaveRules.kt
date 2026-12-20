// SPDX-License-Identifier: GPL-2.0-or-later

package aenu.aps3e

import io.github.theprismsystem.romm.sync.SaveMember
import io.github.theprismsystem.romm.sync.SaveSets
import java.io.File

/**
 * A game's saves are the folders in savedata whose names start with its serial, which is also how
 * aPS3e finds them when it deletes a game's data. RPCS3 has the same folders.
 */
internal object RomMSaveRules {
    private fun isGames(folder: String, serial: String) = serial.isNotEmpty() && folder.startsWith(serial)

    fun members(savedata: File, serial: String): List<SaveMember> =
        savedata.listFiles().orEmpty().filter { it.isDirectory && isGames(it.name, serial) }
            .flatMap { folder -> folder.walkTopDown().filter { it.isFile } }
            .map { SaveMember(it.relativeTo(savedata).invariantSeparatorsPath, it) }
            .sortedBy { it.name }

    fun accepts(serial: String, name: String): Boolean =
        SaveSets.isSafeRelative(name) && isGames(name.substringBefore('/'), serial) && '/' in name && !name.endsWith('/')
}
