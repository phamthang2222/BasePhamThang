package com.phamthang.launcher.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.phamthang.launcher.domain.model.home.HomeLayout

/** Database riêng của launcher: bố cục màn Home và các app đang ẩn. */
@Database(entities = [HomeItemEntity::class, HiddenAppEntity::class], version = 3, exportSchema = true)
internal abstract class LauncherDatabase : RoomDatabase() {
    abstract fun homeItemDao(): HomeItemDao
    abstract fun hiddenAppDao(): HiddenAppDao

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

        /** v3 thêm bảng app đang ẩn; bố cục màn Home giữ nguyên. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `hidden_apps` (`componentKey` TEXT NOT NULL, PRIMARY KEY(`componentKey`))"
                )
            }
        }
    }
}
