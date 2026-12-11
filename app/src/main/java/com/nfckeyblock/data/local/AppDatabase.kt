package com.nfckeyblock.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.nfckeyblock.data.local.dao.CardDao
import com.nfckeyblock.data.local.dao.ProfileDao
import com.nfckeyblock.data.local.dao.SessionDao
import com.nfckeyblock.data.local.entity.BlockAttemptEntity
import com.nfckeyblock.data.local.entity.BlockedAppEntity
import com.nfckeyblock.data.local.entity.NfcCardEntity
import com.nfckeyblock.data.local.entity.ProfileEntity
import com.nfckeyblock.data.local.entity.SessionEntity

@Database(
    entities = [
        ProfileEntity::class,
        BlockedAppEntity::class,
        NfcCardEntity::class,
        SessionEntity::class,
        BlockAttemptEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun cardDao(): CardDao
    abstract fun sessionDao(): SessionDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN profileName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sessions ADD COLUMN blockedPackagesCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sessions ADD COLUMN blockedDomainsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sessions ADD COLUMN guardSystemSettings INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE sessions ADD COLUMN blockWebDomains INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sessions ADD COLUMN autoEndMinutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    UPDATE sessions SET
                      profileName = COALESCE((SELECT profiles.name FROM profiles
                                              WHERE profiles.id = sessions.profileId), ''),
                      blockedPackagesCsv = COALESCE((SELECT group_concat(blocked_apps.packageName, ',')
                                                     FROM blocked_apps
                                                     WHERE blocked_apps.profileId = sessions.profileId), ''),
                      blockedDomainsCsv = COALESCE((SELECT profiles.blockedDomainsCsv FROM profiles
                                                    WHERE profiles.id = sessions.profileId), ''),
                      guardSystemSettings = COALESCE((SELECT profiles.guardSystemSettings FROM profiles
                                                      WHERE profiles.id = sessions.profileId), 1),
                      blockWebDomains = COALESCE((SELECT profiles.blockWebDomains FROM profiles
                                                  WHERE profiles.id = sessions.profileId), 0),
                      autoEndMinutes = COALESCE((SELECT profiles.autoEndMinutes FROM profiles
                                                 WHERE profiles.id = sessions.profileId), 0)
                    WHERE endedAt IS NULL
                    """.trimIndent()
                )
            }
        }

        /**
         * Sin encriptación de BD por defecto: el almacenamiento interno ya está cifrado
         * en reposo desde Android 10 (FBE) y no guardamos secretos en claro aquí —
         * solo HMACs cuya clave vive en el Keystore. Ver docs/SEGURIDAD.md.
         */
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "nfckeyblock.db")
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}
