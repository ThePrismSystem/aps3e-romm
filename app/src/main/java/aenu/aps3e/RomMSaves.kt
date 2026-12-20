// SPDX-License-Identifier: GPL-2.0-or-later

package aenu.aps3e

import io.github.theprismsystem.romm.RomMGameNames
import io.github.theprismsystem.romm.RomMManager
import io.github.theprismsystem.romm.sync.SaveAdapter
import io.github.theprismsystem.romm.sync.SaveMember
import io.github.theprismsystem.romm.sync.SaveTarget
import java.io.File

/** aPS3e's saves for the RomM kit. Savestates stay on the device: they only fit the version that wrote them. */
internal object RomMSaves : SaveAdapter {
    override val emulator = "aps3e"

    override fun target(path: String): SaveTarget? {
        val game = RomMGames.knownGame(path)?.takeIf { it.serial.isNotEmpty() } ?: return null
        val romId = RomMManager.romIdFor(path, game.serial) ?: return null
        val nameInRomM = RomMManager.fileForPath(path)?.filename ?: RomMManager.linkFor(path, game.serial)?.fileName.orEmpty()
        return SaveTarget(game.serial, romId, game.name, RomMGameNames.baseName(nameInRomM).ifEmpty { game.serial })
    }

    override fun saveRoot(target: SaveTarget): File = MainActivity.get_game_data_dir()

    override fun saveMembers(target: SaveTarget): List<SaveMember> = RomMSaveRules.members(saveRoot(target), target.key)

    override fun accepts(target: SaveTarget, entryName: String) = RomMSaveRules.accepts(target.key, entryName)
}
