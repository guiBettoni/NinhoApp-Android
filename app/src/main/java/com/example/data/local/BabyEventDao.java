package com.example.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface BabyEventDao {
    @Query("SELECT * FROM baby_events WHERE familyCode = :familyCode ORDER BY timestamp DESC, updatedAt DESC")
    LiveData<List<BabyEventEntity>> observeAllForFamily(String familyCode);

    @Query("SELECT * FROM baby_events WHERE familyCode = :familyCode")
    List<BabyEventEntity> getAllForFamily(String familyCode);

    @Query("SELECT * FROM baby_events WHERE id = :id AND familyCode = :familyCode LIMIT 1")
    BabyEventEntity getById(String id, String familyCode);

    @Query("SELECT MAX(timestamp) FROM baby_events WHERE familyCode = :familyCode AND category = 'feeding' AND deleted = 0")
    Long getLatestFeedingTimestamp(String familyCode);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(BabyEventEntity entity);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<BabyEventEntity> entities);

    @Query("DELETE FROM baby_events WHERE familyCode = :familyCode")
    void deleteAllForFamily(String familyCode);
}
