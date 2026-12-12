package com.personalos.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class RoomEnumConverters {
    @TypeConverter fun toTaskPriority(value: String): TaskPriority = TaskPriority.valueOf(value)
    @TypeConverter fun fromTaskPriority(value: TaskPriority): String = value.name

    @TypeConverter fun toProjectStatus(value: String): ProjectStatus = ProjectStatus.valueOf(value)
    @TypeConverter fun fromProjectStatus(value: ProjectStatus): String = value.name

    @TypeConverter fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)
    @TypeConverter fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter fun toAccountKind(value: String): AccountKind = AccountKind.valueOf(value)
    @TypeConverter fun fromAccountKind(value: AccountKind): String = value.name

    @TypeConverter fun toDebtKind(value: String): DebtKind = DebtKind.valueOf(value)
    @TypeConverter fun fromDebtKind(value: DebtKind): String = value.name

    @TypeConverter fun toRepeatRule(value: String): RepeatRule = RepeatRule.valueOf(value)
    @TypeConverter fun fromRepeatRule(value: RepeatRule): String = value.name

    @TypeConverter fun toResourceKind(value: String): ResourceKind = ResourceKind.valueOf(value)
    @TypeConverter fun fromResourceKind(value: ResourceKind): String = value.name
}

@Database(
    entities = [
        ProjectEntity::class,
        TaskEntity::class,
        ScheduleEventEntity::class,
        FocusSessionEntity::class,
        GoalEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        NoteEntity::class,
        NoteFolderEntity::class,
        ResourceEntity::class,
        WalletAccountEntity::class,
        WalletTransactionEntity::class,
        WalletDebtEntity::class,
        WalletBillEntity::class,
        ReminderEntity::class,
        WalletCardEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(RoomEnumConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun projectDao(): ProjectDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun focusDao(): FocusDao
    abstract fun goalDao(): GoalDao
    abstract fun habitDao(): HabitDao
    abstract fun noteDao(): NoteDao
    abstract fun noteFolderDao(): NoteFolderDao
    abstract fun resourceDao(): ResourceDao
    abstract fun walletDao(): WalletDao
    abstract fun reminderDao(): ReminderDao
    abstract fun walletCardDao(): WalletCardDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /** Keeps all existing data: adds note folders / locks and task repeat rules. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN folderId TEXT")
                db.execSQL("ALTER TABLE notes ADD COLUMN isLocked INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tasks ADD COLUMN repeatRule TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `note_folders` (" +
                        "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `isLocked` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, `createdAtEpochMillis` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        /** Keeps all existing data: adds the cards wallet table. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `wallet_cards` (" +
                        "`id` TEXT NOT NULL, `title` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
                        "`holder` TEXT NOT NULL, `fieldsJson` TEXT NOT NULL, `frontImage` TEXT, `backImage` TEXT, " +
                        "`expiryEpochDay` INTEGER, `counterLabel` TEXT NOT NULL, `counterEpochDay` INTEGER, " +
                        "`isLocked` INTEGER NOT NULL, `createdAtEpochMillis` INTEGER NOT NULL, " +
                        "`isDeleted` INTEGER NOT NULL, `deletedAtEpochMillis` INTEGER, PRIMARY KEY(`id`))"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_wallet_cards_isDeleted` ON `wallet_cards` (`isDeleted`)")
            }
        }

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "personal_os.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}