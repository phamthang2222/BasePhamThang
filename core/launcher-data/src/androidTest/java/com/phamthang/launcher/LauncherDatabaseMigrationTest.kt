package com.phamthang.launcher

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.phamthang.launcher.data.local.db.HomeItemEntity
import com.phamthang.launcher.data.local.db.LauncherDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherDatabaseMigrationTest {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        LauncherDatabase::class.java,
    )

    @After
    fun tearDown() {
        InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(DB_NAME)
    }

    @Test
    fun migrate1To2_mapsPageRanksToGridCellsAndPreservesDockDefaults() {
        helper.createDatabase(DB_NAME, 1).use { db ->
            db.execSQL(
                "INSERT INTO home_items (componentKey, container, page, rank) VALUES " +
                    "('com.app/R0', ${HomeItemEntity.CONTAINER_PAGE}, 0, 0), " +
                    "('com.app/R5', ${HomeItemEntity.CONTAINER_PAGE}, 0, 5), " +
                    "('com.app/R9', ${HomeItemEntity.CONTAINER_PAGE}, 1, 9), " +
                    "('com.app/Dock', ${HomeItemEntity.CONTAINER_DOCK}, 0, 3)",
            )
        }

        helper.runMigrationsAndValidate(
            DB_NAME,
            2,
            true,
            LauncherDatabase.MIGRATION_1_2,
        ).use { db ->
            db.query(
                "SELECT componentKey, cellX, cellY, spanX, spanY, itemType FROM home_items ORDER BY componentKey",
            ).use { cursor ->
                val rows = mutableMapOf<String, List<Int>>()
                while (cursor.moveToNext()) {
                    rows[cursor.getString(0)] = listOf(
                        cursor.getInt(1),
                        cursor.getInt(2),
                        cursor.getInt(3),
                        cursor.getInt(4),
                        cursor.getInt(5),
                    )
                }
                assertEquals(listOf(0, 0, 1, 1, 0), rows["com.app/Dock"])
                assertEquals(listOf(0, 0, 1, 1, 0), rows["com.app/R0"])
                assertEquals(listOf(1, 1, 1, 1, 0), rows["com.app/R5"])
                assertEquals(listOf(1, 2, 1, 1, 0), rows["com.app/R9"])
            }
        }
    }

    @Test
    fun migrate2To3_createsHiddenAppsTableAndPreservesHomeItems() {
        helper.createDatabase(DB_NAME, 2).use { db ->
            db.execSQL(
                "INSERT INTO home_items (componentKey, container, page, rank, cellX, cellY, spanX, spanY, itemType) " +
                    "VALUES ('com.keep/Main', ${HomeItemEntity.CONTAINER_PAGE}, 0, 2, 2, 1, 2, 2, 0)",
            )
        }

        helper.runMigrationsAndValidate(
            DB_NAME,
            3,
            true,
            LauncherDatabase.MIGRATION_2_3,
        ).use { db ->
            db.query(
                "SELECT componentKey, cellX, cellY, spanX, spanY FROM home_items",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("com.keep/Main", cursor.getString(0))
                assertEquals(2, cursor.getInt(1))
                assertEquals(1, cursor.getInt(2))
                assertEquals(2, cursor.getInt(3))
                assertEquals(2, cursor.getInt(4))
            }

            db.execSQL("INSERT INTO hidden_apps (componentKey) VALUES ('com.hidden/Main')")
            db.query("SELECT componentKey FROM hidden_apps").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("com.hidden/Main", cursor.getString(0))
            }
        }
    }

    @Test
    fun migrateAll1To3_opensWithRoomDatabaseBuilderAndValidatesSchema() {
        helper.createDatabase(DB_NAME, 1).use { db ->
            db.execSQL(
                "INSERT INTO home_items (componentKey, container, page, rank) VALUES " +
                    "('com.app/R5', ${HomeItemEntity.CONTAINER_PAGE}, 0, 5), " +
                    "('com.app/Dock', ${HomeItemEntity.CONTAINER_DOCK}, 0, 1)",
            )
        }

        val roomDb = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            LauncherDatabase::class.java,
            DB_NAME,
        )
            .addMigrations(LauncherDatabase.MIGRATION_1_2, LauncherDatabase.MIGRATION_2_3)
            .build()
        try {
            helper.closeWhenFinished(roomDb)
            val db = roomDb.openHelper.writableDatabase
            db.query("SELECT componentKey, cellX, cellY FROM home_items ORDER BY componentKey").use { cursor ->
                val positions = mutableMapOf<String, Pair<Int, Int>>()
                while (cursor.moveToNext()) {
                    positions[cursor.getString(0)] = cursor.getInt(1) to cursor.getInt(2)
                }
                assertEquals(0 to 0, positions["com.app/Dock"])
                assertEquals(1 to 1, positions["com.app/R5"])
            }
            db.execSQL("INSERT INTO hidden_apps (componentKey) VALUES ('com.secret/Main')")
            db.query("SELECT COUNT(*) FROM hidden_apps").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        } finally {
            roomDb.close()
        }
    }

    private companion object {
        const val DB_NAME = "launcher-migration-test.db"
    }
}
