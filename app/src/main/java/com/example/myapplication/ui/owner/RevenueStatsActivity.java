package com.example.myapplication.ui.owner;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatSpinner;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.FirestoreSyncManager;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.Invoice;
import com.example.myapplication.data.entity.Room;
import com.example.myapplication.ui.invoice.InvoiceDetailActivity;
import com.example.myapplication.ui.invoice.InvoiceHistoryAdapter;
import com.example.myapplication.utils.RevenueFilterHelper;
import com.example.myapplication.utils.SessionManager;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

public class RevenueStatsActivity extends AppCompatActivity
        implements InvoiceHistoryAdapter.OnInvoiceClickListener {

    private ImageButton btnBackStats;
    private AppCompatSpinner spStatsFilterMonth;
    private AppCompatSpinner spStatsFilterYear;
    private AppCompatSpinner spinnerFilterRoom;

    private TextView tvTotalRevenueExpected;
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
    private final List<Integer> availableYears = new ArrayList<>();
    private final List<String> availableRooms = new ArrayList<>();
    private final DecimalFormat df = new DecimalFormat("#,###");

    private final FirestoreSyncManager.OnSyncChangeListener syncChangeListener = this::loadInvoiceAndStatsData;

    private int selectedMonth = 0; // 0 = All months
    private int selectedYear = 0;  // 0 = All years
    private String selectedRoom = ""; // "" = All rooms
    private int currentFilterId = R.id.chipFilterAllInvoices;
    private boolean isUpdatingYearSpinner = false;
    private boolean isUpdatingRoomSpinner = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_revenue_stats);

        db = AppDatabase.getInstance(this);
        sessionManager = new SessionManager(this);

        initViews();
        setupRecyclerView();
        setupSpinners();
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
        spStatsFilterMonth = findViewById(R.id.spStatsFilterMonth);
        spStatsFilterYear = findViewById(R.id.spStatsFilterYear);
        spinnerFilterRoom = findViewById(R.id.spinnerFilterRoom);

        tvTotalRevenueExpected = findViewById(R.id.tvTotalRevenueExpected);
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

    private void setupSpinners() {
        List<String> monthOptions = new ArrayList<>();
        monthOptions.add("Tất cả tháng");
        for (int m = 1; m <= 12; m++) {
            monthOptions.add("Tháng " + m);
        }
        ArrayAdapter<String> monthAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, monthOptions);
        spStatsFilterMonth.setAdapter(monthAdapter);

        updateYearSpinner(Collections.emptyList());
        updateRoomSpinner(Collections.emptyList());
    }

    private void updateYearSpinner(List<Invoice> invoices) {
        TreeSet<Integer> yearSet = new TreeSet<>(Collections.reverseOrder());
        int currentYear = Calendar.getInstance().get(Calendar.YEAR);
        yearSet.add(currentYear);
        if (invoices != null) {
            for (Invoice inv : invoices) {
                if (inv.getYear() > 0) {
                    yearSet.add(inv.getYear());
                }
            }
        }

        List<Integer> newYears = new ArrayList<>();
        newYears.add(0);
        newYears.addAll(yearSet);

        if (newYears.equals(availableYears)) {
            return;
        }

        availableYears.clear();
        availableYears.addAll(newYears);

        List<String> yearLabels = new ArrayList<>();
        for (Integer y : availableYears) {
            yearLabels.add(y == 0 ? "Tất cả năm" : "Năm " + y);
        }

        isUpdatingYearSpinner = true;
        ArrayAdapter<String> yearAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, yearLabels);
        spStatsFilterYear.setAdapter(yearAdapter);

        int idx = availableYears.indexOf(selectedYear);
        if (idx < 0) {
            idx = 0;
            selectedYear = 0;
        }
        spStatsFilterYear.setSelection(idx);
        isUpdatingYearSpinner = false;
    }

    private void updateRoomSpinner(List<String> mergedRoomNames) {
        List<String> newRooms = new ArrayList<>();
        newRooms.add("");
        if (mergedRoomNames != null) {
            newRooms.addAll(mergedRoomNames);
        }

        if (newRooms.equals(availableRooms)) {
            return;
        }

        availableRooms.clear();
        availableRooms.addAll(newRooms);

        List<String> roomLabels = new ArrayList<>();
        for (String rName : availableRooms) {
            roomLabels.add(RevenueFilterHelper.formatRoomLabel(rName));
        }

        isUpdatingRoomSpinner = true;
        ArrayAdapter<String> roomAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, roomLabels);
        spinnerFilterRoom.setAdapter(roomAdapter);

        int idx = availableRooms.indexOf(selectedRoom);
        if (idx < 0) {
            idx = 0;
            selectedRoom = "";
        }
        spinnerFilterRoom.setSelection(idx);
        isUpdatingRoomSpinner = false;
    }

    private void setupListeners() {
        btnBackStats.setOnClickListener(v -> finish());

        spStatsFilterMonth.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedMonth = position;
                applyInvoiceFilter();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        spStatsFilterYear.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (isUpdatingYearSpinner) return;
                if (position >= 0 && position < availableYears.size()) {
                    selectedYear = availableYears.get(position);
                    applyInvoiceFilter();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        spinnerFilterRoom.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (isUpdatingRoomSpinner) return;
                if (position >= 0 && position < availableRooms.size()) {
                    selectedRoom = availableRooms.get(position);
                    applyInvoiceFilter();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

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
            List<Invoice> invoices = db.invoiceDao().getInvoicesByOwner(ownerId);

            Map<Long, String> map = new HashMap<>();
            List<String> mergedRoomOptions = RevenueFilterHelper.buildMergedRoomOptions(rooms, invoices, map);

            runOnUiThread(() -> {
                roomNumberMap.clear();
                roomNumberMap.putAll(map);

                allInvoices.clear();
                if (invoices != null) {
                    allInvoices.addAll(invoices);
                }

                updateYearSpinner(allInvoices);
                updateRoomSpinner(mergedRoomOptions);
                applyInvoiceFilter();
            });
        });
    }

    private void applyInvoiceFilter() {
        List<Invoice> periodInvoices = new ArrayList<>();
        double paidSum = 0.0;
        double debtSum = 0.0;
        int paidCount = 0;
        int unpaidCount = 0;

        for (Invoice inv : allInvoices) {
            if (selectedMonth > 0 && inv.getMonth() != selectedMonth) {
                continue;
            }
            if (selectedYear > 0 && inv.getYear() != selectedYear) {
                continue;
            }
            if (!RevenueFilterHelper.matchesRoom(inv, selectedRoom, roomNumberMap)) {
                continue;
            }
            periodInvoices.add(inv);
            if (inv.isPaid()) {
                paidSum += inv.getTotalAmount();
                paidCount++;
            } else {
                debtSum += inv.getTotalAmount();
                unpaidCount++;
            }
        }

        double expectedSum = paidSum + debtSum;
        double recoveryPct = expectedSum > 0 ? (paidSum / expectedSum) * 100.0 : 0.0;

        tvTotalRevenueExpected.setText(df.format(expectedSum) + " đ");
        tvTotalRevenuePaid.setText(df.format(paidSum) + " đ");
        tvTotalRevenueDebt.setText(df.format(debtSum) + " đ");
        tvRecoveryRate.setText(String.format(Locale.getDefault(), "%.1f%%", recoveryPct));

        chipFilterAllInvoices.setText("Tất cả (" + periodInvoices.size() + ")");
        chipFilterPaidInvoices.setText("Đã thu (" + paidCount + ")");
        chipFilterUnpaidInvoices.setText("Chưa thu (" + unpaidCount + ")");

        List<Invoice> filtered = new ArrayList<>();
        for (Invoice inv : periodInvoices) {
            if (currentFilterId == R.id.chipFilterPaidInvoices) {
                if (inv.isPaid()) {
                    filtered.add(inv);
                }
            } else if (currentFilterId == R.id.chipFilterUnpaidInvoices) {
                if (!inv.isPaid()) {
                    filtered.add(inv);
                }
            } else {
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
