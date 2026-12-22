package com.example.myapplication.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.myapplication.data.entity.IncidentReport;

import java.util.List;

@Dao
public interface IncidentReportDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertOrUpdate(IncidentReport report);

    @Query("SELECT * FROM incident_reports WHERE ownerId = :ownerId ORDER BY createdAt DESC")
    List<IncidentReport> getReportsByOwner(long ownerId);

    @Query("SELECT * FROM incident_reports WHERE roomId = :roomId ORDER BY createdAt DESC")
    List<IncidentReport> getReportsByRoom(long roomId);

    @Query("SELECT COUNT(*) FROM incident_reports WHERE ownerId = :ownerId AND status != 'RESOLVED'")
    int getPendingCountByOwner(long ownerId);

    @Query("SELECT COUNT(*) FROM incident_reports WHERE roomId = :roomId AND status != 'RESOLVED'")
    int getPendingCountByRoom(long roomId);

    @Query("DELETE FROM incident_reports WHERE id = :id")
    void deleteById(long id);
}
