// SPDX-License-Identifier: GPL-2.0-or-later

package aenu.aps3e

import io.github.theprismsystem.romm.RomMFile
import io.github.theprismsystem.romm.RomMGameLink
import io.github.theprismsystem.romm.RomMGameNames
import io.github.theprismsystem.romm.RomMPaths

/** How the games in RomM and those on the device belong together. */
internal object RomMGameRules {
    /** The name of its disc image, if it has one, and the serial from its PARAM.SFO. */
    class OnDevice(val fileName: String?, val serial: String)

    fun isSupportedFileName(name: String) = RomMPaths.hasExtension(name, setOf("iso"))

    /** The games that aren't on the device. [serials]: those of the discs read so far, by RomM's file ID. */
    fun remoteGames(onDevice: List<OnDevice>, catalog: List<RomMFile>, serials: Map<Long, String>): List<RomMFile> {
        val there = onDevice.map { it.serial }.filterTo(HashSet()) { it.isNotEmpty() }
        val others = RomMGameNames.remoteGames(onDevice.mapNotNull { it.fileName }, catalog).mapTo(HashSet()) { it.fileId }
        return catalog.filter { it.fileId in others && serials[it.fileId] !in there }
    }

    /** The games on the device that RomM has as well, by their serials. */
    fun links(onDevice: List<OnDevice>, catalog: List<RomMFile>, serials: Map<Long, String>): Map<String, RomMGameLink> {
        val byName = RomMGameNames.links(onDevice.mapNotNull { it.fileName }, catalog)
        val bySerial = catalog.sortedByDescending { it.fileId }.mapNotNull { file -> serials[file.fileId]?.let { it to file } }.toMap()
        return onDevice.filter { it.serial.isNotEmpty() }.mapNotNull { game ->
            val link = game.fileName?.let { byName[RomMGameNames.baseName(it)] }
                ?: bySerial[game.serial]?.let { RomMGameLink(it.romId, it.fileId, it.filename) }
            link?.let { game.serial to it }
        }.toMap()
    }
}
