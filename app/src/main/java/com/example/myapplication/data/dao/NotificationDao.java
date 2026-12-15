package com.example.myapplication.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.example.myapplication.data.entity.AppNotification;

import java.util.List;

@Dao
public interface NotificationDao {

    @Query("SELECT * FROM notifications WHERE targetUserId = :userId ORDER BY createdAt DESC")
    List<AppNotification> getNotificationsByUser(long userId);

    @Query("SELECT COUNT(*) FROM notifications WHERE targetUserId = :userId AND isRead = 0")
    int getUnreadCountByUser(long userId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(AppNotification notification);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertOrUpdate(AppNotification notification);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<AppNotification> notifications);

    @Update
    void update(AppNotification notification);

    @Query("UPDATE notifications SET isRead = 1 WHERE targetUserId = :userId")
    void markAllAsRead(long userId);
}
