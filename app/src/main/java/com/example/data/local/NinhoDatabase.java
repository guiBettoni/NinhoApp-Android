package com.example.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(entities = {BabyEventEntity.class}, version = 2, exportSchema = false)
public abstract class NinhoDatabase extends RoomDatabase {
    private static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE baby_events ADD COLUMN occurrenceTitle TEXT");
            db.execSQL("ALTER TABLE baby_events ADD COLUMN occurrenceTag TEXT");
            db.execSQL("ALTER TABLE baby_events ADD COLUMN showToPediatrician INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE baby_events ADD COLUMN occurrencePhoto TEXT");
            db.execSQL("ALTER TABLE baby_events ADD COLUMN occurrenceUpdatesJson TEXT");
        }
    };
    public abstract BabyEventDao babyEventDao();

    public static NinhoDatabase build(Context context) {
        return Room.databaseBuilder(
                context.getApplicationContext(),
                NinhoDatabase.class,
                "ninho_care.db"
        ).addMigrations(MIGRATION_1_2).build();
    }
}
