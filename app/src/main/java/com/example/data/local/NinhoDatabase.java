package com.example.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {BabyEventEntity.class}, version = 1, exportSchema = false)
public abstract class NinhoDatabase extends RoomDatabase {
    public abstract BabyEventDao babyEventDao();

    public static NinhoDatabase build(Context context) {
        return Room.databaseBuilder(
                context.getApplicationContext(),
                NinhoDatabase.class,
                "ninho_care.db"
        ).build();
    }
}
