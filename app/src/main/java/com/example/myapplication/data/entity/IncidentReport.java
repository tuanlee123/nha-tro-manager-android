package com.example.myapplication.data.entity;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import com.google.firebase.firestore.PropertyName;

@Entity(tableName = "incident_reports")
public class IncidentReport {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_RECEIVED = "RECEIVED";
    public static final String STATUS_RESOLVED = "RESOLVED";

    @PrimaryKey
    @PropertyName("id")
    private long id;

    @PropertyName("roomId")
    private long roomId;

    @PropertyName("roomNumber")
    private String roomNumber;

    @PropertyName("ownerId")
    private long ownerId;

    @PropertyName("tenantId")
    private long tenantId;

    @PropertyName("tenantName")
    private String tenantName;

    @PropertyName("description")
    private String description;

    @PropertyName("imageData")
    private String imageData;

    @PropertyName("incidentDate")
    private String incidentDate;

    @PropertyName("reportDate")
    private String reportDate;

    @PropertyName("status")
    private String status;

    @PropertyName("createdAt")
    private long createdAt;

    @PropertyName("updatedAt")
    private long updatedAt;

    public IncidentReport() {
    }

    @Ignore
    public IncidentReport(long id, long roomId, String roomNumber, long ownerId,
                          long tenantId, String tenantName, String description,
                          String imageData, String incidentDate, String reportDate,
                          String status, long createdAt, long updatedAt) {
        this.id = id;
        this.roomId = roomId;
        this.roomNumber = roomNumber;
        this.ownerId = ownerId;
        this.tenantId = tenantId;
        this.tenantName = tenantName;
        this.description = description;
        this.imageData = imageData;
        this.incidentDate = incidentDate;
        this.reportDate = reportDate;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    @PropertyName("id")
    public long getId() {
        return id;
    }

    @PropertyName("id")
    public void setId(long id) {
        this.id = id;
    }

    @PropertyName("roomId")
    public long getRoomId() {
        return roomId;
    }

    @PropertyName("roomId")
    public void setRoomId(long roomId) {
        this.roomId = roomId;
    }

    @PropertyName("roomNumber")
    public String getRoomNumber() {
        return roomNumber;
    }

    @PropertyName("roomNumber")
    public void setRoomNumber(String roomNumber) {
        this.roomNumber = roomNumber;
    }

    @PropertyName("ownerId")
    public long getOwnerId() {
        return ownerId;
    }

    @PropertyName("ownerId")
    public void setOwnerId(long ownerId) {
        this.ownerId = ownerId;
    }

    @PropertyName("tenantId")
    public long getTenantId() {
        return tenantId;
    }

    @PropertyName("tenantId")
    public void setTenantId(long tenantId) {
        this.tenantId = tenantId;
    }

    @PropertyName("tenantName")
    public String getTenantName() {
        return tenantName;
    }

    @PropertyName("tenantName")
    public void setTenantName(String tenantName) {
        this.tenantName = tenantName;
    }

    @PropertyName("description")
    public String getDescription() {
        return description;
    }

    @PropertyName("description")
    public void setDescription(String description) {
        this.description = description;
    }

    @PropertyName("imageData")
    public String getImageData() {
        return imageData;
    }

    @PropertyName("imageData")
    public void setImageData(String imageData) {
        this.imageData = imageData;
    }

    @PropertyName("incidentDate")
    public String getIncidentDate() {
        return incidentDate;
    }

    @PropertyName("incidentDate")
    public void setIncidentDate(String incidentDate) {
        this.incidentDate = incidentDate;
    }

    @PropertyName("reportDate")
    public String getReportDate() {
        return reportDate;
    }

    @PropertyName("reportDate")
    public void setReportDate(String reportDate) {
        this.reportDate = reportDate;
    }

    @PropertyName("status")
    public String getStatus() {
        return status;
    }

    @PropertyName("status")
    public void setStatus(String status) {
        this.status = status;
    }

    @PropertyName("createdAt")
    public long getCreatedAt() {
        return createdAt;
    }

    @PropertyName("createdAt")
    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    @PropertyName("updatedAt")
    public long getUpdatedAt() {
        return updatedAt;
    }

    @PropertyName("updatedAt")
    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }
}
