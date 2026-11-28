package com.example.myapplication.ui.owner;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.FirestoreSyncManager;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.Invoice;
import com.example.myapplication.data.entity.Room;
import com.example.myapplication.ui.invoice.InvoiceDetailActivity;
import com.example.myapplication.ui.invoice.InvoiceHistoryAdapter;
import com.example.myapplication.utils.SessionManager;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class RevenueStatsActivity extends AppCompatActivity implements InvoiceHistoryAdapter.OnInvoiceClickListener {

    private ImageButton btnBackStats;
    private TextView tvTotalRevenuePaid;
    private TextView tvTotalRevenueDebt;
    private TextView tvRecoveryRate;

    private ChipGroup chipGroupInvoiceFilter;
    private Chip chipFilterAllInvoices;
    private Chip chipFilterPaidInvoices;
    private Chip chipFilterUnpaidInvoices;

    private TextView tvHistoryCount;
    private TextView tvEmptyInvoiceHistory;
    private RecyclerView rvInvoiceHistory;

    private AppDatabase db;
    private SessionManager sessionManager;
    private InvoiceHistoryAdapter adapter;

    private final List<Invoice> allInvoices = new ArrayList<>();
    private final Map<Long, String> roomNumberMap = new HashMap<>();
    private final DecimalFormat df = new DecimalFormat("#,###");

    private final FirestoreSyncManager.OnSyncChangeListener syncChangeListener = this::loadInvoiceAndStatsData;

    private int currentFilterId = R.id.chipFilterAllInvoices;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_revenue_stats);

        db = AppDatabase.getInstance(this);
        sessionManager = new SessionManager(this);

        initViews();
        setupRecyclerView();
        setupListeners();
        loadInvoiceAndStatsData();
    }

    @Override
    protected void onStart() {
        super.onStart();
        FirestoreSyncManager.getInstance(this).startRealtimeSync();
        FirestoreSyncManager.getInstance(this).addOnSyncChangeListener(syncChangeListener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        FirestoreSyncManager.getInstance(this).removeOnSyncChangeListener(syncChangeListener);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadInvoiceAndStatsData();
    }

    private void initViews() {
        btnBackStats = findViewById(R.id.btnBackStats);
        tvTotalRevenuePaid = findViewById(R.id.tvTotalRevenuePaid);
        tvTotalRevenueDebt = findViewById(R.id.tvTotalRevenueDebt);
        tvRecoveryRate = findViewById(R.id.tvRecoveryRate);

        chipGroupInvoiceFilter = findViewById(R.id.chipGroupInvoiceFilter);
        chipFilterAllInvoices = findViewById(R.id.chipFilterAllInvoices);
        chipFilterPaidInvoices = findViewById(R.id.chipFilterPaidInvoices);
        chipFilterUnpaidInvoices = findViewById(R.id.chipFilterUnpaidInvoices);

        tvHistoryCount = findViewById(R.id.tvHistoryCount);
        tvEmptyInvoiceHistory = findViewById(R.id.tvEmptyInvoiceHistory);
        rvInvoiceHistory = findViewById(R.id.rvInvoiceHistory);
    }

    private void setupRecyclerView() {
        adapter = new InvoiceHistoryAdapter(this);
        rvInvoiceHistory.setLayoutManager(new LinearLayoutManager(this));
        rvInvoiceHistory.setAdapter(adapter);
    }

    private void setupListeners() {
        btnBackStats.setOnClickListener(v -> finish());

        chipGroupInvoiceFilter.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == View.NO_ID) {
                chipFilterAllInvoices.setChecked(true);
                currentFilterId = R.id.chipFilterAllInvoices;
            } else {
                currentFilterId = checkedId;
            }
            applyInvoiceFilter();
        });
    }

    private void loadInvoiceAndStatsData() {
        long ownerId = sessionManager.getUserId();
        if (ownerId <= 0) return;
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            List<Room> rooms = db.roomDao().getRoomsByOwner(ownerId);
            Map<Long, String> map = new HashMap<>();
            if (rooms != null) {
                for (Room r : rooms) {
                    map.put(r.getId(), r.getRoomNumber());
                }
            }

            List<Invoice> invoices = db.invoiceDao().getInvoicesByOwner(ownerId);
            double paidSum = 0.0;
            double debtSum = 0.0;

            if (invoices != null) {
                for (Invoice inv : invoices) {
                    if (inv.isPaid()) {
                        paidSum += inv.getTotalAmount();
                    } else {
                        debtSum += inv.getTotalAmount();
                    }
                }
            }

            final double finalPaid = paidSum;
            final double finalDebt = debtSum;
            final double grandTotal = finalPaid + finalDebt;
            final double recoveryPct = grandTotal > 0 ? (finalPaid / grandTotal) * 100.0 : 0.0;

            runOnUiThread(() -> {
                roomNumberMap.clear();
                roomNumberMap.putAll(map);

                tvTotalRevenuePaid.setText(df.format(finalPaid) + " đ");
                tvTotalRevenueDebt.setText(df.format(finalDebt) + " đ");
                tvRecoveryRate.setText(String.format(Locale.getDefault(), "%.1f%%", recoveryPct));

                allInvoices.clear();
                if (invoices != null) {
                    allInvoices.addAll(invoices);
                }

                applyInvoiceFilter();
            });
        });
    }

    private void applyInvoiceFilter() {
        List<Invoice> filtered = new ArrayList<>();
        for (Invoice inv : allInvoices) {
            if (currentFilterId == R.id.chipFilterPaidInvoices) {
                if (inv.isPaid()) {
                    filtered.add(inv);
                }
            } else if (currentFilterId == R.id.chipFilterUnpaidInvoices) {
                if (!inv.isPaid()) {
                    filtered.add(inv);
                }
            } else {
                // All
                filtered.add(inv);
            }
        }

        adapter.setData(filtered, roomNumberMap);
        tvHistoryCount.setText(String.format(Locale.getDefault(), "(%d hóa đơn)", filtered.size()));

        if (filtered.isEmpty()) {
            tvEmptyInvoiceHistory.setVisibility(View.VISIBLE);
            rvInvoiceHistory.setVisibility(View.GONE);
        } else {
            tvEmptyInvoiceHistory.setVisibility(View.GONE);
            rvInvoiceHistory.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onInvoiceClick(Invoice invoice) {
        Intent intent = new Intent(this, InvoiceDetailActivity.class);
        intent.putExtra(InvoiceDetailActivity.EXTRA_INVOICE_ID, invoice.getId());
        startActivity(intent);
    }
}
