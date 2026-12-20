// SPDX-License-Identifier: GPL-2.0-or-later

package aenu.aps3e

import aenu.aps3e.Emulator.MetaInfo
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import android.util.LruCache
import androidx.fragment.app.FragmentActivity
import io.github.theprismsystem.romm.RomMCovers
import io.github.theprismsystem.romm.RomMFile
import io.github.theprismsystem.romm.RomMFileAddress
import io.github.theprismsystem.romm.RomMGameNames
import io.github.theprismsystem.romm.RomMHost
import io.github.theprismsystem.romm.RomMManager
import io.github.theprismsystem.romm.RomMPaths
import io.github.theprismsystem.romm.sync.RomMSaveSync
import io.github.theprismsystem.romm.ui.RomMPlayActivity
import io.github.theprismsystem.romm.ui.StreamingStatsPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * aPS3e's side of the games in RomM, in the app's main process. They have addresses of the kit's
 * RomMFilesProvider, so the emulator's process opens them like the images in a games folder.
 *
 * Reading a disc takes a connection, so a game's is read when it first starts. Until then the list
 * has RomM's name and cover for it, and no serial.
 */
object RomMGames {
    private const val TAG = "RomM"
    private const val PS3 = "ps3"
    private const val COVERS_KEPT = 64
    private const val COVER_WIDTH = 240

    /** Shows the list again; set by the screen with it, on the main thread. */
    @JvmField
    var onChanged: Runnable? = null

    private lateinit var discFolder: File
    private val discs = ConcurrentHashMap<Long, MetaInfo>() // by RomM's file ID
    private val onDevice = ConcurrentHashMap<String, MetaInfo>() // by pathOf
    private val covers = LruCache<Long, Bitmap>(COVERS_KEPT) // by RomM's ROM ID

    @JvmStatic
    fun initialize(context: Context) {
        System.loadLibrary("romm-kit")
        discFolder = File(context.filesDir, "romm_discs")
        RomMSaveSync.install(RomMSaves)
        RomMManager.initialize(context, Host(context))
        RomMManager.scope.launch(Dispatchers.Main) {
            RomMManager.status.map { isSignedIn }.distinctUntilChanged().drop(1).collect { onChanged?.run() }
        }
    }

    private val isSignedIn: Boolean get() = RomMManager.isInitialized && RomMManager.prefs.hasCredentials

    @JvmStatic
    fun isInRomM(game: MetaInfo) = game.iso_uri != null && RomMFileAddress.of(Uri.parse(game.iso_uri)) != null

    /** Gets the list from RomM again. */
    @JvmStatic
    fun refresh() {
        if (isSignedIn) RomMManager.scope.launch { if (RomMManager.ensureConnected()) RomMManager.refreshLibrary() }
    }

    // The list

    /** [found] on the device, and the games in RomM that aren't there. */
    @JvmStatic
    fun addTo(found: ArrayList<MetaInfo>): ArrayList<MetaInfo> {
        for (game in found) onDevice[pathOf(game)] = game
        if (!isSignedIn) return found
        RomMManager.gamePaths() // reads the stored list if that hasn't happened yet
        val catalog = RomMManager.catalog
        val serials = catalog.mapNotNull { file -> discOf(file)?.let { file.fileId to it.serial } }.toMap()
        val local = found.map { RomMGameRules.OnDevice(it.iso_uri?.let(::fileNameOf), it.serial) }
        RomMManager.onGamesScanned(catalog.mapTo(HashSet()) { it.path }, RomMGameRules.links(local, catalog, serials))
        RomMManager.onScanStarted() // ends at once, because the list doesn't read these games
        val names = RomMGameNames.names(catalog)
        val remote = RomMGameRules.remoteGames(local, catalog, serials).map { entryOf(it, names.getValue(it.fileId)) }
        return ArrayList(found + remote.sortedBy { it.name.lowercase() })
    }

    private fun fileNameOf(address: String) = Uri.parse(address).lastPathSegment.orEmpty().substringAfterLast('/')

    private fun entryOf(file: RomMFile, name: String): MetaInfo = (discOf(file) ?: MetaInfo().also {
        it.name = name
        it.serial = ""
        it.category = ""
        it.version = ""
        it.decrypt = true
    }).also { it.iso_uri = RomMFileAddress.uriOf(RomMManager.context, file).toString() }

    /** RomM's cover, for a game without an icon from its disc. */
    @JvmStatic
    fun cover(game: MetaInfo): Bitmap? {
        if (!isInRomM(game)) return null
        val romId = RomMManager.fileForPath(pathOf(game))?.romId ?: return null
        covers.get(romId)?.let { return it }
        val cover = RomMCovers.coverFile(romId)?.path ?: return null
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(cover, it) }
        val options = BitmapFactory.Options().apply { inSampleSize = (size.outWidth / COVER_WIDTH).coerceAtLeast(1) }
        return BitmapFactory.decodeFile(cover, options)?.also { covers.put(romId, it) }
    }

    // What the discs say

    private fun discFile(file: RomMFile) = File(discFolder, "${file.fileId}-${file.sizeBytes}.json")

    private fun discOf(file: RomMFile): MetaInfo? = discs[file.fileId] ?: discFile(file).takeIf { it.isFile }
        ?.let { stored -> runCatching { MetaInfo.from_json(JSONObject(stored.readText())) }.getOrNull() }
        ?.also { discs[file.fileId] = it }

    /** A game by the kit's path, if its disc was read. */
    internal fun knownGame(path: String): MetaInfo? = RomMManager.fileForPath(path)?.let(::discOf) ?: onDevice[path]

    /** Reads a game's disc or folder if that hasn't happened yet. Blocking. */
    private fun learn(path: String) {
        if (knownGame(path) != null) return
        if (Emulator.get == null) Emulator.load_library() // Application leaves it to the screens on some devices
        val file = RomMManager.fileForPath(path)
        if (file == null) {
            (if (path.startsWith("content:")) readImage(Uri.parse(path)) else Emulator.get.meta_info_from_dir(path))
                ?.let { onDevice[path] = it }
            return
        }
        val disc = readImage(RomMFileAddress.uriOf(RomMManager.context, file)) ?: return
        discFolder.mkdirs()
        discFile(file).writeText(MetaInfo.to_json(disc).toString())
        discs[file.fileId] = disc
        RomMManager.scope.launch(Dispatchers.Main) { onChanged?.run() }
    }

    private fun readImage(address: Uri): MetaInfo? = try {
        Emulator.get.meta_info_from_iso(
            Utils.detach_open_uri(RomMManager.context, address), // aPS3e closes it
            Utils.try_open_key_fd(RomMManager.context, address),
            address.toString(),
        )
    } catch (e: RuntimeException) {
        Log.w(TAG, "Reading a disc failed", e)
        null
    }

    // Starting

    /** The folder of an installed game, from its .../USRDIR/EBOOT.BIN. */
    private fun folderOf(eboot: String) = eboot.substringBeforeLast("/USRDIR/").removeSuffix("/PS3_GAME")

    /** What the kit knows a game by: its romm:// path, or for one on the device its address or folder. */
    private fun pathOf(isoUri: String?, folder: String?): String? {
        if (isoUri == null) return folder
        return when (val address = RomMFileAddress.of(Uri.parse(isoUri))) {
            is RomMFileAddress.Game -> RomMPaths.build(address.fileId, fileNameOf(isoUri))
            else -> isoUri
        }
    }

    private fun pathOf(game: MetaInfo): String = pathOf(game.iso_uri, game.eboot_path?.let(::folderOf)).orEmpty()

    /**
     * What opens the emulator's screen for a game, whose intent has one of that screen's extras. The
     * saves come down first, and a game in RomM is connected to.
     */
    @JvmStatic
    fun start(context: Context, game: Intent): Intent {
        @Suppress("DEPRECATION")
        val entry = game.getSerializableExtra(EmulatorActivity.EXTRA_META_INFO) as MetaInfo?
        var address = entry?.iso_uri ?: game.getStringExtra(EmulatorActivity.EXTRA_ISO_URI)
        if (address != null && RomMFileAddress.of(Uri.parse(address)) is RomMFileAddress.Game) {
            // The entry may be from before its disc was read, so the emulator reads it again.
            address = RomMFileAddress.uriOf(context, pathOf(address, null).orEmpty()).toString()
            game.removeExtra(EmulatorActivity.EXTRA_META_INFO)
            game.putExtra(EmulatorActivity.EXTRA_ISO_URI, address)
        }
        game.setClass(context, EmulatorActivity::class.java)
        val path = pathOf(address, entry?.eboot_path?.let(::folderOf) ?: game.getStringExtra(EmulatorActivity.EXTRA_GAME_DIR))
        return if (path != null && (isSignedIn || RomMPaths.isRomMPath(path))) RomMPlayActivity.intent(context, path, game) else game
    }

    /** Whether the game's menu offers the saves in RomM. */
    @JvmStatic
    fun canPickSaves(game: MetaInfo) = isSignedIn && RomMSaveSync.canPick(pathOf(game))

    @JvmStatic
    fun pickSaves(activity: FragmentActivity, game: MetaInfo) {
        RomMSaveSync.openPicker(pathOf(game)) { activity.supportFragmentManager }
    }

    private class Host(private val context: Context) : RomMHost {
        override val tabsBySlug = mapOf(PS3 to PS3)

        override val platformsJson = """["$PS3"]"""

        /** The core reads at most some hundred KiB at a time, from several threads and places of the disc. */
        override val engineTuningJson = """{"cache":{"block_size_mib":1.0,"foreground_slots":6,""" +
            """"background_workers":4,"read_ahead":{"maximum_blocks":128},""" +
            """"progressive":{"minimum_open_seconds":5.0,"minimum_read_calls":64}}}"""

        override val supportsSaveStates = false

        override val streamingStats = StreamingStatsPreference(context)

        override fun userDirectory(): File = Application.get_app_data_dir()

        override fun requestLibraryRescan() {
            onChanged?.run()
        }

        override fun isSupportedFileName(name: String) = RomMGameRules.isSupportedFileName(name)

        override fun learnGame(path: String) = learn(path)
    }
}
