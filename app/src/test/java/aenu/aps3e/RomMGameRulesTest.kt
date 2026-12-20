// SPDX-License-Identifier: GPL-2.0-or-later

package aenu.aps3e

import io.github.theprismsystem.romm.RomMFile
import io.github.theprismsystem.romm.RomMGameLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RomMGameRulesTest {
    private fun inRomM(fileId: Long, name: String) = RomMFile(fileId, fileId * 10, name, 1, "ps3", "ps3", null)

    private val demon = inRomM(1, "Demon's Souls (USA).iso")
    private val flower = inRomM(2, "Flower (USA).iso")

    private fun remote(onDevice: List<RomMGameRules.OnDevice>, serials: Map<Long, String> = emptyMap()) =
        RomMGameRules.remoteGames(onDevice, listOf(demon, flower), serials)

    @Test
    fun onlyDiscImagesPlay() {
        assertTrue(RomMGameRules.isSupportedFileName("Flower (USA).ISO"))
        for (name in listOf("Flower (USA).zip", "Flower (USA).pkg", "Flower (USA).dkey", "iso")) {
            assertFalse(name, RomMGameRules.isSupportedFileName(name))
        }
    }

    @Test
    fun gamesThatArentOnTheDeviceAreRemote() {
        assertEquals(listOf(demon, flower), remote(emptyList()))
        assertEquals(listOf(demon, flower), remote(listOf(RomMGameRules.OnDevice("Journey (USA).iso", "BCUS98317"))))
    }

    @Test
    fun aGameOnTheDeviceHidesTheOneInRomMByItsName() {
        assertEquals(listOf(flower), remote(listOf(RomMGameRules.OnDevice("demon's souls (usa).iso", "BLUS30443"))))
    }

    @Test
    fun aGameOnTheDeviceHidesTheOneInRomMByItsSerial() {
        val onDevice = listOf(RomMGameRules.OnDevice("my game.iso", "BLUS30443"))
        assertEquals(listOf(demon, flower), remote(onDevice))
        assertEquals(listOf(flower), remote(onDevice, mapOf(1L to "BLUS30443")))
    }

    /** An installed game has no file name, and a broken image no serial. */
    @Test
    fun missingDetailsDontMatch() {
        val onDevice = listOf(RomMGameRules.OnDevice(null, "NPUB30001"), RomMGameRules.OnDevice("broken.iso", ""))
        assertEquals(listOf(demon, flower), remote(onDevice, mapOf(1L to "")))
        assertEquals(emptyMap<String, RomMGameLink>(), RomMGameRules.links(onDevice, listOf(demon, flower), mapOf(1L to "")))
    }

    @Test
    fun savesOfAGameOnTheDeviceBelongToTheOneInRomM() {
        val links = RomMGameRules.links(
            listOf(RomMGameRules.OnDevice("Demon's Souls (USA).iso", "BLUS30443"), RomMGameRules.OnDevice("flower.iso", "BCUS98151")),
            listOf(demon, flower),
            mapOf(2L to "BCUS98151"),
        )
        assertEquals(
            mapOf("BLUS30443" to RomMGameLink(10, 1, demon.filename), "BCUS98151" to RomMGameLink(20, 2, flower.filename)),
            links,
        )
    }
}
