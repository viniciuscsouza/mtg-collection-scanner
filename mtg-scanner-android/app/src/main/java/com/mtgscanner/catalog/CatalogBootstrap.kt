package com.mtgscanner.catalog

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.GZIPInputStream

/**
 * First-run catalog install: copies the prebuilt SQLite (built by tools/catalog) from the
 * APK assets to internal storage, once. After that the app opens it read-only. There is no
 * network anywhere in this flow by design: the catalog ships inside the APK.
 */
object CatalogBootstrap {

    // AGP 9 unpacks the source asset catalog.db.gz at packaging time, so inside the APK the
    // entry is the plain catalog.db. The .gz name is kept as a fallback for build-tool changes.
    private val ASSET_CANDIDATES = listOf("catalog.db", "catalog.db.gz")
    private const val DB_NAME = "catalog.db"
    private const val STAMP_NAME = "catalog.stamp"

    /** Marker bumped when the shipped catalog changes so devices re-install. */
    const val STAMP_VALUE = "enpt-v3-20261205"

    fun isInstalled(context: Context): Boolean {
        val db = context.getDatabasePath(DB_NAME)
        val stamp = File(db.parentFile, STAMP_NAME)
        return db.exists() && db.length() > 1_000_000L && runCatching { stamp.readText() }.getOrNull() == STAMP_VALUE
    }

    fun installIfNeeded(context: Context, onBytes: (Long) -> Unit = {}): File {
        val target = context.getDatabasePath(DB_NAME)
        if (isInstalled(context)) return target
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "$DB_NAME.tmp")
        val (name, stream) = openAsset(context)
        val input: InputStream = if (name.endsWith(".gz")) GZIPInputStream(stream, 128 * 1024) else stream
        input.use { ins ->
            tmp.outputStream().buffered(256 * 1024).use { os ->
                val buf = ByteArray(256 * 1024)
                var read = ins.read(buf)
                var total = 0L
                while (read >= 0) {
                    os.write(buf, 0, read)
                    total += read
                    onBytes(total)
                    read = ins.read(buf)
                }
            }
        }
        // Same-directory rename, atomic on the Linux filesystems Android uses: a crash never
        // leaves a half-written catalog at the live path. Drop SQLite sidecars from the
        // previous install so the new file cannot inherit a stale WAL/journal.
        for (suffix in listOf("-wal", "-shm", "-journal")) {
            runCatching { File(target.parentFile, "$DB_NAME$suffix").delete() }
        }
        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        // v3 adds the alias->card join index. Do it once at install time, while the file is
        // writable, so the read-only hot path never pays for a schema migration.
        try {
            SQLiteDatabase.openDatabase(target.absolutePath, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL("CREATE INDEX IF NOT EXISTS idx_alias_card ON card_aliases(card_id)")
            }
        } catch (t: Throwable) {
            target.delete()
            throw t
        }
        File(target.parentFile, STAMP_NAME).writeText(STAMP_VALUE)
        return target
    }

    /** Drop a partial or corrupt install so the next attempt starts from the APK asset. */
    fun invalidate(context: Context) {
        val db = context.getDatabasePath(DB_NAME)
        val dir = db.parentFile ?: return
        for (name in listOf(DB_NAME, "$DB_NAME-wal", "$DB_NAME-shm", "$DB_NAME.tmp", STAMP_NAME)) {
            runCatching { File(dir, name).delete() }
        }
    }

    private fun openAsset(context: Context): Pair<String, InputStream> {
        var lastError: Throwable? = null
        for (candidate in ASSET_CANDIDATES) {
            try {
                return candidate to context.assets.open(candidate)
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw IllegalStateException("no catalog asset found in APK", lastError)
    }

    fun openReadonly(file: File): SQLiteDatabase =
        SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
}
