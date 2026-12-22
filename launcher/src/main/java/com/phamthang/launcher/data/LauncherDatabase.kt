package com.phamthang.launcher.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.phamthang.launcher.model.HomeLayout

/** Database riêng của launcher, chỉ lưu bố cục màn Home. */
@Database(entities = [HomeItemEntity::class], version = 2, exportSchema = false)
abstract class LauncherDatabase : RoomDatabase() {
    abstract fun homeItemDao(): HomeItemDao

    companion object {
        /** v1 lưu thứ tự trong trang; v2 lưu toạ độ ô. Đổi thứ tự cũ sang ô theo thứ tự đọc để giữ bố cục người dùng. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE home_items ADD COLUMN cellX INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE home_items ADD COLUMN cellY INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE home_items ADD COLUMN spanX INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE home_items ADD COLUMN spanY INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE home_items ADD COLUMN itemType INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "UPDATE home_items SET cellX = `rank` % ${HomeLayout.COLUMNS}, " +
                        "cellY = `rank` / ${HomeLayout.COLUMNS} " +
                        "WHERE container = ${HomeItemEntity.CONTAINER_PAGE}"
                )
            }
        }
    }
}
