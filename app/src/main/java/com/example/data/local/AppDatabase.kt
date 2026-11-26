package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.Appointment
import com.example.data.model.Business
import com.example.data.model.BusinessService
import com.example.data.model.User

// Versión 2: se agregan las tablas de usuarios y negocios, y el negocio/usuario de cada cita
// Versión 3: se agrega la ubicación (latitud/longitud) de cada negocio para el mapa
// Versión 4: cada negocio tiene sus propios servicios y complementos (tabla business_services)
@Database(
    entities = [Appointment::class, User::class, Business::class, BusinessService::class],
    version = 4,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appointmentDao(): AppointmentDao
    abstract fun userDao(): UserDao
    abstract fun businessDao(): BusinessDao
    abstract fun businessServiceDao(): BusinessServiceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Migración 1 -> 2: conserva las citas que ya estaban guardadas.
         * Las citas existentes quedan asignadas a la barbería (businessId = 1).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `appointments` ADD COLUMN `businessId` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `appointments` ADD COLUMN `requestedByUserId` INTEGER")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `users` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`email` TEXT NOT NULL, " +
                        "`phone` TEXT NOT NULL, " +
                        "`passwordHash` TEXT NOT NULL, " +
                        "`passwordSalt` TEXT NOT NULL, " +
                        "`role` TEXT NOT NULL, " +
                        "`businessId` INTEGER, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_users_email` ON `users` (`email`)")

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `businesses` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`description` TEXT NOT NULL, " +
                        "`address` TEXT NOT NULL, " +
                        "`phone` TEXT NOT NULL, " +
                        "`openHour` INTEGER NOT NULL, " +
                        "`closeHour` INTEGER NOT NULL, " +
                        "`isActive` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
            }
        }

        /**
         * Migración 2 -> 3: agrega latitud y longitud a los negocios.
         * A la barbería (id 1) se le pone su ubicación real y, si todavía tenía la dirección
         * de ejemplo, también su dirección real.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `businesses` ADD COLUMN `latitude` REAL")
                db.execSQL("ALTER TABLE `businesses` ADD COLUMN `longitude` REAL")
                db.execSQL(
                    "UPDATE `businesses` SET `latitude` = ?, `longitude` = ? WHERE `id` = ?",
                    arrayOf<Any>(Business.DEFAULT_LATITUDE, Business.DEFAULT_LONGITUDE, Business.DEFAULT_BUSINESS_ID)
                )
                db.execSQL(
                    "UPDATE `businesses` SET `address` = ? WHERE `id` = ? AND `address` = ?",
                    arrayOf<Any>(Business.DEFAULT_ADDRESS, Business.DEFAULT_BUSINESS_ID, Business.OLD_PLACEHOLDER_ADDRESS)
                )
            }
        }

        /**
         * Migración 3 -> 4: crea la tabla de servicios por negocio y le pasa a la barbería
         * (id 1) los servicios y complementos que antes estaban fijos en el código.
         * Los demás negocios empiezan sin servicios y su Cliente los agrega.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `business_services` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`businessId` INTEGER NOT NULL, " +
                        "`code` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`description` TEXT NOT NULL, " +
                        "`price` REAL NOT NULL, " +
                        "`durationMinutes` INTEGER NOT NULL, " +
                        "`isAddon` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_business_services_businessId` " +
                        "ON `business_services` (`businessId`)"
                )
                BusinessService.barberiaDefaults(Business.DEFAULT_BUSINESS_ID).forEach { s ->
                    db.execSQL(
                        "INSERT INTO `business_services` " +
                            "(`businessId`, `code`, `name`, `description`, `price`, `durationMinutes`, `isAddon`, `sortOrder`) " +
                            "SELECT ?, ?, ?, ?, ?, ?, ?, ? WHERE EXISTS (SELECT 1 FROM `businesses` WHERE `id` = ?)",
                        arrayOf<Any>(
                            s.businessId, s.code, s.name, s.description, s.price,
                            s.durationMinutes, if (s.isAddon) 1 else 0, s.sortOrder, s.businessId
                        )
                    )
                }
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "citafacil_user_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
