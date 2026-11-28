package com.example.myapplication.ui.invoice;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.Invoice;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;

/**
 * Lịch sử hóa đơn theo từng phòng: xem các tháng, lọc Đã thu / Chưa thu.
 * Mở bằng Intent có EXTRA_ROOM_ID (và tùy chọn EXTRA_ROOM_NUMBER để hiện tên phòng ở tiêu đề).
 */
public class InvoiceHistoryActivity extends AppCompatActivity {

    public static final String EXTRA_ROOM_ID = "EXTRA_ROOM_ID";
    public static final String EXTRA_ROOM_NUMBER = "EXTRA_ROOM_NUMBER";

    private static final int FILTER_ALL = 0;
    private static final int FILTER_PAID = 1;
    private static final int FILTER_UNPAID = 2;

    private AppDatabase db;
    private long roomId;
    private int currentFilter = FILTER_ALL;

    private final List<Invoice> allInvoices = new ArrayList<>();
    private InvoiceRoomHistoryAdapter adapter;

    private TextView tvTitle;
    private TextView tvDebtTotal;
    private TextView tvTotalCount;
    private TextView tvUnpaidMonths;
    private TextView tvEmpty;
    private RecyclerView rvInvoices;
    private Chip chipAll;
    private Chip chipPaid;
    private Chip chipUnpaid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_invoice_history);

        // Chừa chỗ cho thanh trạng thái / camera để tiêu đề không bị che
        View root = findViewById(R.id.rootInvoiceHistory);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        db = AppDatabase.getInstance(this);
        roomId = getIntent().getLongExtra(EXTRA_ROOM_ID, -1L);

        tvTitle = findViewById(R.id.tvHistTitle);
        tvDebtTotal = findViewById(R.id.tvHistDebtTotal);
        tvTotalCount = findViewById(R.id.tvHistTotalCount);
        tvUnpaidMonths = findViewById(R.id.tvHistUnpaidMonths);
        tvEmpty = findViewById(R.id.tvHistEmpty);
        rvInvoices = findViewById(R.id.rvHistInvoices);
        chipAll = findViewById(R.id.chipHistAll);
        chipPaid = findViewById(R.id.chipHistPaid);
        chipUnpaid = findViewById(R.id.chipHistUnpaid);
        MaterialButton btnBack = findViewById(R.id.btnHistBack);

        String roomNumber = getIntent().getStringExtra(EXTRA_ROOM_NUMBER);
        if (roomNumber != null && !roomNumber.isEmpty()) {
            tvTitle.setText(getString(R.string.inv_hist_title) + " - " + roomNumber);
        }

        btnBack.setOnClickListener(v -> finish());

        adapter = new InvoiceRoomHistoryAdapter(this::openInvoiceDetail);
        rvInvoices.setLayoutManager(new LinearLayoutManager(this));
        rvInvoices.setAdapter(adapter);

        chipAll.setOnCheckedChangeListener((b, checked) -> {
            if (checked) {
                currentFilter = FILTER_ALL;
                applyFilter();
            }
        });
        chipPaid.setOnCheckedChangeListener((b, checked) -> {
            if (checked) {
                currentFilter = FILTER_PAID;
                applyFilter();
            }
        });
        chipUnpaid.setOnCheckedChangeListener((b, checked) -> {
            if (checked) {
                currentFilter = FILTER_UNPAID;
                applyFilter();
            }
        });

        refreshHeaderTexts(0, 0, 0, 0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Tải lại mỗi lần quay về (ví dụ vừa xác nhận đã thu tiền ở màn chi tiết)
        loadData();
    }

    private void loadData() {
        if (roomId < 0) {
            return;
        }
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            List<Invoice> list = db.invoiceDao().getInvoicesByRoom(roomId);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                allInvoices.clear();
                if (list != null) {
                    allInvoices.addAll(list);
                }
                refreshSummary();
                applyFilter();
            });
        });
    }

    private void refreshSummary() {
        int paidCount = 0;
        int unpaidCount = 0;
        double debt = 0;
        for (Invoice inv : allInvoices) {
            if (inv.isPaid()) {
                paidCount++;
            } else {
                unpaidCount++;
                debt += inv.getTotalAmount();
            }
        }
        refreshHeaderTexts(allInvoices.size(), paidCount, unpaidCount, debt);
    }

    private void refreshHeaderTexts(int total, int paidCount, int unpaidCount, double debt) {
        tvDebtTotal.setText(getString(R.string.inv_hist_money, InvoiceRoomHistoryAdapter.formatMoney(debt)));
        tvTotalCount.setText(String.valueOf(total));
        tvUnpaidMonths.setText(String.valueOf(unpaidCount));
        chipAll.setText(getString(R.string.inv_hist_chip_all, total));
        chipPaid.setText(getString(R.string.inv_hist_chip_paid, paidCount));
        chipUnpaid.setText(getString(R.string.inv_hist_chip_unpaid, unpaidCount));
    }

    /** Lọc trong bộ nhớ trên danh sách đã tải, không gọi thêm query. */
    private void applyFilter() {
        List<Invoice> filtered = new ArrayList<>();
        for (Invoice inv : allInvoices) {
            if (currentFilter == FILTER_ALL
                    || (currentFilter == FILTER_PAID && inv.isPaid())
                    || (currentFilter == FILTER_UNPAID && !inv.isPaid())) {
                filtered.add(inv);
            }
        }
        adapter.submit(filtered);

        if (allInvoices.isEmpty()) {
            tvEmpty.setText(R.string.inv_hist_empty);
            tvEmpty.setVisibility(View.VISIBLE);
            rvInvoices.setVisibility(View.GONE);
        } else if (filtered.isEmpty()) {
            tvEmpty.setText(R.string.inv_hist_empty_filter);
            tvEmpty.setVisibility(View.VISIBLE);
            rvInvoices.setVisibility(View.GONE);
        } else {
            tvEmpty.setVisibility(View.GONE);
            rvInvoices.setVisibility(View.VISIBLE);
        }
    }

    private void openInvoiceDetail(Invoice invoice) {
        Intent intent = new Intent(this, InvoiceDetailActivity.class);
        intent.putExtra(InvoiceDetailActivity.EXTRA_INVOICE_ID, invoice.getId());
        startActivity(intent);
    }
}