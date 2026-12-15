package com.example.myapplication.utils;

import android.app.Activity;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.example.myapplication.data.FirestoreSyncManager;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.Invoice;

/**
 * Shared confirmation dialog and Room + Firestore deletion workflow for invoices/receipts.
 */
public final class InvoiceDeleteHelper {

    private InvoiceDeleteHelper() {
    }

    public static void confirmAndDelete(
            Activity activity,
            AppDatabase db,
            Invoice invoice,
            @Nullable Runnable onBeforeDelete,
            @Nullable Runnable onDeleted
    ) {
        if (activity == null || activity.isFinishing() || db == null || invoice == null) {
            return;
        }

        new AlertDialog.Builder(activity)
                .setTitle("Xác nhận xóa biên lai")
                .setMessage("Bạn có chắc muốn xóa biên lai/hóa đơn này? Dữ liệu doanh thu sẽ được cập nhật lại.")
                .setPositiveButton("Xóa", (dialog, which) -> {
                    if (onBeforeDelete != null) {
                        onBeforeDelete.run();
                    }
                    final long invoiceId = invoice.getId();
                    AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                        db.invoiceDao().deleteById(invoiceId);
                        FirestoreSyncManager.getInstance(activity).deleteInvoice(invoiceId);

                        activity.runOnUiThread(() -> {
                            Toast.makeText(activity, "Đã xóa biên lai", Toast.LENGTH_SHORT).show();
                            if (onDeleted != null) {
                                onDeleted.run();
                            }
                        });
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}
