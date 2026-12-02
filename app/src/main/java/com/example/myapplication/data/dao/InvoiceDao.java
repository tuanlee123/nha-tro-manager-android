package com.example.myapplication.data.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.example.myapplication.data.entity.Invoice;

import java.util.List;

@Dao
public interface InvoiceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insert(Invoice invoice);

    @Update
    void update(Invoice invoice);

    @Delete
    void delete(Invoice invoice);

    @Query("SELECT * FROM invoices WHERE roomId = :roomId ORDER BY year DESC, month DESC, id DESC LIMIT 1")
    Invoice getLatestInvoiceByRoom(long roomId);

    @Query("SELECT * FROM invoices WHERE roomId = :roomId AND month = :month AND year = :year LIMIT 1")
    Invoice getInvoiceByRoomAndPeriod(long roomId, int month, int year);

    @Query("SELECT * FROM invoices WHERE roomId = :roomId AND isPaid = 0 ORDER BY year DESC, month DESC, id DESC LIMIT 1")
    Invoice getUnpaidInvoiceByRoom(long roomId);

    @Query("SELECT DISTINCT roomId FROM invoices WHERE isPaid = 0")
    List<Long> getRoomIdsWithUnpaidInvoices();

    @Query("SELECT DISTINCT roomId FROM invoices WHERE ownerId = :ownerId AND isPaid = 0")
    List<Long> getRoomIdsWithUnpaidInvoicesByOwner(long ownerId);

    @Query("SELECT * FROM invoices WHERE roomId = :roomId ORDER BY year DESC, month DESC, id DESC")
    List<Invoice> getInvoicesByRoom(long roomId);

    @Query("SELECT * FROM invoices WHERE contractId = :contractId ORDER BY year DESC, month DESC, id DESC")
    List<Invoice> getInvoicesByContract(long contractId);

    @Query("SELECT * FROM invoices ORDER BY year DESC, month DESC, id DESC")
    List<Invoice> getAllInvoices();

    @Query("SELECT * FROM invoices WHERE ownerId = :ownerId ORDER BY year DESC, month DESC, id DESC")
    List<Invoice> getInvoicesByOwner(long ownerId);

    @Query("SELECT * FROM invoices WHERE ownerId = :ownerId AND isPaid = :isPaid ORDER BY year DESC, month DESC, id DESC")
    List<Invoice> getInvoicesByOwnerAndStatus(long ownerId, boolean isPaid);

    @Query("SELECT * FROM invoices WHERE id = :id LIMIT 1")
    Invoice getInvoiceById(long id);

    @Query("UPDATE invoices SET isPaid = 1, paidAt = :paidAt WHERE id = :id")
    void markAsPaid(long id, long paidAt);

    @Query("SELECT COUNT(*) FROM invoices")
    int countInvoices();

    @Query("DELETE FROM invoices WHERE roomId = :roomId")
    void deleteByRoomId(long roomId);

    @Query("DELETE FROM invoices WHERE id = :id")
    void deleteById(long id);
}
