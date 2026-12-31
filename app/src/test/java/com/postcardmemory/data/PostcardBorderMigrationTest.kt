package com.postcardmemory.data

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import com.postcardmemory.ui.detail.DRAFT_FORMAT_VERSION
import com.postcardmemory.ui.detail.PostcardEditDraft
import com.postcardmemory.ui.detail.parsePostcardEditDraft
import com.postcardmemory.ui.detail.serialize
import com.postcardmemory.utils.DEFAULT_BORDER_INTENSITY
import com.postcardmemory.utils.DEFAULT_BORDER_STYLE
import com.postcardmemory.utils.DEFAULT_BORDER_TONE
import com.postcardmemory.utils.PostcardBorderIntensity
import com.postcardmemory.utils.PostcardBorderStyle
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 178일차 STOP 6-1: Room schema 20 → 21 실제 SQLite 마이그레이션,
 * 기존/신규 엽서 기본값, 4단계 강도 저장·복원, 복제 상속, 엽서별 격리, 초안 v5 호환성 검증.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE, application = Application::class)
class PostcardBorderMigrationTest {

    private fun readSchemaJson(version: Int): JSONObject {
        val relative = "schemas/com.postcardmemory.data.PostcardDatabase/$version.json"
        val file = listOf(File(relative), File("app/$relative")).firstOrNull(File::exists)
            ?: error("schema $version.json을 찾을 수 없음(cwd=${File(".").absolutePath})")
        return JSONObject(file.readText()).getJSONObject("database")
    }

    @Test
    fun migrate20To21_preservesLegacyAndSavesBorders() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "v20_${UUID.randomUUID().toString().take(8)}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile!!.mkdirs()
        var room: PostcardDatabase? = null

        try {
            val schema20 = readSchemaJson(20)
            SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
                val entities = schema20.getJSONArray("entities")
                for (i in 0 until entities.length()) {
                    val entity = entities.getJSONObject(i)
                    db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
                }
                val setup = schema20.getJSONArray("setupQueries")
                for (i in 0 until setup.length()) {
                    db.execSQL(setup.getString(i))
                }
                db.execSQL(
                    """
                    INSERT INTO postcards (id, imagePath, title, capturedAt, backgroundColorArgb, backgroundPattern, message)
                    VALUES (10, 'legacy-img.jpg', '옛 엽서', 1700000000000, 4294966263, 'DOTS', '소중한 기록')
                    """.trimIndent()
                )
                db.version = 20
            }

            fun openRoom(): PostcardDatabase =
                Room.databaseBuilder(context, PostcardDatabase::class.java, dbName)
                    .addMigrations(PostcardDatabase.MIGRATION_20_21)
                    .allowMainThreadQueries()
                    .build()

            room = openRoom()
            val dao = room.postcardDao()

            // 기존 엽서는 현행 흰선 + DEFAULT + REGULAR로 보존되고 기존 필드가 손상되지 않는다.
            val migrated = checkNotNull(dao.getPostcardById(10L))
            assertEquals("legacy-img.jpg", migrated.imagePath)
            assertEquals("옛 엽서", migrated.title)
            assertEquals("DOTS", migrated.backgroundPattern)
            assertEquals("소중한 기록", migrated.message)
            assertEquals(DEFAULT_BORDER_STYLE, migrated.borderStyle)
            assertEquals(DEFAULT_BORDER_TONE, migrated.borderTone)
            assertEquals(DEFAULT_BORDER_INTENSITY, migrated.borderIntensity)

            // 신규 엽서 기본값 검증
            val newId = dao.insertPostcard(Postcard(imagePath = "new.jpg", title = "새 엽서"))
            val created = checkNotNull(dao.getPostcardById(newId))
            assertEquals(DEFAULT_BORDER_STYLE, created.borderStyle)
            assertEquals(DEFAULT_BORDER_TONE, created.borderTone)
            assertEquals(DEFAULT_BORDER_INTENSITY, created.borderIntensity)

            // 4단계 강도 저장·복원 및 엽서별 격리 검증
            for (intensity in PostcardBorderIntensity.entries) {
                dao.updatePostcardBackgroundState(
                    id = newId,
                    backgroundColorArgb = created.backgroundColorArgb,
                    backgroundImagePath = created.backgroundImagePath,
                    backgroundPattern = "GRID",
                    backgroundPatternDensity = 1.15f,
                    borderStyle = PostcardBorderStyle.BOTANICAL_CORNER.name,
                    borderTone = "rose",
                    borderIntensity = intensity.name
                )
                val updated = checkNotNull(dao.getPostcardById(newId))
                assertEquals(PostcardBorderStyle.BOTANICAL_CORNER.name, updated.borderStyle)
                assertEquals("rose", updated.borderTone)
                assertEquals(intensity.name, updated.borderIntensity)
            }

            // 기존 엽서(10L)는 다른 엽서(newId)의 보더 변경에 전혀 영향받지 않는다.
            val untouched = checkNotNull(dao.getPostcardById(10L))
            assertEquals(DEFAULT_BORDER_STYLE, untouched.borderStyle)
            assertEquals(DEFAULT_BORDER_TONE, untouched.borderTone)
            assertEquals(DEFAULT_BORDER_INTENSITY, untouched.borderIntensity)

            // 엽서 복제 시 보더 상태 자동 상속 검증
            val sourceForCopy = checkNotNull(dao.getPostcardById(newId))
            val copiedId = dao.insertPostcard(sourceForCopy.copy(id = 0, title = "복제 엽서"))

            // DB 닫고 재실행 후 복원 검증
            room.close()
            room = openRoom()
            val restoredCopy = checkNotNull(room.postcardDao().getPostcardById(copiedId))
            assertEquals(PostcardBorderStyle.BOTANICAL_CORNER.name, restoredCopy.borderStyle)
            assertEquals("rose", restoredCopy.borderTone)
            assertEquals(PostcardBorderIntensity.INTRICATE.name, restoredCopy.borderIntensity)
            assertEquals("GRID", restoredCopy.backgroundPattern)
        } finally {
            room?.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun editDraftV5_remainsUnchangedAndRoundTripsCleanly() {
        assertEquals(5, DRAFT_FORMAT_VERSION)
        val draft = PostcardEditDraft(
            draftFormatVersion = DRAFT_FORMAT_VERSION,
            postcardId = 42L,
            revision = 3L,
            createdAtMillis = 1000L,
            updatedAtMillis = 2000L,
            stickers = emptyList(),
            selectedStickerId = null,
            seals = emptyList(),
            selectedSealId = null,
            doodleStrokes = emptyList(),
            textStickers = emptyList(),
            selectedTextStickerId = null,
            maskingTapes = emptyList(),
            selectedMaskingTapeId = null,
            labelStickers = emptyList(),
            selectedLabelStickerId = null
        )
        val parsed = parsePostcardEditDraft(draft.serialize())
        assertNotNull(parsed)
        assertEquals(5, parsed!!.draftFormatVersion)
        assertEquals(42L, parsed.postcardId)
        assertEquals(3L, parsed.revision)
    }
}
