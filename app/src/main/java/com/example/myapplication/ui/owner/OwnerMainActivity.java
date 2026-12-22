package com.example.myapplication.ui.owner;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatSpinner;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.example.myapplication.R;
import com.example.myapplication.data.FirestoreSyncManager;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.AppNotification;
import com.example.myapplication.data.entity.Contract;
import com.example.myapplication.data.entity.IncidentReport;
import com.example.myapplication.data.entity.Invoice;
import com.example.myapplication.data.entity.Room;
import com.example.myapplication.data.entity.User;
import com.example.myapplication.ui.auth.LoginActivity;
import com.example.myapplication.ui.invoice.InvoiceDetailActivity;
import com.example.myapplication.ui.invoice.InvoiceHistoryAdapter;
import com.example.myapplication.utils.ImageBase64Helper;
import com.example.myapplication.utils.OwnerBottomNavHelper;
import com.example.myapplication.utils.RevenueFilterHelper;
import com.example.myapplication.utils.SessionManager;
import com.example.myapplication.worker.ContractReminderWorker;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;

public class OwnerMainActivity extends AppCompatActivity
        implements RoomAdapter.OnRoomActionListener, InvoiceHistoryAdapter.OnInvoiceClickListener {

    // Bottom Navigation & Tab Containers
    private BottomNavigationView bottomNavOwner;
    private NestedScrollView layoutTabRooms;
    private NestedScrollView layoutTabRevenue;
    private NestedScrollView layoutTabAccount;

    // Tab 1: Rooms
    private TextView tvOwnerName;
    private TextView tvBoardingHouseName;
    private Button btnAddRoomHeader;
    private EditText etSearchRoom;
    private TextView btnClearSearch;

    private TextView tvTotalRoomsCount;
    private TextView tvVacantRoomsCount;
    private TextView tvOccupiedRoomsCount;
    private TextView tvDebtRoomsCount;

    private ChipGroup chipGroupFilter;
    private Chip chipAll;
    private Chip chipVacant;
    private Chip chipOccupied;
    private Chip chipDebt;

    private RecyclerView rvRooms;
    private TextView tvEmptyRooms;

    // Tab 2: Revenue
    private AppCompatSpinner spRevFilterMonth;
    private AppCompatSpinner spRevFilterYear;
    private AppCompatSpinner spinnerFilterRoom;
    private TextView tvRevTotalExpected;
    private TextView tvRevTotalPaid;
    private TextView tvRevTotalDebt;
    private TextView tvRevRecoveryRate;
    private ChipGroup chipGroupRevFilter;
    private Chip chipRevAll;
    private Chip chipRevPaid;
    private Chip chipRevUnpaid;
    private TextView tvRevHistoryCount;
    private TextView tvEmptyRevHistory;
    private RecyclerView rvRevInvoices;

    // Tab 3: Notifications
    private NestedScrollView layoutTabNotifications;
    private MaterialButton btnMarkAllRead;
    private TextView tvEmptyNotifications;
    private RecyclerView rvNotifications;
    private NotificationAdapter notificationAdapter;
    private final List<AppNotification> allNotifications = new ArrayList<>();

    // Tab 4: Incidents
    private NestedScrollView layoutTabIncidents;
    private TextView tvEmptyOwnerIncidents;
    private RecyclerView rvOwnerIncidents;
    private IncidentReportAdapter incidentReportAdapter;
    private final List<IncidentReport> allIncidents = new ArrayList<>();

    // Tab 4: Account & VietQR Config
    private TextInputEditText etAccountBoardingHouse;
    private TextInputEditText etAccountFullName;
    private TextInputEditText etAccountPhone;
    private TextView tvAccountRole;
    private Button btnSaveAccountInfo;
    private TextInputEditText etOwnerOldPassword;
    private TextInputEditText etOwnerNewPassword;
    private TextInputEditText etOwnerConfirmPassword;
    private Button btnChangePasswordOwner;
    private AppCompatSpinner spAccountBank;
    private TextInputEditText etAccountBankNo;
    private TextInputEditText etAccountBankName;
    private Button btnSaveVietQrTab;
    private Button btnLogoutOwner;

    private AppDatabase db;
    private SessionManager sessionManager;
    private User currentOwner;

    private RoomAdapter roomAdapter;
    private InvoiceHistoryAdapter invoiceHistoryAdapter;

    private final List<RoomAdapter.RoomItem> allRoomItems = new ArrayList<>();
    private int currentRoomFilterId = R.id.chipAll;
    private String currentSearchQuery = "";

    private final List<Invoice> allInvoices = new ArrayList<>();
    private final Map<Long, String> roomNumberMap = new HashMap<>();
    private final List<Integer> availableYears = new ArrayList<>();
    private final List<String> availableRooms = new ArrayList<>();
    private int selectedRevMonth = 0; // 0 = All months
    private int selectedRevYear = 0;  // 0 = All years
    private String selectedRevRoom = ""; // "" = All rooms
    private int currentRevFilterId = R.id.chipRevAll;
    private boolean isUpdatingYearSpinner = false;
    private boolean isUpdatingRoomSpinner = false;

    private final List<BankItem> bankList = new ArrayList<>();
    private boolean vietQrFormPopulated = false;

    private final DecimalFormat df = new DecimalFormat("#,###");
    private final FirestoreSyncManager.OnSyncChangeListener syncChangeListener = () -> {
        loadOwnerAndRoomData();
        loadNotificationsData();
        loadIncidentsData();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_owner_main);

        db = AppDatabase.getInstance(this);
        sessionManager = new SessionManager(this);

        initViews();
        setupRecyclerViews();
        setupSpinners();
        setupListeners();
        int initialTab = getIntent().getIntExtra(OwnerBottomNavHelper.EXTRA_SELECTED_TAB, R.id.nav_rooms);
        selectTab(initialTab);
        checkNotificationPermission();
        schedulePeriodicContractReminder();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.hasExtra(OwnerBottomNavHelper.EXTRA_SELECTED_TAB)) {
            int targetTab = intent.getIntExtra(OwnerBottomNavHelper.EXTRA_SELECTED_TAB, R.id.nav_rooms);
            selectTab(targetTab);
        }
        loadOwnerAndRoomData();
    }

    private void checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                        101
                );
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        FirestoreSyncManager.getInstance(this).startRealtimeSync();
        FirestoreSyncManager.getInstance(this).addOnSyncChangeListener(syncChangeListener);
        FirestoreSyncManager.getInstance(this).startListeningNotifications(sessionManager.getUserId(), this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        FirestoreSyncManager.getInstance(this).removeOnSyncChangeListener(syncChangeListener);
        FirestoreSyncManager.getInstance(this).stopListeningNotifications();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadOwnerAndRoomData();
        loadNotificationsData();
        loadIncidentsData();
    }

    private void initViews() {
        bottomNavOwner = findViewById(R.id.bottomNavOwner);
        layoutTabRooms = findViewById(R.id.layoutTabRooms);
        layoutTabRevenue = findViewById(R.id.layoutTabRevenue);
        layoutTabNotifications = findViewById(R.id.layoutTabNotifications);
        layoutTabIncidents = findViewById(R.id.layoutTabIncidents);
        layoutTabAccount = findViewById(R.id.layoutTabAccount);

        // Tab 1: Rooms
        tvOwnerName = findViewById(R.id.tvOwnerName);
        tvBoardingHouseName = findViewById(R.id.tvBoardingHouseName);
        btnAddRoomHeader = findViewById(R.id.btnAddRoomHeader);
        etSearchRoom = findViewById(R.id.etSearchRoom);
        btnClearSearch = findViewById(R.id.btnClearSearch);

        tvTotalRoomsCount = findViewById(R.id.tvTotalRoomsCount);
        tvVacantRoomsCount = findViewById(R.id.tvVacantRoomsCount);
        tvOccupiedRoomsCount = findViewById(R.id.tvOccupiedRoomsCount);
        tvDebtRoomsCount = findViewById(R.id.tvDebtRoomsCount);

        chipGroupFilter = findViewById(R.id.chipGroupFilter);
        chipAll = findViewById(R.id.chipAll);
        chipVacant = findViewById(R.id.chipVacant);
        chipOccupied = findViewById(R.id.chipOccupied);
        chipDebt = findViewById(R.id.chipDebt);

        rvRooms = findViewById(R.id.rvRooms);
        tvEmptyRooms = findViewById(R.id.tvEmptyRooms);

        // Tab 2: Revenue
        spRevFilterMonth = findViewById(R.id.spRevFilterMonth);
        spRevFilterYear = findViewById(R.id.spRevFilterYear);
        spinnerFilterRoom = findViewById(R.id.spinnerFilterRoom);
        tvRevTotalExpected = findViewById(R.id.tvRevTotalExpected);
        tvRevTotalPaid = findViewById(R.id.tvRevTotalPaid);
        tvRevTotalDebt = findViewById(R.id.tvRevTotalDebt);
        tvRevRecoveryRate = findViewById(R.id.tvRevRecoveryRate);
        chipGroupRevFilter = findViewById(R.id.chipGroupRevFilter);
        chipRevAll = findViewById(R.id.chipRevAll);
        chipRevPaid = findViewById(R.id.chipRevPaid);
        chipRevUnpaid = findViewById(R.id.chipRevUnpaid);
        tvRevHistoryCount = findViewById(R.id.tvRevHistoryCount);
        tvEmptyRevHistory = findViewById(R.id.tvEmptyRevHistory);
        rvRevInvoices = findViewById(R.id.rvRevInvoices);

        // Tab 3: Notifications
        btnMarkAllRead = findViewById(R.id.btnMarkAllRead);
        tvEmptyNotifications = findViewById(R.id.tvEmptyNotifications);
        rvNotifications = findViewById(R.id.rvNotifications);

        // Tab 4: Incidents
        tvEmptyOwnerIncidents = findViewById(R.id.tvEmptyOwnerIncidents);
        rvOwnerIncidents = findViewById(R.id.rvOwnerIncidents);

        // Tab 5: Account
        etAccountBoardingHouse = findViewById(R.id.etAccountBoardingHouse);
        etAccountFullName = findViewById(R.id.etAccountFullName);
        etAccountPhone = findViewById(R.id.etAccountPhone);
        tvAccountRole = findViewById(R.id.tvAccountRole);
        btnSaveAccountInfo = findViewById(R.id.btnSaveAccountInfo);
        etOwnerOldPassword = findViewById(R.id.etOwnerOldPassword);
        etOwnerNewPassword = findViewById(R.id.etOwnerNewPassword);
        etOwnerConfirmPassword = findViewById(R.id.etOwnerConfirmPassword);
        btnChangePasswordOwner = findViewById(R.id.btnChangePasswordOwner);
        spAccountBank = findViewById(R.id.spAccountBank);
        etAccountBankNo = findViewById(R.id.etAccountBankNo);
        etAccountBankName = findViewById(R.id.etAccountBankName);
        btnSaveVietQrTab = findViewById(R.id.btnSaveVietQrTab);
        btnLogoutOwner = findViewById(R.id.btnLogoutOwner);

        String fullName = sessionManager.getFullName();
        String phone = sessionManager.getPhone();
        tvOwnerName.setText("Xin chào, " + fullName);
        if (etAccountFullName != null) etAccountFullName.setText(fullName);
        if (etAccountPhone != null) etAccountPhone.setText(phone);
        tvAccountRole.setText("Chủ trọ");
        etSearchRoom.clearFocus();
    }

    private void setupRecyclerViews() {
        roomAdapter = new RoomAdapter(this);
        rvRooms.setLayoutManager(new LinearLayoutManager(this));
        rvRooms.setAdapter(roomAdapter);

        invoiceHistoryAdapter = new InvoiceHistoryAdapter(this);
        rvRevInvoices.setLayoutManager(new LinearLayoutManager(this));
        rvRevInvoices.setAdapter(invoiceHistoryAdapter);

        notificationAdapter = new NotificationAdapter(this::onNotificationClicked);
        rvNotifications.setLayoutManager(new LinearLayoutManager(this));
        rvNotifications.setAdapter(notificationAdapter);

        incidentReportAdapter = new IncidentReportAdapter(false, this::showIncidentDetailDialog);
        rvOwnerIncidents.setLayoutManager(new LinearLayoutManager(this));
        rvOwnerIncidents.setAdapter(incidentReportAdapter);
    }

    private void setupSpinners() {
        // Month spinner
        List<String> monthOptions = new ArrayList<>();
        monthOptions.add("Tất cả tháng");
        for (int m = 1; m <= 12; m++) {
            monthOptions.add("Tháng " + m);
        }
        ArrayAdapter<String> monthAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, monthOptions);
        spRevFilterMonth.setAdapter(monthAdapter);

        // Initial Year and Room spinners
        updateYearSpinner(Collections.emptyList());
        updateRoomSpinner(Collections.emptyList());

        // Bank spinner (Tab 3)
        bankList.clear();
        bankList.add(new BankItem("MB Bank", "970422"));
        bankList.add(new BankItem("Vietcombank", "970436"));
        bankList.add(new BankItem("Techcombank", "970407"));
        bankList.add(new BankItem("BIDV", "970418"));
        bankList.add(new BankItem("VietinBank", "970415"));
        bankList.add(new BankItem("Agribank", "970405"));
        bankList.add(new BankItem("ACB", "970416"));
        bankList.add(new BankItem("VPBank", "970432"));

        ArrayAdapter<BankItem> bankAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, bankList);
        spAccountBank.setAdapter(bankAdapter);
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
        newYears.add(0); // 0 = All years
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
        spRevFilterYear.setAdapter(yearAdapter);

        int idx = availableYears.indexOf(selectedRevYear);
        if (idx < 0) {
            idx = 0;
            selectedRevYear = 0;
        }
        spRevFilterYear.setSelection(idx);
        isUpdatingYearSpinner = false;
    }

    private void updateRoomSpinner(List<String> mergedRoomNames) {
        List<String> newRooms = new ArrayList<>();
        newRooms.add(""); // "" = All rooms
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
        ArrayAdapter<String> roomAdapterSpinner = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, roomLabels);
        spinnerFilterRoom.setAdapter(roomAdapterSpinner);

        int idx = availableRooms.indexOf(selectedRevRoom);
        if (idx < 0) {
            idx = 0;
            selectedRevRoom = "";
        }
        spinnerFilterRoom.setSelection(idx);
        isUpdatingRoomSpinner = false;
    }

    private void setupListeners() {
        bottomNavOwner.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });

        // Tab 1 listeners
        btnAddRoomHeader.setOnClickListener(v -> {
            Intent intent = new Intent(OwnerMainActivity.this, RoomFormActivity.class);
            startActivity(intent);
        });

        etSearchRoom.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentSearchQuery = s != null ? s.toString().trim() : "";
                btnClearSearch.setVisibility(currentSearchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                applyRoomFilter();
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });

        btnClearSearch.setOnClickListener(v -> {
            etSearchRoom.setText("");
            etSearchRoom.clearFocus();
        });

        chipGroupFilter.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == View.NO_ID) {
                chipAll.setChecked(true);
                currentRoomFilterId = R.id.chipAll;
            } else {
                currentRoomFilterId = checkedId;
            }
            applyRoomFilter();
        });

        // Tab 2 listeners
        spRevFilterMonth.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedRevMonth = position; // 0 = All, 1..12 = Month 1..12
                applyRevenueFilter();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        spRevFilterYear.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (isUpdatingYearSpinner) return;
                if (position >= 0 && position < availableYears.size()) {
                    selectedRevYear = availableYears.get(position);
                    applyRevenueFilter();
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
                    selectedRevRoom = availableRooms.get(position);
                    applyRevenueFilter();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        chipGroupRevFilter.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == View.NO_ID) {
                chipRevAll.setChecked(true);
                currentRevFilterId = R.id.chipRevAll;
            } else {
                currentRevFilterId = checkedId;
            }
            applyRevenueFilter();
        });

        // Tab 3 listeners
        if (btnMarkAllRead != null) {
            btnMarkAllRead.setOnClickListener(v -> markAllNotificationsAsRead());
        }

        // Tab 4 listeners
        if (btnSaveAccountInfo != null) {
            btnSaveAccountInfo.setOnClickListener(v -> saveAccountInfoFromTab());
        }
        if (btnChangePasswordOwner != null) {
            btnChangePasswordOwner.setOnClickListener(v -> handleOwnerChangePassword());
        }
        btnSaveVietQrTab.setOnClickListener(v -> saveVietQrConfigFromTab());

        btnLogoutOwner.setOnClickListener(v -> {
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).stopListeningNotifications();
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).stopRealtimeSync();
            sessionManager.logout();
            Intent intent = new Intent(OwnerMainActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private void selectTab(int itemId) {
        int validTab = (itemId == R.id.nav_revenue || itemId == R.id.nav_notifications
                || itemId == R.id.nav_incidents || itemId == R.id.nav_account)
                ? itemId : R.id.nav_rooms;
        if (bottomNavOwner.getSelectedItemId() != validTab) {
            bottomNavOwner.setSelectedItemId(validTab);
        }
        showTab(validTab);
    }

    private void showTab(int itemId) {
        layoutTabRooms.setVisibility(itemId == R.id.nav_rooms ? View.VISIBLE : View.GONE);
        layoutTabRevenue.setVisibility(itemId == R.id.nav_revenue ? View.VISIBLE : View.GONE);
        layoutTabNotifications.setVisibility(itemId == R.id.nav_notifications ? View.VISIBLE : View.GONE);
        layoutTabIncidents.setVisibility(itemId == R.id.nav_incidents ? View.VISIBLE : View.GONE);
        layoutTabAccount.setVisibility(itemId == R.id.nav_account ? View.VISIBLE : View.GONE);
        if (itemId == R.id.nav_notifications) {
            loadNotificationsData();
        } else if (itemId == R.id.nav_incidents) {
            loadIncidentsData();
        }
    }

    private void loadNotificationsData() {
        long ownerId = sessionManager.getUserId();
        if (ownerId <= 0) {
            User firstOwner = db.userDao().getFirstOwner();
            if (firstOwner != null) {
                ownerId = firstOwner.getId();
            }
        }
        if (ownerId <= 0) return;

        final long currentOwnerId = ownerId;
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            List<AppNotification> notifs = db.notificationDao().getNotificationsForOwner(currentOwnerId);
            int unreadCount = db.notificationDao().getUnreadCountForOwner(currentOwnerId);

            runOnUiThread(() -> {
                allNotifications.clear();
                if (notifs != null) {
                    allNotifications.addAll(notifs);
                }
                notificationAdapter.setData(allNotifications);
                OwnerBottomNavHelper.updateNotificationBadge(OwnerMainActivity.this, unreadCount);

                if (allNotifications.isEmpty()) {
                    tvEmptyNotifications.setVisibility(View.VISIBLE);
                    rvNotifications.setVisibility(View.GONE);
                } else {
                    tvEmptyNotifications.setVisibility(View.GONE);
                    rvNotifications.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    private void onNotificationClicked(AppNotification notification) {
        if (notification == null) return;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            notification.setRead(true);
            db.notificationDao().insertOrUpdate(notification);

            // Sync with Firestore
            java.util.Map<String, Object> updates = new java.util.HashMap<>();
            updates.put("isRead", true);
            updates.put("read", true);
            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("notifications")
                    .document(String.valueOf(notification.getId()))
                    .update(updates);

            runOnUiThread(() -> {
                loadNotificationsData();
                if (notification.getRoomId() > 0) {
                    Intent intent = new Intent(OwnerMainActivity.this, RoomDetailContractActivity.class);
                    intent.putExtra(RoomDetailContractActivity.EXTRA_ROOM_ID, notification.getRoomId());
                    startActivity(intent);
                }
            });
        });
    }

    private void markAllNotificationsAsRead() {
        long ownerId = sessionManager.getUserId();
        if (ownerId <= 0) return;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            db.notificationDao().markAllAsReadForOwner(ownerId);

            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("notifications")
                    .whereEqualTo("targetUserId", ownerId)
                    .whereEqualTo("isRead", false)
                    .get()
                    .addOnSuccessListener(snap -> {
                        if (snap != null && !snap.isEmpty()) {
                            for (com.google.firebase.firestore.DocumentSnapshot doc : snap.getDocuments()) {
                                doc.getReference().update("isRead", true);
                            }
                        }
                    });

            runOnUiThread(() -> {
                loadNotificationsData();
                Toast.makeText(OwnerMainActivity.this, "Đã đánh dấu tất cả thông báo là đã đọc", Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void loadOwnerAndRoomData() {
        long ownerId = sessionManager.getUserId();
        if (ownerId <= 0) return;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User owner = db.userDao().getUserById(ownerId);
            List<Room> rooms = db.roomDao().getRoomsByOwner(ownerId);

            // Build map of tenant names & occupant counts
            Map<Long, String> tenantNameMap = new HashMap<>();
            Map<Long, Integer> occupantCountMap = new HashMap<>();
            Map<Long, Contract> contractMap = new HashMap<>();
            List<Contract> activeContracts = db.contractDao().getActiveContractsByOwner(ownerId);
            if (activeContracts != null) {
                for (Contract c : activeContracts) {
                    contractMap.put(c.getRoomId(), c);
                }
            }

            if (rooms != null) {
                for (Room r : rooms) {
                    List<User> roomTenants = db.userDao().getTenantsByRoom(r.getId());
                    StringBuilder namesSb = new StringBuilder();
                    int count = 0;
                    if (roomTenants != null && !roomTenants.isEmpty()) {
                        for (User t : roomTenants) {
                            count++;
                            if (!TextUtils.isEmpty(t.getFullName())) {
                                if (namesSb.length() > 0) namesSb.append(", ");
                                namesSb.append(t.getFullName());
                            }
                        }
                    } else {
                        Contract c = contractMap.get(r.getId());
                        if (c != null) {
                            User repTenant = db.userDao().getUserById(c.getTenantId());
                            if (repTenant != null && !TextUtils.isEmpty(repTenant.getFullName())) {
                                count = 1;
                                namesSb.append(repTenant.getFullName());
                            }
                        }
                    }
                    occupantCountMap.put(r.getId(), count);
                    if (namesSb.length() > 0) {
                        tenantNameMap.put(r.getId(), namesSb + " (" + count + " người)");
                    }
                }
            }

            // Pending tenant requests
            Map<Long, User> pendingTenantMap = new HashMap<>();
            List<User> pendingTenants = db.userDao().getPendingTenants();
            if (pendingTenants != null) {
                for (User pt : pendingTenants) {
                    if (pt.getPendingRoomId() != null) {
                        pendingTenantMap.put(pt.getPendingRoomId(), pt);
                    }
                }
            }

            List<RoomAdapter.RoomItem> items = new ArrayList<>();
            int vacantCount = 0;
            int occupiedCount = 0;
            int debtCount = 0;

            if (rooms != null) {
                for (Room r : rooms) {
                    boolean isOccupied = "DANG_THUE".equals(r.getStatus());
                    boolean hasDebt = false;
                    if (isOccupied) {
                        Contract activeContract = db.contractDao().getActiveContractByRoom(r.getId());
                        List<Invoice> roomInvoices = db.invoiceDao().getInvoicesByRoom(r.getId());
                        if (roomInvoices != null) {
                            for (Invoice inv : roomInvoices) {
                                boolean belongsToCurrentTerm =
                                        (activeContract != null && inv.getContractId() == activeContract.getId())
                                                || (inv.getContractId() == 0 && (activeContract == null || inv.getCreatedAt() >= activeContract.getStartDate()));
                                if (belongsToCurrentTerm && !inv.isPaid()) {
                                    hasDebt = true;
                                    break;
                                }
                            }
                        }
                    }

                    if (hasDebt) {
                        debtCount++;
                    }
                    if (isOccupied) {
                        occupiedCount++;
                    } else {
                        vacantCount++;
                    }
                    String tenantName = tenantNameMap.get(r.getId());
                    int maxT = r.getMaxTenants() > 0 ? r.getMaxTenants() : 4;
                    Integer countObj = occupantCountMap.get(r.getId());
                    int count = countObj != null ? countObj : 0;
                    User pendingTenant = (!isOccupied || count < maxT)
                            ? pendingTenantMap.get(r.getId()) : null;
                    items.add(new RoomAdapter.RoomItem(r, tenantName, hasDebt, pendingTenant));
                }
            }

            // Load owner invoices for Tab 2 & merge current + historical room names
            List<Invoice> invoices = db.invoiceDao().getInvoicesByOwner(ownerId);
            Map<Long, String> revRoomMap = new HashMap<>();
            List<String> mergedRoomOptions = RevenueFilterHelper.buildMergedRoomOptions(rooms, invoices, revRoomMap);

            final int finalTotal = rooms != null ? rooms.size() : 0;
            final int finalVacant = vacantCount;
            final int finalOccupied = occupiedCount;
            final int finalDebt = debtCount;

            runOnUiThread(() -> {
                currentOwner = owner;
                if (owner != null) {
                    if (!TextUtils.isEmpty(owner.getFullName())) {
                        tvOwnerName.setText("Xin chào, " + owner.getFullName());
                        etAccountFullName.setText(owner.getFullName());
                    }
                    if (!TextUtils.isEmpty(owner.getPhone())) {
                        etAccountPhone.setText(owner.getPhone());
                    }
                    if (!TextUtils.isEmpty(owner.getBoardingHouseName())) {
                        tvBoardingHouseName.setText("Khu trọ: " + owner.getBoardingHouseName());
                    } else {
                        tvBoardingHouseName.setText("Khu trọ: Chưa cấu hình");
                    }

                    if (!vietQrFormPopulated) {
                        populateAccountVietQrForm(owner);
                        vietQrFormPopulated = true;
                    }
                }

                // Tab 1 updates
                tvTotalRoomsCount.setText(String.valueOf(finalTotal));
                tvVacantRoomsCount.setText(String.valueOf(finalVacant));
                tvOccupiedRoomsCount.setText(String.valueOf(finalOccupied));
                tvDebtRoomsCount.setText(String.valueOf(finalDebt));

                chipAll.setText("Tất cả (" + finalTotal + ")");
                chipVacant.setText("Phòng trống (" + finalVacant + ")");
                chipOccupied.setText("Đang thuê (" + finalOccupied + ")");
                chipDebt.setText("Còn nợ tiền (" + finalDebt + ")");

                allRoomItems.clear();
                allRoomItems.addAll(items);
                applyRoomFilter();

                // Tab 2 updates
                roomNumberMap.clear();
                roomNumberMap.putAll(revRoomMap);
                allInvoices.clear();
                if (invoices != null) {
                    allInvoices.addAll(invoices);
                }
                updateYearSpinner(allInvoices);
                updateRoomSpinner(mergedRoomOptions);
                applyRevenueFilter();

                // Notifications tab & badge update
                loadNotificationsData();
            });
        });
    }

    private void populateAccountVietQrForm(User owner) {
        if (owner == null) return;
        if (!TextUtils.isEmpty(owner.getBoardingHouseName())) {
            etAccountBoardingHouse.setText(owner.getBoardingHouseName());
        }
        if (!TextUtils.isEmpty(owner.getFullName())) {
            etAccountFullName.setText(owner.getFullName());
        }
        if (!TextUtils.isEmpty(owner.getPhone())) {
            etAccountPhone.setText(owner.getPhone());
        }
        if (!TextUtils.isEmpty(owner.getBankAccountNo())) {
            etAccountBankNo.setText(owner.getBankAccountNo());
        }
        if (!TextUtils.isEmpty(owner.getBankAccountName())) {
            etAccountBankName.setText(owner.getBankAccountName());
        }
        if (!TextUtils.isEmpty(owner.getBankBin())) {
            for (int i = 0; i < bankList.size(); i++) {
                if (bankList.get(i).bin.equals(owner.getBankBin())) {
                    spAccountBank.setSelection(i);
                    break;
                }
            }
        }
    }

    private void applyRoomFilter() {
        List<RoomAdapter.RoomItem> filtered = new ArrayList<>();
        String q = currentSearchQuery.toLowerCase(Locale.getDefault());

        for (RoomAdapter.RoomItem item : allRoomItems) {
            boolean matchesStatus;
            if (currentRoomFilterId == R.id.chipVacant) {
                matchesStatus = !"DANG_THUE".equals(item.room.getStatus());
            } else if (currentRoomFilterId == R.id.chipOccupied) {
                matchesStatus = "DANG_THUE".equals(item.room.getStatus());
            } else if (currentRoomFilterId == R.id.chipDebt) {
                matchesStatus = item.hasDebt;
            } else {
                matchesStatus = true;
            }

            if (!matchesStatus) continue;

            if (!q.isEmpty()) {
                String roomNum = item.room.getRoomNumber() != null
                        ? item.room.getRoomNumber().toLowerCase(Locale.getDefault()) : "";
                String roomFull = ("phòng " + roomNum).toLowerCase(Locale.getDefault());
                String tenantName = item.tenantName != null
                        ? item.tenantName.toLowerCase(Locale.getDefault()) : "";
                String pendingName = (item.pendingTenant != null && item.pendingTenant.getFullName() != null)
                        ? item.pendingTenant.getFullName().toLowerCase(Locale.getDefault()) : "";

                if (!roomNum.contains(q) && !roomFull.contains(q)
                        && !tenantName.contains(q) && !pendingName.contains(q)) {
                    continue;
                }
            }

            filtered.add(item);
        }

        roomAdapter.setData(filtered);
        if (filtered.isEmpty()) {
            tvEmptyRooms.setVisibility(View.VISIBLE);
            rvRooms.setVisibility(View.GONE);
        } else {
            tvEmptyRooms.setVisibility(View.GONE);
            rvRooms.setVisibility(View.VISIBLE);
        }
    }

    private void applyRevenueFilter() {
        List<Invoice> periodInvoices = new ArrayList<>();
        double paidSum = 0.0;
        double debtSum = 0.0;
        int paidCount = 0;
        int unpaidCount = 0;

        for (Invoice inv : allInvoices) {
            if (selectedRevMonth > 0 && inv.getMonth() != selectedRevMonth) {
                continue;
            }
            if (selectedRevYear > 0 && inv.getYear() != selectedRevYear) {
                continue;
            }
            if (!RevenueFilterHelper.matchesRoom(inv, selectedRevRoom, roomNumberMap)) {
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

        tvRevTotalExpected.setText(df.format(expectedSum) + " đ");
        tvRevTotalPaid.setText(df.format(paidSum) + " đ");
        tvRevTotalDebt.setText(df.format(debtSum) + " đ");
        tvRevRecoveryRate.setText(String.format(Locale.getDefault(), "%.1f%%", recoveryPct));

        chipRevAll.setText("Tất cả (" + periodInvoices.size() + ")");
        chipRevPaid.setText("Đã thu (" + paidCount + ")");
        chipRevUnpaid.setText("Chưa thu (" + unpaidCount + ")");

        List<Invoice> displayedInvoices = new ArrayList<>();
        for (Invoice inv : periodInvoices) {
            if (currentRevFilterId == R.id.chipRevPaid) {
                if (inv.isPaid()) displayedInvoices.add(inv);
            } else if (currentRevFilterId == R.id.chipRevUnpaid) {
                if (!inv.isPaid()) displayedInvoices.add(inv);
            } else {
                displayedInvoices.add(inv);
            }
        }

        invoiceHistoryAdapter.setData(displayedInvoices, roomNumberMap);
        tvRevHistoryCount.setText(String.format(Locale.getDefault(), "(%d hóa đơn)", displayedInvoices.size()));

        if (displayedInvoices.isEmpty()) {
            tvEmptyRevHistory.setVisibility(View.VISIBLE);
            rvRevInvoices.setVisibility(View.GONE);
        } else {
            tvEmptyRevHistory.setVisibility(View.GONE);
            rvRevInvoices.setVisibility(View.VISIBLE);
        }
    }

    private void saveAccountInfoFromTab() {
        String bName = etAccountBoardingHouse.getText() != null ? etAccountBoardingHouse.getText().toString().trim() : "";
        String fName = etAccountFullName.getText() != null ? etAccountFullName.getText().toString().trim() : "";
        String phone = etAccountPhone.getText() != null ? etAccountPhone.getText().toString().trim() : "";

        if (TextUtils.isEmpty(bName)) {
            etAccountBoardingHouse.setError("Vui lòng nhập tên khu trọ");
            etAccountBoardingHouse.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(fName)) {
            etAccountFullName.setError("Vui lòng nhập họ và tên");
            etAccountFullName.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(phone)) {
            etAccountPhone.setError("Vui lòng nhập số điện thoại");
            etAccountPhone.requestFocus();
            return;
        }

        long ownerId = sessionManager.getUserId();

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User targetOwner = currentOwner != null ? currentOwner : db.userDao().getUserById(ownerId);
            if (targetOwner == null) {
                runOnUiThread(() -> Toast.makeText(OwnerMainActivity.this,
                        "Không tìm thấy thông tin tài khoản chủ trọ!", Toast.LENGTH_SHORT).show());
                return;
            }

            if (!phone.equalsIgnoreCase(targetOwner.getPhone())) {
                User existing = db.userDao().getUserByPhone(phone);
                if (existing != null && existing.getId() != targetOwner.getId()) {
                    runOnUiThread(() -> {
                        etAccountPhone.setError("Số điện thoại này đã được sử dụng bởi tài khoản khác!");
                        etAccountPhone.requestFocus();
                    });
                    return;
                }
            }

            targetOwner.setBoardingHouseName(bName);
            targetOwner.setFullName(fName);
            targetOwner.setPhone(phone);

            db.userDao().update(targetOwner);
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncUser(targetOwner);

            sessionManager.updateUserInfo(fName, phone);

            runOnUiThread(() -> {
                currentOwner = targetOwner;
                tvOwnerName.setText("Xin chào, " + fName);
                tvBoardingHouseName.setText("Khu trọ: " + bName);
                Toast.makeText(OwnerMainActivity.this,
                        "Đã cập nhật thông tin chủ trọ & khu trọ",
                        Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void saveVietQrConfigFromTab() {
        String accNo = etAccountBankNo.getText() != null ? etAccountBankNo.getText().toString().trim() : "";
        String accName = etAccountBankName.getText() != null ? etAccountBankName.getText().toString().trim() : "";
        String bName = etAccountBoardingHouse.getText() != null ? etAccountBoardingHouse.getText().toString().trim() : "";

        if (TextUtils.isEmpty(accNo)) {
            etAccountBankNo.setError("Vui lòng nhập số tài khoản ngân hàng");
            etAccountBankNo.requestFocus();
            return;
        }
        if (TextUtils.isEmpty(accName)) {
            etAccountBankName.setError("Vui lòng nhập tên chủ tài khoản");
            etAccountBankName.requestFocus();
            return;
        }

        BankItem selectedBank = (BankItem) spAccountBank.getSelectedItem();
        String bankBin = selectedBank != null ? selectedBank.bin : "970422";
        long ownerId = sessionManager.getUserId();

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User targetOwner = currentOwner != null ? currentOwner : db.userDao().getUserById(ownerId);
            if (targetOwner == null) {
                runOnUiThread(() -> Toast.makeText(OwnerMainActivity.this,
                        "Không tìm thấy thông tin tài khoản chủ trọ!", Toast.LENGTH_SHORT).show());
                return;
            }

            if (!TextUtils.isEmpty(bName)) {
                targetOwner.setBoardingHouseName(bName);
            }
            targetOwner.setBankBin(bankBin);
            targetOwner.setBankAccountNo(accNo);
            targetOwner.setBankAccountName(accName.toUpperCase(Locale.US));

            db.userDao().update(targetOwner);
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncUser(targetOwner);

            runOnUiThread(() -> {
                currentOwner = targetOwner;
                etAccountBankName.setText(targetOwner.getBankAccountName());
                if (!TextUtils.isEmpty(targetOwner.getBoardingHouseName())) {
                    tvBoardingHouseName.setText("Khu trọ: " + targetOwner.getBoardingHouseName());
                }
                Toast.makeText(OwnerMainActivity.this,
                        "Đã lưu cấu hình VietQR thành công!",
                        Toast.LENGTH_SHORT).show();
            });
        });
    }

    private static class BankItem {
        final String name;
        final String bin;

        BankItem(String name, String bin) {
            this.name = name;
            this.bin = bin;
        }

        @NonNull
        @Override
        public String toString() {
            return name + " (" + bin + ")";
        }
    }

    @Override
    public void onInvoiceClick(Invoice invoice) {
        Intent intent = new Intent(this, InvoiceDetailActivity.class);
        intent.putExtra(InvoiceDetailActivity.EXTRA_INVOICE_ID, invoice.getId());
        startActivity(intent);
    }

    @Override
    public void onRoomClick(Room room) {
        Intent intent = new Intent(this, RoomDetailContractActivity.class);
        intent.putExtra(RoomDetailContractActivity.EXTRA_ROOM_ID, room.getId());
        startActivity(intent);
    }

    @Override
    public void onDebtClick(Room room) {
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            Contract activeContract = db.contractDao().getActiveContractByRoom(room.getId());
            List<Invoice> roomInvoices = db.invoiceDao().getInvoicesByRoom(room.getId());
            Invoice targetUnpaid = null;
            if (roomInvoices != null) {
                for (Invoice inv : roomInvoices) {
                    boolean belongsToCurrentTerm =
                            (activeContract != null && inv.getContractId() == activeContract.getId())
                                    || (inv.getContractId() == 0 && (activeContract == null || inv.getCreatedAt() >= activeContract.getStartDate()));
                    if (belongsToCurrentTerm && !inv.isPaid()) {
                        targetUnpaid = inv;
                        break;
                    }
                }
            }
            if (targetUnpaid == null) {
                targetUnpaid = db.invoiceDao().getLatestInvoiceByRoom(room.getId());
            }
            final Invoice invoiceToOpen = targetUnpaid;
            if (invoiceToOpen != null) {
                runOnUiThread(() -> {
                    Intent intent = new Intent(this, InvoiceDetailActivity.class);
                    intent.putExtra(InvoiceDetailActivity.EXTRA_INVOICE_ID, invoiceToOpen.getId());
                    startActivity(intent);
                });
            } else {
                runOnUiThread(() ->
                        Toast.makeText(this, "Không tìm thấy hóa đơn nợ cho phòng này!", Toast.LENGTH_SHORT).show());
            }
        });
    }

    @Override
    public void onApproveJoinClick(Room room, User pendingTenant) {
        if (room == null || pendingTenant == null) return;
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            Room freshRoom = db.roomDao().getRoomById(room.getId());
            User freshTenant = db.userDao().getUserById(pendingTenant.getId());
            if (freshRoom == null || freshTenant == null) {
                runOnUiThread(() -> Toast.makeText(this, "Không tìm thấy thông tin phòng hoặc khách thuê!", Toast.LENGTH_SHORT).show());
                return;
            }
            if (freshTenant.getPendingRoomId() == null || freshTenant.getPendingRoomId() != freshRoom.getId()) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "Khách thuê đã hủy yêu cầu nhận phòng!", Toast.LENGTH_SHORT).show();
                    loadOwnerAndRoomData();
                });
                return;
            }

            List<User> currentTenants = db.userDao().getTenantsByRoom(freshRoom.getId());
            int currentCount = currentTenants != null ? currentTenants.size() : 0;
            int maxTenants = freshRoom.getMaxTenants() > 0 ? freshRoom.getMaxTenants() : 4;
            if (currentCount >= maxTenants) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "Phòng này đã đủ số người tối đa (" + maxTenants + " người)!", Toast.LENGTH_SHORT).show();
                    loadOwnerAndRoomData();
                });
                return;
            }

            boolean wasOccupied = "DANG_THUE".equalsIgnoreCase(freshRoom.getStatus()) || currentCount > 0;

            freshTenant.setRoomId(freshRoom.getId());
            freshTenant.setPendingRoomId(null);
            freshTenant.setJoinedAt(System.currentTimeMillis());
            db.userDao().update(freshTenant);
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncUser(freshTenant);

            freshRoom.setStatus("DANG_THUE");
            int newCount = currentCount + 1;
            if (newCount >= maxTenants) {
                String cleanNum = freshRoom.getRoomNumber() != null ? freshRoom.getRoomNumber().replaceAll("[^a-zA-Z0-9]", "") : "";
                String newToken = "JOIN" + cleanNum + "_" + (1000 + new Random().nextInt(9000));
                freshRoom.setQrJoinToken(newToken);
            }
            db.roomDao().update(freshRoom);
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncRoom(freshRoom);

            Contract existingActive = db.contractDao().getActiveContractByRoom(freshRoom.getId());
            long ownerId = freshRoom.getOwnerId() > 0 ? freshRoom.getOwnerId() : sessionManager.getUserId();
            if (existingActive == null) {
                long now = System.currentTimeMillis();
                long sixMonthsLater = now + (180L * 24 * 60 * 60 * 1000);
                Contract newContract = new Contract(
                        ownerId,
                        freshRoom.getId(),
                        freshTenant.getId(),
                        now,
                        sixMonthsLater,
                        freshRoom.getBasePrice(),
                        true
                );
                newContract.setId(System.currentTimeMillis());
                db.contractDao().insert(newContract);
                FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncContract(newContract);
            } else if (existingActive.getOwnerId() <= 0) {
                existingActive.setOwnerId(ownerId);
                db.contractDao().update(existingActive);
                FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncContract(existingActive);
            }

            String title = wasOccupied ? "Yêu cầu ở ghép được duyệt" : "Yêu cầu thuê phòng được duyệt";
            String message = wasOccupied
                    ? "Chủ trọ đã duyệt bạn ở ghép Phòng " + freshRoom.getRoomNumber() + ". Chào mừng bạn đến khu trọ!"
                    : "Chủ trọ đã duyệt bạn vào Phòng " + freshRoom.getRoomNumber() + ". Chào mừng bạn đến khu trọ!";
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).sendNotificationToTenant(
                    freshTenant.getId(),
                    freshRoom.getId(),
                    title,
                    message,
                    "JOIN_APPROVED"
            );

            String tenantDisplay = !TextUtils.isEmpty(freshTenant.getFullName()) ? freshTenant.getFullName() : "khách thuê";
            runOnUiThread(() -> {
                Toast.makeText(this, "Đã duyệt " + tenantDisplay + " vào Phòng " + freshRoom.getRoomNumber() + "!", Toast.LENGTH_SHORT).show();
                loadOwnerAndRoomData();
            });
        });
    }

    @Override
    public void onRejectJoinClick(Room room, User pendingTenant) {
        if (room == null || pendingTenant == null) return;
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User freshTenant = db.userDao().getUserById(pendingTenant.getId());
            if (freshTenant == null) {
                runOnUiThread(this::loadOwnerAndRoomData);
                return;
            }

            freshTenant.setPendingRoomId(null);
            db.userDao().update(freshTenant);
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncUser(freshTenant);

            String title = "Yêu cầu vào Phòng " + room.getRoomNumber() + " bị từ chối";
            String message = "Chủ trọ đã từ chối yêu cầu vào Phòng " + room.getRoomNumber() + ". Vui lòng liên hệ chủ trọ hoặc chọn phòng khác!";
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).sendNotificationToTenant(
                    freshTenant.getId(),
                    room.getId(),
                    title,
                    message,
                    "JOIN_REJECTED"
            );

            String tenantDisplay = !TextUtils.isEmpty(freshTenant.getFullName()) ? freshTenant.getFullName() : "khách thuê";
            runOnUiThread(() -> {
                Toast.makeText(this, "Đã từ chối yêu cầu của " + tenantDisplay, Toast.LENGTH_SHORT).show();
                loadOwnerAndRoomData();
            });
        });
    }

    private void schedulePeriodicContractReminder() {
        PeriodicWorkRequest periodicRequest = new PeriodicWorkRequest.Builder(
                ContractReminderWorker.class,
                24,
                TimeUnit.HOURS
        ).build();

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "ContractReminderWork",
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest
        );
    }

    private void handleOwnerChangePassword() {
        if (etOwnerOldPassword == null || etOwnerNewPassword == null || etOwnerConfirmPassword == null) return;
        String oldPass = etOwnerOldPassword.getText() != null ? etOwnerOldPassword.getText().toString().trim() : "";
        String newPass = etOwnerNewPassword.getText() != null ? etOwnerNewPassword.getText().toString().trim() : "";
        String confirmPass = etOwnerConfirmPassword.getText() != null ? etOwnerConfirmPassword.getText().toString().trim() : "";

        long ownerId = sessionManager.getUserId();
        if (ownerId <= 0) return;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User currentOwner = db.userDao().getUserById(ownerId);
            if (currentOwner == null) {
                currentOwner = db.userDao().getFirstOwner();
            }

            if (currentOwner == null) return;

            final User finalOwner = currentOwner;
            runOnUiThread(() -> {
                if (TextUtils.isEmpty(oldPass)) {
                    etOwnerOldPassword.setError("Vui lòng nhập mật khẩu cũ");
                    etOwnerOldPassword.requestFocus();
                    return;
                }

                if (!oldPass.equals(finalOwner.getPassword())) {
                    etOwnerOldPassword.setError("Mật khẩu cũ không chính xác");
                    etOwnerOldPassword.requestFocus();
                    return;
                }

                if (TextUtils.isEmpty(newPass) || newPass.length() < 4) {
                    etOwnerNewPassword.setError("Mật khẩu mới tối thiểu 4 ký tự");
                    etOwnerNewPassword.requestFocus();
                    return;
                }

                if (newPass.equals(oldPass)) {
                    etOwnerNewPassword.setError("Mật khẩu mới không được trùng với mật khẩu cũ");
                    etOwnerNewPassword.requestFocus();
                    return;
                }

                if (!newPass.equals(confirmPass)) {
                    etOwnerConfirmPassword.setError("Mật khẩu xác nhận không khớp");
                    etOwnerConfirmPassword.requestFocus();
                    return;
                }

                if (btnChangePasswordOwner != null) btnChangePasswordOwner.setEnabled(false);

                AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                    finalOwner.setPreviousPassword(oldPass);
                    finalOwner.setPassword(newPass);
                    db.userDao().update(finalOwner);
                    FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncUser(finalOwner);

                    runOnUiThread(() -> {
                        if (btnChangePasswordOwner != null) btnChangePasswordOwner.setEnabled(true);
                        etOwnerOldPassword.setText("");
                        etOwnerNewPassword.setText("");
                        etOwnerConfirmPassword.setText("");
                        Toast.makeText(OwnerMainActivity.this, "Đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show();
                    });
                });
            });
        });
    }

    private void loadIncidentsData() {
        long ownerId = sessionManager.getUserId();
        if (ownerId <= 0) {
            User firstOwner = db.userDao().getFirstOwner();
            if (firstOwner != null) {
                ownerId = firstOwner.getId();
            }
        }
        if (ownerId <= 0) return;

        final long currentOwnerId = ownerId;
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            List<IncidentReport> reports = db.incidentReportDao().getReportsByOwner(currentOwnerId);
            int pendingCount = db.incidentReportDao().getPendingCountByOwner(currentOwnerId);

            runOnUiThread(() -> {
                allIncidents.clear();
                if (reports != null) {
                    allIncidents.addAll(reports);
                }
                if (incidentReportAdapter != null) {
                    incidentReportAdapter.setData(allIncidents);
                }
                OwnerBottomNavHelper.updateIncidentBadge(OwnerMainActivity.this, pendingCount);

                if (tvEmptyOwnerIncidents != null && rvOwnerIncidents != null) {
                    if (allIncidents.isEmpty()) {
                        tvEmptyOwnerIncidents.setVisibility(View.VISIBLE);
                        rvOwnerIncidents.setVisibility(View.GONE);
                    } else {
                        tvEmptyOwnerIncidents.setVisibility(View.GONE);
                        rvOwnerIncidents.setVisibility(View.VISIBLE);
                    }
                }
            });
        });
    }

    private void showIncidentDetailDialog(IncidentReport report) {
        if (report == null) return;
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_incident_detail, null);

        TextView tvTitle = dialogView.findViewById(R.id.tvDialogIncidentTitle);
        TextView tvStatus = dialogView.findViewById(R.id.tvDialogIncidentStatus);
        TextView tvTenant = dialogView.findViewById(R.id.tvDialogIncidentTenant);
        TextView tvDates = dialogView.findViewById(R.id.tvDialogIncidentDates);
        ImageView ivImage = dialogView.findViewById(R.id.ivDialogIncidentImage);
        TextView tvDescription = dialogView.findViewById(R.id.tvDialogIncidentDescription);
        MaterialButton btnMarkReceived = dialogView.findViewById(R.id.btnDialogMarkReceived);
        MaterialButton btnMarkResolved = dialogView.findViewById(R.id.btnDialogMarkResolved);
        MaterialButton btnClose = dialogView.findViewById(R.id.btnDialogCloseIncident);

        String roomLabel = !TextUtils.isEmpty(report.getRoomNumber())
                ? "Phòng " + report.getRoomNumber()
                : "Phòng #" + report.getRoomId();
        tvTitle.setText(roomLabel);

        String status = report.getStatus();
        if (IncidentReport.STATUS_RESOLVED.equals(status)) {
            tvStatus.setText("ĐÃ XỬ LÝ");
            tvStatus.setBackgroundResource(R.drawable.bg_badge_paid);
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.black));
        } else if (IncidentReport.STATUS_RECEIVED.equals(status)) {
            tvStatus.setText("ĐÃ TIẾP NHẬN");
            tvStatus.setBackgroundResource(R.drawable.bg_badge_received);
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.blue_primary));
        } else {
            tvStatus.setText("CHỜ TIẾP NHẬN");
            tvStatus.setBackgroundResource(R.drawable.bg_badge_debt);
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.red_danger));
        }

        String tenantName = !TextUtils.isEmpty(report.getTenantName()) ? report.getTenantName() : "Khách thuê";
        tvTenant.setText("Người báo: " + tenantName);
        tvDates.setText("Ngày xảy ra: " + (!TextUtils.isEmpty(report.getIncidentDate()) ? report.getIncidentDate() : "-")
                + "\nNgày báo cáo: " + (!TextUtils.isEmpty(report.getReportDate()) ? report.getReportDate() : "-"));
        tvDescription.setText(!TextUtils.isEmpty(report.getDescription()) ? report.getDescription() : "");

        Bitmap bmp = ImageBase64Helper.base64ToBitmap(report.getImageData());
        if (bmp != null) {
            ivImage.setVisibility(View.VISIBLE);
            ivImage.setImageBitmap(bmp);
        } else {
            ivImage.setVisibility(View.GONE);
        }

        btnMarkReceived.setVisibility(IncidentReport.STATUS_PENDING.equals(status) ? View.VISIBLE : View.GONE);
        btnMarkResolved.setVisibility(!IncidentReport.STATUS_RESOLVED.equals(status) ? View.VISIBLE : View.GONE);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        String roomNo = !TextUtils.isEmpty(report.getRoomNumber()) ? report.getRoomNumber() : String.valueOf(report.getRoomId());
        String desc = !TextUtils.isEmpty(report.getDescription()) ? report.getDescription() : "";

        btnMarkReceived.setOnClickListener(v -> updateIncidentStatusAndNotify(
                report,
                IncidentReport.STATUS_RECEIVED,
                "Chủ trọ đã nhận báo cáo sự cố",
                "Phòng " + roomNo + ": Chủ trọ đã tiếp nhận sự cố '" + desc + "' và đang sắp xếp xử lý.",
                "INCIDENT_RECEIVED",
                dialog
        ));

        btnMarkResolved.setOnClickListener(v -> updateIncidentStatusAndNotify(
                report,
                IncidentReport.STATUS_RESOLVED,
                "Sự cố đã được xử lý",
                "Phòng " + roomNo + ": Sự cố '" + desc + "' đã được chủ trọ xác nhận xử lý hoàn tất.",
                "INCIDENT_RESOLVED",
                dialog
        ));

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void updateIncidentStatusAndNotify(IncidentReport report,
                                               String newStatus,
                                               String notifTitle,
                                               String notifMessage,
                                               String notifType,
                                               AlertDialog dialog) {
        long now = System.currentTimeMillis();
        report.setStatus(newStatus);
        report.setUpdatedAt(now);

        AppNotification notif = new AppNotification(
                now + 1,
                report.getTenantId(),
                report.getRoomId(),
                notifTitle,
                notifMessage,
                notifType,
                now,
                false
        );
        notif.setOwnerId(report.getOwnerId());
        notif.setTargetRole("TENANT");

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            db.incidentReportDao().insertOrUpdate(report);
            db.notificationDao().insertOrUpdate(notif);

            FirestoreSyncManager syncManager = FirestoreSyncManager.getInstance(OwnerMainActivity.this);
            syncManager.syncIncidentReport(report);
            syncManager.syncNotification(notif);

            runOnUiThread(() -> {
                if (dialog != null && dialog.isShowing()) {
                    dialog.dismiss();
                }
                loadIncidentsData();
                Toast.makeText(OwnerMainActivity.this,
                        IncidentReport.STATUS_RECEIVED.equals(newStatus)
                                ? "Đã xác nhận tiếp nhận báo cáo"
                                : "Đã xác nhận xử lý hoàn tất sự cố",
                        Toast.LENGTH_SHORT).show();
            });
        });
    }
}
