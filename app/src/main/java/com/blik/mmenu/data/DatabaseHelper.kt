package com.blik.mmenu.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.blik.mmenu.model.BackupPayload
import com.blik.mmenu.model.BlockDataPayload
import com.blik.mmenu.model.CategorySettings
import com.blik.mmenu.model.CustomThemePack
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.model.MenuSettings
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

class DatabaseHelper(private val context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS meta (
                k TEXT PRIMARY KEY,
                v TEXT NOT NULL
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS items (
                id TEXT PRIMARY KEY,
                type TEXT NOT NULL,
                parent_id TEXT,
                title TEXT NOT NULL,
                icon TEXT NOT NULL,
                code TEXT NOT NULL,
                package_name TEXT NOT NULL,
                visible INTEGER NOT NULL DEFAULT 1,
                adapt_theme INTEGER NOT NULL DEFAULT 1,
                fullscreen INTEGER NOT NULL DEFAULT 0,
                locked INTEGER NOT NULL DEFAULT 0,
                badge TEXT NOT NULL DEFAULT '',
                status_text TEXT NOT NULL DEFAULT '',
                pos_x REAL NOT NULL DEFAULT -1,
                pos_y REAL NOT NULL DEFAULT -1,
                sort_order INTEGER NOT NULL DEFAULT 0,
                last_opened_at INTEGER NOT NULL DEFAULT 0,
                open_count INTEGER NOT NULL DEFAULT 0,
                cat_settings_json TEXT,
                app_widget_id INTEGER NOT NULL DEFAULT -1,
                span_cols INTEGER NOT NULL DEFAULT 4,
                span_rows INTEGER NOT NULL DEFAULT 2,
                python_mode TEXT NOT NULL DEFAULT 'builtin',
                keep_alive_bg INTEGER NOT NULL DEFAULT 0,
                page INTEGER NOT NULL DEFAULT 0,
                dock_slot INTEGER NOT NULL DEFAULT -1
            )
        """.trimIndent())

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_items_parent ON items(parent_id, sort_order)")

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS block_data (
                block_id TEXT PRIMARY KEY,
                data_json TEXT NOT NULL
            )
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 6) {
            runCatching { db.execSQL("ALTER TABLE items ADD COLUMN dock_slot INTEGER NOT NULL DEFAULT -1") }
        }
        if (oldVersion < 5) {
            runCatching { db.execSQL("ALTER TABLE items ADD COLUMN page INTEGER NOT NULL DEFAULT 0") }
        }
        if (oldVersion < 4) {
            runCatching { db.execSQL("ALTER TABLE items ADD COLUMN keep_alive_bg INTEGER NOT NULL DEFAULT 0") }
        }
        if (oldVersion < 3) {
            runCatching { db.execSQL("ALTER TABLE items ADD COLUMN python_mode TEXT NOT NULL DEFAULT 'builtin'") }
        }
        if (oldVersion < 2) {
            runCatching { db.execSQL("ALTER TABLE items ADD COLUMN app_widget_id INTEGER NOT NULL DEFAULT -1") }
            runCatching { db.execSQL("ALTER TABLE items ADD COLUMN span_cols INTEGER NOT NULL DEFAULT 4") }
            runCatching { db.execSQL("ALTER TABLE items ADD COLUMN span_rows INTEGER NOT NULL DEFAULT 2") }
        }
        onCreate(db)
    }

    fun getMeta(key: String): String? {
        readableDatabase.rawQuery("SELECT v FROM meta WHERE k = ?", arrayOf(key)).use { c ->
            return if (c.moveToFirst()) c.getString(0) else null
        }
    }

    fun setMeta(key: String, value: String) {
        val cv = ContentValues().apply {
            put("k", key)
            put("v", value)
        }
        writableDatabase.insertWithOnConflict("meta", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadSettings(): MenuSettings {
        val raw = getMeta("settings_json") ?: return MenuSettings()
        return runCatching { json.decodeFromString<MenuSettings>(raw) }.getOrDefault(MenuSettings())
    }

    fun saveSettings(settings: MenuSettings) {
        setMeta("settings_json", json.encodeToString(settings))
    }

    fun loadPasswordHash(): String = getMeta("password_hash") ?: ""

    fun savePasswordHash(hash: String) = setMeta("password_hash", hash)

    fun loadVaultPasswordHash(): String = getMeta("vault_password_hash") ?: ""

    fun saveVaultPasswordHash(hash: String) = setMeta("vault_password_hash", hash)


    fun loadImportedThemes(): List<CustomThemePack> {
        val raw = getMeta("imported_themes_json") ?: return emptyList()
        return runCatching { json.decodeFromString<List<CustomThemePack>>(raw) }.getOrDefault(emptyList())
    }

    fun saveImportedThemes(themes: List<CustomThemePack>) {
        setMeta("imported_themes_json", json.encodeToString(themes))
    }

    fun loadSharedData(): Map<String, String> {
        val raw = getMeta("shared_data_json") ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())
    }

    fun saveSharedData(data: Map<String, String>) {
        setMeta("shared_data_json", json.encodeToString(data))
    }

    fun loadAllItems(): List<MenuItem> {
        val list = mutableListOf<MenuItem>()
        val sql = """
            SELECT id, type, parent_id, title, icon, code, package_name, visible,
                   adapt_theme, fullscreen, locked, badge, status_text, pos_x, pos_y,
                   sort_order, last_opened_at, open_count, cat_settings_json,
                   app_widget_id, span_cols, span_rows, python_mode, keep_alive_bg, page, dock_slot
            FROM items ORDER BY sort_order ASC
        """.trimIndent()
        readableDatabase.rawQuery(sql, null).use { c ->
            while (c.moveToNext()) {
                val catRaw = c.getString(18)
                val catSettings = if (!catRaw.isNullOrBlank()) {
                    runCatching { json.decodeFromString<CategorySettings>(catRaw) }.getOrNull()
                } else null

                list.add(
                    MenuItem(
                        id = c.getString(0),
                        type = c.getString(1),
                        parentId = c.getString(2),
                        title = c.getString(3),
                        icon = c.getString(4),
                        code = c.getString(5),
                        packageName = c.getString(6),
                        visible = c.getInt(7) != 0,
                        adaptTheme = c.getInt(8) != 0,
                        fullscreen = c.getInt(9) != 0,
                        locked = c.getInt(10) != 0,
                        badge = c.getString(11),
                        statusText = c.getString(12),
                        posX = c.getFloat(13),
                        posY = c.getFloat(14),
                        sortOrder = c.getInt(15),
                        lastOpenedAt = c.getLong(16),
                        openCount = c.getInt(17),
                        catSettings = catSettings,
                        appWidgetId = c.getInt(19),
                        spanCols = c.getInt(20).coerceIn(1, 12),
                        spanRows = c.getInt(21).coerceIn(1, 16),
                        pythonMode = c.getString(22) ?: "builtin",
                        keepAliveInBg = c.getInt(23) != 0,
                        page = c.getInt(24).coerceAtLeast(0),
                        dockSlot = c.getInt(25)
                    )
                )
            }
        }
        return list
    }

    private fun itemToValues(item: MenuItem): ContentValues = ContentValues().apply {
        put("id", item.id)
        put("type", item.type)
        put("parent_id", item.parentId)
        put("title", item.title)
        put("icon", item.icon)
        put("code", item.code)
        put("package_name", item.packageName)
        put("visible", if (item.visible) 1 else 0)
        put("adapt_theme", if (item.adaptTheme) 1 else 0)
        put("fullscreen", if (item.fullscreen) 1 else 0)
        put("locked", if (item.locked) 1 else 0)
        put("badge", item.badge)
        put("status_text", item.statusText)
        put("pos_x", item.posX)
        put("pos_y", item.posY)
        put("sort_order", item.sortOrder)
        put("last_opened_at", item.lastOpenedAt)
        put("open_count", item.openCount)
        put("cat_settings_json", item.catSettings?.let { json.encodeToString(it) })
        put("app_widget_id", item.appWidgetId)
        put("span_cols", item.spanCols)
        put("span_rows", item.spanRows)
        put("python_mode", item.pythonMode)
        put("keep_alive_bg", if (item.keepAliveInBg) 1 else 0)
        put("page", item.page)
        put("dock_slot", item.dockSlot)
    }


    fun loadItemsMetadata(): List<MenuItem> {
        val list = mutableListOf<MenuItem>()
        val sql = """
            SELECT id, type, parent_id, title, icon, '' AS code, package_name, visible,
                   adapt_theme, fullscreen, locked, badge, status_text, pos_x, pos_y,
                   sort_order, last_opened_at, open_count, cat_settings_json,
                   app_widget_id, span_cols, span_rows, python_mode, keep_alive_bg, page, dock_slot
            FROM items ORDER BY sort_order ASC
        """.trimIndent()
        readableDatabase.rawQuery(sql, null).use { c ->
            while (c.moveToNext()) {
                val catRaw = c.getString(18)
                val catSettings = if (!catRaw.isNullOrBlank()) {
                    runCatching { json.decodeFromString<CategorySettings>(catRaw) }.getOrNull()
                } else null
                list.add(
                    MenuItem(
                        id = c.getString(0),
                        type = c.getString(1),
                        parentId = c.getString(2),
                        title = c.getString(3),
                        icon = c.getString(4),
                        code = "",
                        packageName = c.getString(6),
                        visible = c.getInt(7) != 0,
                        adaptTheme = c.getInt(8) != 0,
                        fullscreen = c.getInt(9) != 0,
                        locked = c.getInt(10) != 0,
                        badge = c.getString(11),
                        statusText = c.getString(12),
                        posX = c.getFloat(13),
                        posY = c.getFloat(14),
                        sortOrder = c.getInt(15),
                        lastOpenedAt = c.getLong(16),
                        openCount = c.getInt(17),
                        catSettings = catSettings,
                        appWidgetId = c.getInt(19),
                        spanCols = c.getInt(20).coerceIn(1, 12),
                        spanRows = c.getInt(21).coerceIn(1, 16),
                        pythonMode = c.getString(22) ?: "builtin",
                        keepAliveInBg = c.getInt(23) != 0,
                        page = c.getInt(24).coerceAtLeast(0),
                        dockSlot = c.getInt(25)
                    )
                )
            }
        }
        return list
    }

    fun loadItemCode(id: String): String {
        readableDatabase.rawQuery("SELECT code FROM items WHERE id = ?", arrayOf(id)).use { c ->
            return if (c.moveToFirst()) c.getString(0) ?: "" else ""
        }
    }

    fun upsertMetadataOnly(item: MenuItem) {
        val cv = ContentValues().apply {
            put("type", item.type)
            put("parent_id", item.parentId)
            put("title", item.title)
            put("icon", item.icon)
            put("package_name", item.packageName)
            put("visible", if (item.visible) 1 else 0)
            put("adapt_theme", if (item.adaptTheme) 1 else 0)
            put("fullscreen", if (item.fullscreen) 1 else 0)
            put("locked", if (item.locked) 1 else 0)
            put("badge", item.badge)
            put("status_text", item.statusText)
            put("pos_x", item.posX)
            put("pos_y", item.posY)
            put("sort_order", item.sortOrder)
            put("last_opened_at", item.lastOpenedAt)
            put("open_count", item.openCount)
            put("cat_settings_json", item.catSettings?.let { json.encodeToString(it) })
            put("app_widget_id", item.appWidgetId)
            put("span_cols", item.spanCols)
            put("span_rows", item.spanRows)
            put("python_mode", item.pythonMode)
            put("keep_alive_bg", if (item.keepAliveInBg) 1 else 0)
        put("page", item.page)
        put("dock_slot", item.dockSlot)
        }
        val rowsUpdated = writableDatabase.update("items", cv, "id = ?", arrayOf(item.id))
        if (rowsUpdated == 0) {
            writableDatabase.insertWithOnConflict("items", null, itemToValues(item), SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun upsertMetadataBatch(items: List<MenuItem>) {
        if (items.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            items.forEach { upsertMetadataOnly(it) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertItem(item: MenuItem) {
        if ((item.type == "block" || item.type == "python") && item.code.isEmpty()) {
            upsertMetadataOnly(item)
        } else {
            writableDatabase.insertWithOnConflict("items", null, itemToValues(item), SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun upsertItemsBatch(items: List<MenuItem>) {
        if (items.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            items.forEach { item ->
                if ((item.type == "block" || item.type == "python") && item.code.isEmpty()) {
                    upsertMetadataOnly(item)
                } else {
                    db.insertWithOnConflict("items", null, itemToValues(item), SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteItems(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            ids.forEach { id ->
                db.delete("items", "id = ?", arrayOf(id))
                db.delete("block_data", "block_id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadBlockDataJson(blockId: String): String {
        readableDatabase.rawQuery("SELECT data_json FROM block_data WHERE block_id = ?", arrayOf(blockId)).use { c ->
            return if (c.moveToFirst()) c.getString(0) else "{}"
        }
    }

    fun hasBlockData(blockId: String): Boolean {
        readableDatabase.rawQuery("SELECT 1 FROM block_data WHERE block_id = ? LIMIT 1", arrayOf(blockId)).use { c ->
            return c.moveToFirst()
        }
    }

    fun saveBlockDataJson(blockId: String, dataJson: String) {
        val cv = ContentValues().apply {
            put("block_id", blockId)
            put("data_json", dataJson)
        }
        writableDatabase.insertWithOnConflict("block_data", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteBlockData(blockId: String) {
        writableDatabase.delete("block_data", "block_id = ?", arrayOf(blockId))
    }

    fun loadAllBlockData(): Map<String, BlockDataPayload> {
        val map = linkedMapOf<String, BlockDataPayload>()
        readableDatabase.rawQuery("SELECT block_id, data_json FROM block_data", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val raw = c.getString(1)
                parseBlockDataCompat(raw)?.let { map[id] = it }
            }
        }
        return map
    }

    fun parseBlockDataCompat(raw: String): BlockDataPayload? {
        return runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            val fieldsObj = obj["fields"] as? JsonObject
            val customObj = obj["custom"] as? JsonObject
            val updatedAt = obj["updatedAt"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L

            fun JsonObject?.toStringMap(): Map<String, String> {
                if (this == null) return emptyMap()
                val out = linkedMapOf<String, String>()
                entries.forEach { (k, v) ->
                    out[k] = when (v) {
                        is JsonPrimitive -> v.contentOrNull ?: v.booleanOrNull?.toString() ?: v.toString()
                        else -> v.toString()
                    }
                }
                return out
            }
            BlockDataPayload(
                fields = fieldsObj.toStringMap(),
                custom = customObj.toStringMap(),
                updatedAt = updatedAt
            )
        }.getOrNull()
    }

    fun searchBlockIdsByContent(query: String): Set<String> {
        val q = query.trim()
        if (q.isEmpty()) return emptySet()
        val result = mutableSetOf<String>()
        readableDatabase.rawQuery(
            "SELECT block_id FROM block_data WHERE data_json LIKE ? COLLATE NOCASE",
            arrayOf("%$q%")
        ).use { c ->
            while (c.moveToNext()) result.add(c.getString(0))
        }
        return result
    }

    fun replaceAllState(payload: BackupPayload) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("items", null, null)
            db.delete("block_data", null, null)

            payload.items.forEachIndexed { index, item ->
                val toInsert = if (item.sortOrder == 0 && index > 0) item.copy(sortOrder = index) else item
                db.insertWithOnConflict("items", null, itemToValues(toInsert), SQLiteDatabase.CONFLICT_REPLACE)
            }
            payload.blockData.forEach { (blockId, dataPayload) ->
                val cv = ContentValues().apply {
                    put("block_id", blockId)
                    put("data_json", json.encodeToString(dataPayload))
                }
                db.insertWithOnConflict("block_data", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            payload.settings?.let {
                val cv = ContentValues().apply {
                    put("k", "settings_json")
                    put("v", json.encodeToString(it))
                }
                db.insertWithOnConflict("meta", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            run {
                val cv = ContentValues().apply {
                    put("k", "password_hash")
                    put("v", payload.passwordHash)
                }
                db.insertWithOnConflict("meta", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            run {
                val cv = ContentValues().apply {
                    put("k", "vault_password_hash")
                    put("v", payload.vaultPasswordHash)
                }
                db.insertWithOnConflict("meta", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            run {
                val cv = ContentValues().apply {
                    put("k", "shared_data_json")
                    put("v", json.encodeToString(payload.sharedData))
                }
                db.insertWithOnConflict("meta", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getDbSizeBytes(): Long {
        val f: File = context.getDatabasePath(DB_NAME)
        val wal = File(f.absolutePath + "-wal")
        return (if (f.exists()) f.length() else 0L) + (if (wal.exists()) wal.length() else 0L)
    }

    companion object {
        private const val DB_NAME = "mmenu6.db"
        private const val DB_VERSION = 6
    }
}
