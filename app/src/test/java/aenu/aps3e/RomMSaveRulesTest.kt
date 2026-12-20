// SPDX-License-Identifier: GPL-2.0-or-later

package aenu.aps3e

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RomMSaveRulesTest {
    private companion object {
        const val SERIAL = "BLUS30443"
    }

    @get:Rule
    val folder = TemporaryFolder()

    private fun file(name: String) = File(folder.root, name).apply {
        parentFile?.mkdirs()
        writeText(name)
    }

    private fun names(serial: String = SERIAL) = RomMSaveRules.members(folder.root, serial).map { it.name }

    @Test
    fun aGamesSavesAreTheFoldersThatStartWithItsSerial() {
        file("BLUS30443SAVE00/PARAM.SFO")
        file("BLUS30443SAVE00/USR-DATA/1.DAT")
        file("BLUS30443-PROFILE/PARAM.SFO")
        file("BCUS98151SAVE/PARAM.SFO")
        assertEquals(
            listOf("BLUS30443-PROFILE/PARAM.SFO", "BLUS30443SAVE00/PARAM.SFO", "BLUS30443SAVE00/USR-DATA/1.DAT"),
            names(),
        )
    }

    /** The core writes a save beside the old one and then swaps them. */
    @Test
    fun unfinishedSavesAndStrayFilesAreLeftOut() {
        file(".working_BLUS30443SAVE00/PARAM.SFO")
        file(".backup_BLUS30443SAVE00/PARAM.SFO")
        file("BLUS30443.txt")
        assertEquals(emptyList<String>(), names())
    }

    @Test
    fun withoutASerialNothingIsAGamesSave() {
        file("BLUS30443SAVE00/PARAM.SFO")
        assertEquals(emptyList<String>(), names(""))
        assertFalse(RomMSaveRules.accepts("", "BLUS30443SAVE00/PARAM.SFO"))
    }

    @Test
    fun noFolderMeansNoSaves() {
        assertEquals(emptyList<Any>(), RomMSaveRules.members(File(folder.root, "missing"), SERIAL))
    }

    @Test
    fun onlyThisGamesFilesAreAccepted() {
        assertTrue(RomMSaveRules.accepts(SERIAL, "BLUS30443SAVE00/PARAM.SFO"))
        for (name in listOf(
            "BLUS30443SAVE00", "BLUS30443SAVE00/", "BCUS98151SAVE/PARAM.SFO", "BLUS30443SAVE00/../../x", "/BLUS30443SAVE00/PARAM.SFO",
        )) {
            assertFalse(name, RomMSaveRules.accepts(SERIAL, name))
        }
    }
}
