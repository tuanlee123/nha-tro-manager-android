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

    // --- OWNER QUERIES ---
    @Query("SELECT * FROM notifications WHERE targetRole = 'OWNER' AND (targetUserId = :ownerId OR ownerId = :ownerId OR roomId IN (SELECT id FROM rooms WHERE ownerId = :ownerId)) ORDER BY createdAt DESC")
    List<AppNotification> getNotificationsForOwner(long ownerId);

    @Query("SELECT COUNT(*) FROM notifications WHERE targetRole = 'OWNER' AND (targetUserId = :ownerId OR ownerId = :ownerId OR roomId IN (SELECT id FROM rooms WHERE ownerId = :ownerId)) AND isRead = 0")
    int getUnreadCountForOwner(long ownerId);

    @Query("UPDATE notifications SET isRead = 1 WHERE targetRole = 'OWNER' AND (targetUserId = :ownerId OR ownerId = :ownerId OR roomId IN (SELECT id FROM rooms WHERE ownerId = :ownerId))")
    void markAllAsReadForOwner(long ownerId);

    // --- TENANT QUERIES (WITH ROOM) ---
    @Query("SELECT * FROM notifications WHERE targetRole = 'TENANT' AND (targetUserId = :tenantId OR (roomId = :roomId AND targetUserId = 0 AND createdAt >= :joinedAt)) ORDER BY createdAt DESC")
    List<AppNotification> getNotificationsForTenantWithRoom(long tenantId, long roomId, long joinedAt);

    @Query("SELECT COUNT(*) FROM notifications WHERE targetRole = 'TENANT' AND (targetUserId = :tenantId OR (roomId = :roomId AND targetUserId = 0 AND createdAt >= :joinedAt)) AND isRead = 0")
    int getUnreadCountForTenantWithRoom(long tenantId, long roomId, long joinedAt);

    @Query("UPDATE notifications SET isRead = 1 WHERE targetRole = 'TENANT' AND (targetUserId = :tenantId OR (roomId = :roomId AND targetUserId = 0 AND createdAt >= :joinedAt))")
    void markAllAsReadForTenantWithRoom(long tenantId, long roomId, long joinedAt);

    // --- TENANT QUERIES (WITHOUT ROOM) ---
    @Query("SELECT * FROM notifications WHERE targetRole = 'TENANT' AND targetUserId = :tenantId ORDER BY createdAt DESC")
    List<AppNotification> getNotificationsForTenantWithoutRoom(long tenantId);

    @Query("SELECT COUNT(*) FROM notifications WHERE targetRole = 'TENANT' AND targetUserId = :tenantId AND isRead = 0")
    int getUnreadCountForTenantWithoutRoom(long tenantId);

    @Query("UPDATE notifications SET isRead = 1 WHERE targetRole = 'TENANT' AND targetUserId = :tenantId")
    void markAllAsReadForTenantWithoutRoom(long tenantId);

    // --- LEGACY / FALLBACK QUERIES ---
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
