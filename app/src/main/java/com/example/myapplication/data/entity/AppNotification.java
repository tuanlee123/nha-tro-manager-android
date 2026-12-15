package com.example.myapplication.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.google.firebase.firestore.PropertyName;

@Entity(tableName = "notifications")
public class AppNotification {
    @PrimaryKey
    private long id;
    private long targetUserId;
    private long roomId;
    private long ownerId;
    private String targetRole; // "OWNER" or "TENANT"
    private long invoiceId;
    private String title;
    private String message;
    private String type; // "NEW_INVOICE", "INVOICE_PAID", "CONTRACT_REMINDER"
    private long createdAt;

    @PropertyName("isRead")
    private boolean isRead;

    public AppNotification() {
    }

    public AppNotification(long id, long targetUserId, long roomId, String title, String message, String type, long createdAt, boolean isRead) {
        this.id = id;
        this.targetUserId = targetUserId;
        this.roomId = roomId;
        this.title = title;
        this.message = message;
        this.type = type;
        this.createdAt = createdAt;
        this.isRead = isRead;
    }

    public AppNotification(long id, long targetUserId, long roomId, long invoiceId, String title, String message, String type, long createdAt, boolean isRead) {
        this.id = id;
        this.targetUserId = targetUserId;
        this.roomId = roomId;
        this.invoiceId = invoiceId;
        this.title = title;
        this.message = message;
        this.type = type;
        this.createdAt = createdAt;
        this.isRead = isRead;
    }

    public long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(long ownerId) {
        this.ownerId = ownerId;
    }

    public String getTargetRole() {
        return targetRole;
    }

    public void setTargetRole(String targetRole) {
        this.targetRole = targetRole;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getTargetUserId() {
        return targetUserId;
    }

    public void setTargetUserId(long targetUserId) {
        this.targetUserId = targetUserId;
    }

    public long getRoomId() {
        return roomId;
    }

    public void setRoomId(long roomId) {
        this.roomId = roomId;
    }

    public long getInvoiceId() {
        return invoiceId;
    }

    public void setInvoiceId(long invoiceId) {
        this.invoiceId = invoiceId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    @PropertyName("isRead")
    public boolean isRead() {
        return isRead;
    }

    @PropertyName("isRead")
    public void setRead(boolean read) {
        isRead = read;
    }

    @androidx.room.Ignore
    public boolean getIsRead() {
        return isRead;
    }

    @androidx.room.Ignore
    public void setIsRead(boolean isRead) {
        this.isRead = isRead;
    }
}
