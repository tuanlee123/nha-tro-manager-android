package com.example.myapplication.ui.tenant;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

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
import com.example.myapplication.ui.owner.IncidentReportAdapter;
import com.example.myapplication.ui.owner.NotificationAdapter;
import com.example.myapplication.utils.ImageBase64Helper;
import com.example.myapplication.utils.SessionManager;
import com.example.myapplication.utils.TenantBottomNavHelper;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class TenantMainActivity extends AppCompatActivity implements InvoiceHistoryAdapter.OnInvoiceClickListener {

    // Header views
    private TextView tvHelloTenant;
    private TextView tvTenantBoardingHouse;

    // Bottom Navigation & Tabs
    private BottomNavigationView bottomNavTenant;
    private NestedScrollView layoutTabRooms;
    private NestedScrollView layoutTabNotifications;
    private NestedScrollView layoutTabReport;
    private NestedScrollView layoutTabAccount;

    // State 1: No room
    private LinearLayout layoutNoRoom;
    private MaterialButton btnScanQrJoinRoom;
    private EditText etManualToken;
    private MaterialButton btnJoinWithManualToken;

    // State 1B: Pending Approval
    private LinearLayout layoutPendingApproval;
    private TextView tvPendingRoomStatus;
    private MaterialButton btnCancelJoinRequest;

    // State 2: Has room
    private LinearLayout layoutHasRoom;

    // Card 1: Room Info
    private TextView tvTenantRoomNumber;
    private TextView tvTenantRoomPrice;
    private TextView tvTenantUtilityRates;
    private TextView tvTenantBikeFee;
    private TextView tvTenantBikeCount;
    private TextView tvTenantJoinDate;
    private MaterialButton btnLeaveRoomTenant;

    // Card 2: Invoices
    private TextView tvNoTenantInvoices;
    private RecyclerView rvTenantInvoices;

    // Tab 2: Notifications
    private MaterialButton btnMarkAllReadTenant;
    private TextView tvEmptyTenantNotifications;
    private RecyclerView rvTenantNotifications;
    private NotificationAdapter notificationAdapter;
    private final List<AppNotification> tenantNotifications = new ArrayList<>();

    // Tab 3: Incident Report
    private TextView tvReportImagePlaceholder;
    private ImageView ivReportImagePreview;
    private MaterialButton btnPickGalleryReport;
    private MaterialButton btnTakePhotoReport;
    private EditText etReportDescription;
    private EditText etReportIncidentDate;
    private EditText etReportDate;
    private MaterialButton btnSubmitIncidentReport;
    private TextView tvEmptyTenantIncidents;
    private RecyclerView rvTenantIncidents;
    private IncidentReportAdapter tenantIncidentAdapter;
    private String selectedIncidentImageBase64 = null;

    // Tab 4: Account & Change Password
    private TextInputEditText etTenantFullName;
    private TextInputEditText etTenantPhone;
    private TextInputEditText etTenantIdCard;
    private MaterialButton btnSaveTenantInfo;

    private TextInputEditText etTenantOldPassword;
    private TextInputEditText etTenantNewPassword;
    private TextInputEditText etTenantConfirmPassword;
    private MaterialButton btnChangePasswordTenant;

    private MaterialButton btnLogoutTenant;

    private AppDatabase db;
    private SessionManager sessionManager;
    private InvoiceHistoryAdapter invoiceAdapter;

    private User currentTenant;
    private Room currentRoom;
    private Contract currentContract;

    private final DecimalFormat df = new DecimalFormat("#,###");
    private final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
    private final SimpleDateFormat sdfDateTime = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());

    private final FirestoreSyncManager.OnSyncChangeListener syncChangeListener = () -> {
        loadTenantData();
        loadNotificationsData();
        loadTenantIncidentsData();
    };

    private final ActivityResultLauncher<ScanOptions> qrScannerLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                if (result.getContents() != null) {
                    String scannedToken = result.getContents().trim();
                    handleJoinWithToken(scannedToken);
                }
            });

    private final ActivityResultLauncher<String> galleryPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    String base64 = ImageBase64Helper.uriToBase64(this, uri);
                    if (base64 != null) {
                        setReportImagePreview(base64);
                    } else {
                        Toast.makeText(this, "Không thể đọc ảnh đã chọn", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    private final ActivityResultLauncher<Void> cameraCaptureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), bitmap -> {
                if (bitmap != null) {
                    String base64 = ImageBase64Helper.bitmapToBase64(bitmap);
                    if (base64 != null) {
                        setReportImagePreview(base64);
                    }
                }
            });

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    cameraCaptureLauncher.launch(null);
                } else {
                    Toast.makeText(this, "Cần quyền Camera để chụp ảnh sự cố", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tenant_main);

        db = AppDatabase.getInstance(this);
        sessionManager = new SessionManager(this);

        initViews();
        setupRecyclerViews();
        setupListeners();
        checkNotificationPermission();
        loadTenantData();
        loadNotificationsData();
        loadAccountData();

        int initialTab = getIntent().getIntExtra(TenantBottomNavHelper.EXTRA_SELECTED_TAB, R.id.nav_rooms);
        selectTab(initialTab);
        if (bottomNavTenant != null && initialTab != 0) {
            bottomNavTenant.setSelectedItemId(initialTab);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.hasExtra(TenantBottomNavHelper.EXTRA_SELECTED_TAB)) {
            int targetTab = intent.getIntExtra(TenantBottomNavHelper.EXTRA_SELECTED_TAB, R.id.nav_rooms);
            if (bottomNavTenant != null) {
                bottomNavTenant.setSelectedItemId(targetTab);
            }
            selectTab(targetTab);
        }
        loadTenantData();
    }

    private void checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                        102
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
        loadTenantData();
        loadNotificationsData();
        loadTenantIncidentsData();
        loadAccountData();
    }

    private void initViews() {
        tvHelloTenant = findViewById(R.id.tvHelloTenant);
        tvTenantBoardingHouse = findViewById(R.id.tvTenantBoardingHouse);

        bottomNavTenant = findViewById(R.id.bottomNavTenant);
        layoutTabRooms = findViewById(R.id.layoutTabRooms);
        layoutTabNotifications = findViewById(R.id.layoutTabNotifications);
        layoutTabReport = findViewById(R.id.layoutTabReport);
        layoutTabAccount = findViewById(R.id.layoutTabAccount);

        layoutNoRoom = findViewById(R.id.layoutNoRoom);
        btnScanQrJoinRoom = findViewById(R.id.btnScanQrJoinRoom);
        etManualToken = findViewById(R.id.etManualToken);
        btnJoinWithManualToken = findViewById(R.id.btnJoinWithManualToken);

        layoutPendingApproval = findViewById(R.id.layoutPendingApproval);
        tvPendingRoomStatus = findViewById(R.id.tvPendingRoomStatus);
        btnCancelJoinRequest = findViewById(R.id.btnCancelJoinRequest);

        layoutHasRoom = findViewById(R.id.layoutHasRoom);
        tvTenantRoomNumber = findViewById(R.id.tvTenantRoomNumber);
        tvTenantRoomPrice = findViewById(R.id.tvTenantRoomPrice);
        tvTenantJoinDate = findViewById(R.id.tvTenantJoinDate);
        tvTenantUtilityRates = findViewById(R.id.tvTenantUtilityRates);
        tvTenantBikeFee = findViewById(R.id.tvTenantBikeFee);
        tvTenantBikeCount = findViewById(R.id.tvTenantBikeCount);
        btnLeaveRoomTenant = findViewById(R.id.btnLeaveRoomTenant);

        tvNoTenantInvoices = findViewById(R.id.tvNoTenantInvoices);
        rvTenantInvoices = findViewById(R.id.rvTenantInvoices);

        // Tab 2 Notifications
        btnMarkAllReadTenant = findViewById(R.id.btnMarkAllReadTenant);
        tvEmptyTenantNotifications = findViewById(R.id.tvEmptyTenantNotifications);
        rvTenantNotifications = findViewById(R.id.rvTenantNotifications);

        // Tab 3 Report
        tvReportImagePlaceholder = findViewById(R.id.tvReportImagePlaceholder);
        ivReportImagePreview = findViewById(R.id.ivReportImagePreview);
        btnPickGalleryReport = findViewById(R.id.btnPickGalleryReport);
        btnTakePhotoReport = findViewById(R.id.btnTakePhotoReport);
        etReportDescription = findViewById(R.id.etReportDescription);
        etReportIncidentDate = findViewById(R.id.etReportIncidentDate);
        etReportDate = findViewById(R.id.etReportDate);
        btnSubmitIncidentReport = findViewById(R.id.btnSubmitIncidentReport);
        tvEmptyTenantIncidents = findViewById(R.id.tvEmptyTenantIncidents);
        rvTenantIncidents = findViewById(R.id.rvTenantIncidents);
        resetIncidentReportForm();

        // Tab 4 Account
        etTenantFullName = findViewById(R.id.etTenantFullName);
        etTenantPhone = findViewById(R.id.etTenantPhone);
        etTenantIdCard = findViewById(R.id.etTenantIdCard);
        btnSaveTenantInfo = findViewById(R.id.btnSaveTenantInfo);

        etTenantOldPassword = findViewById(R.id.etTenantOldPassword);
        etTenantNewPassword = findViewById(R.id.etTenantNewPassword);
        etTenantConfirmPassword = findViewById(R.id.etTenantConfirmPassword);
        btnChangePasswordTenant = findViewById(R.id.btnChangePasswordTenant);

        btnLogoutTenant = findViewById(R.id.btnLogoutTenant);

        if (!TextUtils.isEmpty(sessionManager.getFullName())) {
            tvHelloTenant.setText("Xin chào, " + sessionManager.getFullName());
        }
    }

    private void setupRecyclerViews() {
        invoiceAdapter = new InvoiceHistoryAdapter(this, true);
        rvTenantInvoices.setLayoutManager(new LinearLayoutManager(this));
        rvTenantInvoices.setAdapter(invoiceAdapter);

        notificationAdapter = new NotificationAdapter(this::onNotificationClicked);
        rvTenantNotifications.setLayoutManager(new LinearLayoutManager(this));
        rvTenantNotifications.setAdapter(notificationAdapter);

        tenantIncidentAdapter = new IncidentReportAdapter(true, null);
        rvTenantIncidents.setLayoutManager(new LinearLayoutManager(this));
        rvTenantIncidents.setAdapter(tenantIncidentAdapter);
    }

    private void setupListeners() {
        bottomNavTenant.setOnItemSelectedListener(item -> {
            selectTab(item.getItemId());
            return true;
        });

        btnLeaveRoomTenant.setOnClickListener(v -> confirmLeaveRoom());

        btnScanQrJoinRoom.setOnClickListener(v -> {
            ScanOptions options = new ScanOptions();
            options.setPrompt("Hướng máy ảnh về phía mã QR phòng trọ");
            options.setBeepEnabled(true);
            options.setOrientationLocked(false);
            qrScannerLauncher.launch(options);
        });

        btnJoinWithManualToken.setOnClickListener(v -> {
            String token = etManualToken.getText().toString().trim();
            if (TextUtils.isEmpty(token)) {
                etManualToken.setError("Vui lòng nhập mã Token");
                etManualToken.requestFocus();
                return;
            }
            handleJoinWithToken(token);
        });

        btnCancelJoinRequest.setOnClickListener(v -> cancelJoinRoomRequest());

        if (btnMarkAllReadTenant != null) {
            btnMarkAllReadTenant.setOnClickListener(v -> markAllNotificationsAsReadTenant());
        }

        if (btnPickGalleryReport != null) {
            btnPickGalleryReport.setOnClickListener(v -> galleryPickerLauncher.launch("image/*"));
        }

        if (btnTakePhotoReport != null) {
            btnTakePhotoReport.setOnClickListener(v -> {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    cameraCaptureLauncher.launch(null);
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
                }
            });
        }

        if (etReportIncidentDate != null) {
            etReportIncidentDate.setOnClickListener(v -> showIncidentDatePicker());
        }

        if (btnSubmitIncidentReport != null) {
            btnSubmitIncidentReport.setOnClickListener(v -> submitIncidentReport());
        }

        if (btnSaveTenantInfo != null) {
            btnSaveTenantInfo.setOnClickListener(v -> saveTenantInfo());
        }

        if (btnChangePasswordTenant != null) {
            btnChangePasswordTenant.setOnClickListener(v -> handleTenantChangePassword());
        }

        btnLogoutTenant.setOnClickListener(v -> {
            FirestoreSyncManager.getInstance(TenantMainActivity.this).stopRealtimeSync();
            FirestoreSyncManager.getInstance(TenantMainActivity.this).stopListeningNotifications();
            sessionManager.logout();
            Intent intent = new Intent(TenantMainActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private void selectTab(int itemId) {
        int validTab = (itemId == R.id.nav_notifications || itemId == R.id.nav_report || itemId == R.id.nav_account)
                ? itemId : R.id.nav_rooms;
        layoutTabRooms.setVisibility(validTab == R.id.nav_rooms ? View.VISIBLE : View.GONE);
        layoutTabNotifications.setVisibility(validTab == R.id.nav_notifications ? View.VISIBLE : View.GONE);
        layoutTabReport.setVisibility(validTab == R.id.nav_report ? View.VISIBLE : View.GONE);
        layoutTabAccount.setVisibility(validTab == R.id.nav_account ? View.VISIBLE : View.GONE);

        if (validTab == R.id.nav_notifications) {
            loadNotificationsData();
        } else if (validTab == R.id.nav_report) {
            if (etReportDate != null) {
                etReportDate.setText(sdfDateTime.format(new Date()));
            }
            loadTenantIncidentsData();
        } else if (validTab == R.id.nav_account) {
            loadAccountData();
        }
    }

    private void updateNotificationBadge(int unreadCount) {
        if (bottomNavTenant == null) return;
        BadgeDrawable badge = bottomNavTenant.getOrCreateBadge(R.id.nav_notifications);
        if (unreadCount > 0) {
            badge.setVisible(true);
            badge.setNumber(unreadCount);
            badge.setBackgroundColor(ContextCompat.getColor(this, R.color.red_danger));
            badge.setBadgeTextColor(ContextCompat.getColor(this, R.color.white));
        } else {
            badge.setVisible(false);
            badge.clearNumber();
        }
    }

    private void loadTenantData() {
        long userId = sessionManager.getUserId();
        if (userId <= 0) return;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            currentTenant = db.userDao().getUserById(userId);
            if (currentTenant == null) return;

            Long roomId = currentTenant.getRoomId();
            Long pendingRoomId = currentTenant.getPendingRoomId();

            if (roomId == null || roomId <= 0) {
                currentRoom = null;
                currentContract = null;

                if (pendingRoomId != null && pendingRoomId > 0) {
                    // State 1B: Pending owner approval
                    Room pendingRoom = db.roomDao().getRoomById(pendingRoomId);
                    User owner = null;
                    if (pendingRoom != null && pendingRoom.getOwnerId() > 0) {
                        owner = db.userDao().getUserById(pendingRoom.getOwnerId());
                    }
                    if (owner == null) {
                        owner = db.userDao().getFirstOwner();
                    }
                    final User finalOwner = owner;
                    final String pendingRoomNum = pendingRoom != null ? pendingRoom.getRoomNumber() : String.valueOf(pendingRoomId);

                    runOnUiThread(() -> {
                        sessionManager.updateRoomId(null);
                        layoutNoRoom.setVisibility(View.GONE);
                        layoutPendingApproval.setVisibility(View.VISIBLE);
                        layoutHasRoom.setVisibility(View.GONE);
                        tvPendingRoomStatus.setText("Đang chờ chủ trọ duyệt vào Phòng " + pendingRoomNum);

                        if (finalOwner != null && finalOwner.getBoardingHouseName() != null) {
                            tvTenantBoardingHouse.setText(finalOwner.getBoardingHouseName());
                        } else {
                            tvTenantBoardingHouse.setText("Khu trọ");
                        }
                    });
                } else {
                    // State 1: No room
                    User owner = db.userDao().getFirstOwner();

                    runOnUiThread(() -> {
                        sessionManager.updateRoomId(null);
                        layoutNoRoom.setVisibility(View.VISIBLE);
                        layoutPendingApproval.setVisibility(View.GONE);
                        layoutHasRoom.setVisibility(View.GONE);

                        if (owner != null && owner.getBoardingHouseName() != null) {
                            tvTenantBoardingHouse.setText(owner.getBoardingHouseName());
                        } else {
                            tvTenantBoardingHouse.setText("Khu trọ");
                        }
                    });
                }
            } else {
                // State 2: Has room
                currentRoom = db.roomDao().getRoomById(roomId);
                currentContract = db.contractDao().getActiveContractByRoom(roomId);
                List<User> roommates = db.userDao().getTenantsByRoom(roomId);
                int occupantCount = (roommates != null && !roommates.isEmpty()) ? roommates.size() : 1;

                List<Invoice> invoices = new ArrayList<>();
                if (currentContract != null) {
                    List<Invoice> contractInvoices = db.invoiceDao().getInvoicesByContract(currentContract.getId());
                    Set<Long> seenIds = new HashSet<>();
                    if (contractInvoices != null) {
                        for (Invoice inv : contractInvoices) {
                            invoices.add(inv);
                            seenIds.add(inv.getId());
                        }
                    }
                    List<Invoice> roomInvoices = db.invoiceDao().getInvoicesByRoom(roomId);
                    if (roomInvoices != null) {
                        for (Invoice inv : roomInvoices) {
                            if (inv.getContractId() == 0
                                    && inv.getCreatedAt() >= currentContract.getStartDate()
                                    && !seenIds.contains(inv.getId())) {
                                invoices.add(inv);
                            }
                        }
                    }
                }

                User owner = null;
                if (currentRoom != null && currentRoom.getOwnerId() > 0) {
                    owner = db.userDao().getUserById(currentRoom.getOwnerId());
                }
                if (owner == null) {
                    owner = db.userDao().getFirstOwner();
                }
                final User finalOwner = owner;

                Map<Long, String> map = new HashMap<>();
                if (currentRoom != null) {
                    map.put(currentRoom.getId(), currentRoom.getRoomNumber());
                }

                runOnUiThread(() -> {
                    sessionManager.updateRoomId(roomId);
                    layoutNoRoom.setVisibility(View.GONE);
                    layoutPendingApproval.setVisibility(View.GONE);
                    layoutHasRoom.setVisibility(View.VISIBLE);

                    if (finalOwner != null && finalOwner.getBoardingHouseName() != null) {
                        tvTenantBoardingHouse.setText(finalOwner.getBoardingHouseName());
                    }

                    bindRoomData(occupantCount);
                    bindInvoicesData(invoices, map);
                });
            }
        });
    }

    private void bindRoomData(int occupantCount) {
        if (currentRoom == null) return;

        int maxTenants = currentRoom.getMaxTenants() > 0 ? currentRoom.getMaxTenants() : 4;
        tvTenantRoomNumber.setText("Phòng " + currentRoom.getRoomNumber() + " (" + occupantCount + "/" + maxTenants + " người)");
        tvTenantRoomPrice.setText("Giá thuê cơ bản: " + df.format(currentRoom.getBasePrice()) + " đ/tháng");

        if (currentContract != null && currentContract.getStartDate() > 0) {
            tvTenantJoinDate.setText(sdf.format(new Date(currentContract.getStartDate())));
        } else {
            tvTenantJoinDate.setText("Chưa xác định");
        }

        String rates = String.format(Locale.getDefault(),
                "Điện: %s đ/kWh | Nước: %s đ/khối\nWifi: %s đ/tháng | Rác: %s đ/tháng",
                df.format(currentRoom.getElecUnitPrice()),
                df.format(currentRoom.getWaterUnitPrice()),
                df.format(currentRoom.getWifiFee()),
                df.format(currentRoom.getGarbageFee()));
        tvTenantUtilityRates.setText(rates);

        tvTenantBikeFee.setText("Phí xe: " + df.format(currentRoom.getBikeUnitPrice()) + " đ/xe/tháng");
        tvTenantBikeCount.setText(currentRoom.getCurrentBikeCount() + " xe đăng ký");
    }

    private void bindInvoicesData(List<Invoice> invoices, Map<Long, String> roomMap) {
        if (invoices == null || invoices.isEmpty()) {
            tvNoTenantInvoices.setVisibility(View.VISIBLE);
            rvTenantInvoices.setVisibility(View.GONE);
            invoiceAdapter.setData(null, roomMap);
        } else {
            tvNoTenantInvoices.setVisibility(View.GONE);
            rvTenantInvoices.setVisibility(View.VISIBLE);
            invoiceAdapter.setData(invoices, roomMap);
        }
    }

    private void loadNotificationsData() {
        long tenantId = sessionManager.getUserId();
        if (tenantId <= 0) return;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User tenant = db.userDao().getUserById(tenantId);
            List<AppNotification> notifs;
            int unreadCount;
            if (tenant != null && tenant.getRoomId() != null && tenant.getRoomId() > 0) {
                notifs = db.notificationDao().getNotificationsForTenantWithRoom(tenantId, tenant.getRoomId(), tenant.getJoinedAt());
                unreadCount = db.notificationDao().getUnreadCountForTenantWithRoom(tenantId, tenant.getRoomId(), tenant.getJoinedAt());
            } else {
                notifs = db.notificationDao().getNotificationsForTenantWithoutRoom(tenantId);
                unreadCount = db.notificationDao().getUnreadCountForTenantWithoutRoom(tenantId);
            }

            runOnUiThread(() -> {
                tenantNotifications.clear();
                if (notifs != null) {
                    tenantNotifications.addAll(notifs);
                }
                if (notificationAdapter != null) {
                    notificationAdapter.setData(tenantNotifications);
                }
                updateNotificationBadge(unreadCount);

                if (tvEmptyTenantNotifications != null && rvTenantNotifications != null) {
                    if (tenantNotifications.isEmpty()) {
                        tvEmptyTenantNotifications.setVisibility(View.VISIBLE);
                        rvTenantNotifications.setVisibility(View.GONE);
                    } else {
                        tvEmptyTenantNotifications.setVisibility(View.GONE);
                        rvTenantNotifications.setVisibility(View.VISIBLE);
                    }
                }
            });
        });
    }

    private void loadAccountData() {
        long tenantId = sessionManager.getUserId();
        if (tenantId <= 0) return;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User user = db.userDao().getUserById(tenantId);
            if (user != null) {
                currentTenant = user;
                runOnUiThread(() -> {
                    if (etTenantFullName != null) etTenantFullName.setText(user.getFullName() != null ? user.getFullName() : "");
                    if (etTenantPhone != null) etTenantPhone.setText(user.getPhone() != null ? user.getPhone() : "");
                    if (etTenantIdCard != null) etTenantIdCard.setText(user.getIdCard() != null ? user.getIdCard() : "");
                });
            }
        });
    }

    private void saveTenantInfo() {
        if (etTenantFullName == null || etTenantPhone == null || etTenantIdCard == null) return;
        String fullName = etTenantFullName.getText() != null ? etTenantFullName.getText().toString().trim() : "";
        String phone = etTenantPhone.getText() != null ? etTenantPhone.getText().toString().trim() : "";
        String idCard = etTenantIdCard.getText() != null ? etTenantIdCard.getText().toString().trim() : "";

        if (TextUtils.isEmpty(fullName)) {
            etTenantFullName.setError("Vui lòng nhập họ và tên");
            etTenantFullName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(phone)) {
            etTenantPhone.setError("Vui lòng nhập số điện thoại");
            etTenantPhone.requestFocus();
            return;
        }

        long tenantId = sessionManager.getUserId();
        if (tenantId <= 0) return;

        if (btnSaveTenantInfo != null) btnSaveTenantInfo.setEnabled(false);

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User user = db.userDao().getUserById(tenantId);
            if (user != null) {
                user.setFullName(fullName);
                user.setPhone(phone);
                user.setIdCard(idCard);
                db.userDao().update(user);
                FirestoreSyncManager.getInstance(TenantMainActivity.this).syncUser(user);

                sessionManager.createLoginSession(
                        user.getId(),
                        user.getRole(),
                        user.getRoomId(),
                        user.getFullName(),
                        user.getPhone()
                );

                runOnUiThread(() -> {
                    if (btnSaveTenantInfo != null) btnSaveTenantInfo.setEnabled(true);
                    tvHelloTenant.setText("Xin chào, " + fullName);
                    Toast.makeText(TenantMainActivity.this, "Đã lưu thông tin tài khoản!", Toast.LENGTH_SHORT).show();
                });
            } else {
                runOnUiThread(() -> {
                    if (btnSaveTenantInfo != null) btnSaveTenantInfo.setEnabled(true);
                });
            }
        });
    }

    private void handleTenantChangePassword() {
        if (etTenantOldPassword == null || etTenantNewPassword == null || etTenantConfirmPassword == null) return;
        String oldPass = etTenantOldPassword.getText() != null ? etTenantOldPassword.getText().toString().trim() : "";
        String newPass = etTenantNewPassword.getText() != null ? etTenantNewPassword.getText().toString().trim() : "";
        String confirmPass = etTenantConfirmPassword.getText() != null ? etTenantConfirmPassword.getText().toString().trim() : "";

        long tenantId = sessionManager.getUserId();
        if (tenantId <= 0) return;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User user = db.userDao().getUserById(tenantId);
            if (user == null) return;

            final User finalUser = user;
            runOnUiThread(() -> {
                if (TextUtils.isEmpty(oldPass)) {
                    etTenantOldPassword.setError("Vui lòng nhập mật khẩu cũ");
                    etTenantOldPassword.requestFocus();
                    return;
                }

                if (!oldPass.equals(finalUser.getPassword())) {
                    etTenantOldPassword.setError("Mật khẩu cũ không chính xác");
                    etTenantOldPassword.requestFocus();
                    return;
                }

                if (TextUtils.isEmpty(newPass) || newPass.length() < 4) {
                    etTenantNewPassword.setError("Mật khẩu mới tối thiểu 4 ký tự");
                    etTenantNewPassword.requestFocus();
                    return;
                }

                if (newPass.equals(oldPass)) {
                    etTenantNewPassword.setError("Mật khẩu mới không được trùng với mật khẩu cũ");
                    etTenantNewPassword.requestFocus();
                    return;
                }

                if (!newPass.equals(confirmPass)) {
                    etTenantConfirmPassword.setError("Mật khẩu xác nhận không khớp");
                    etTenantConfirmPassword.requestFocus();
                    return;
                }

                if (btnChangePasswordTenant != null) btnChangePasswordTenant.setEnabled(false);

                AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                    finalUser.setPreviousPassword(oldPass);
                    finalUser.setPassword(newPass);
                    db.userDao().update(finalUser);
                    FirestoreSyncManager.getInstance(TenantMainActivity.this).syncUser(finalUser);

                    runOnUiThread(() -> {
                        if (btnChangePasswordTenant != null) btnChangePasswordTenant.setEnabled(true);
                        etTenantOldPassword.setText("");
                        etTenantNewPassword.setText("");
                        etTenantConfirmPassword.setText("");
                        Toast.makeText(TenantMainActivity.this, "Đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show();
                    });
                });
            });
        });
    }

    private void markAllNotificationsAsReadTenant() {
        long tenantId = sessionManager.getUserId();
        if (tenantId <= 0) return;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User tenant = db.userDao().getUserById(tenantId);
            if (tenant != null && tenant.getRoomId() != null && tenant.getRoomId() > 0) {
                db.notificationDao().markAllAsReadForTenantWithRoom(tenantId, tenant.getRoomId(), tenant.getJoinedAt());
            } else {
                db.notificationDao().markAllAsReadForTenantWithoutRoom(tenantId);
            }
            FirebaseFirestore.getInstance().collection("notifications")
                    .whereEqualTo("targetUserId", tenantId)
                    .get()
                    .addOnSuccessListener(snapshots -> {
                        if (snapshots != null) {
                            for (DocumentSnapshot doc : snapshots.getDocuments()) {
                                doc.getReference().update("isRead", true, "read", true);
                            }
                        }
                    });

            runOnUiThread(() -> {
                loadNotificationsData();
                Toast.makeText(TenantMainActivity.this, "Đã đánh dấu tất cả thông báo là đã đọc", Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void onNotificationClicked(AppNotification notification) {
        if (notification == null) return;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            notification.setRead(true);
            db.notificationDao().insertOrUpdate(notification);

            Map<String, Object> updates = new HashMap<>();
            updates.put("isRead", true);
            updates.put("read", true);
            FirebaseFirestore.getInstance()
                    .collection("notifications")
                    .document(String.valueOf(notification.getId()))
                    .update(updates);

            runOnUiThread(() -> {
                loadNotificationsData();
                if (notification.getInvoiceId() > 0) {
                    Intent intent = new Intent(TenantMainActivity.this, InvoiceDetailActivity.class);
                    intent.putExtra(InvoiceDetailActivity.EXTRA_INVOICE_ID, notification.getInvoiceId());
                    startActivity(intent);
                }
            });
        });
    }

    private void handleJoinWithToken(String token) {
        if (TextUtils.isEmpty(token)) return;

        btnScanQrJoinRoom.setEnabled(false);
        btnJoinWithManualToken.setEnabled(false);

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            Room room = db.roomDao().getRoomByToken(token);
            if (room == null) {
                room = db.roomDao().getRoomByNumber(token);
            }

            if (room != null) {
                final Room finalRoom = room;
                runOnUiThread(() -> checkAndProcessRoom(finalRoom));
                return;
            }

            FirebaseFirestore.getInstance().collection("rooms")
                    .whereEqualTo("qrJoinToken", token)
                    .limit(1)
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        Room remoteRoom = null;
                        if (!querySnapshot.isEmpty()) {
                            remoteRoom = querySnapshot.getDocuments().get(0).toObject(Room.class);
                        }
                        if (remoteRoom != null) {
                            final Room r = remoteRoom;
                            AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                                db.roomDao().insert(r);
                                runOnUiThread(() -> checkAndProcessRoom(r));
                            });
                        } else {
                            FirebaseFirestore.getInstance().collection("rooms")
                                    .whereEqualTo("roomNumber", token)
                                    .limit(1)
                                    .get()
                                    .addOnSuccessListener(snap2 -> {
                                        Room remoteRoom2 = null;
                                        if (!snap2.isEmpty()) {
                                            remoteRoom2 = snap2.getDocuments().get(0).toObject(Room.class);
                                        }
                                        final Room r2 = remoteRoom2;
                                        if (r2 != null) {
                                            AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                                                db.roomDao().insert(r2);
                                                runOnUiThread(() -> checkAndProcessRoom(r2));
                                            });
                                        } else {
                                            runOnUiThread(() -> {
                                                btnScanQrJoinRoom.setEnabled(true);
                                                btnJoinWithManualToken.setEnabled(true);
                                                Toast.makeText(TenantMainActivity.this,
                                                        "Mã QR phòng không tồn tại hoặc không hợp lệ: " + token,
                                                        Toast.LENGTH_LONG).show();
                                            });
                                        }
                                    })
                                    .addOnFailureListener(e -> runOnUiThread(() -> {
                                        btnScanQrJoinRoom.setEnabled(true);
                                        btnJoinWithManualToken.setEnabled(true);
                                        Toast.makeText(TenantMainActivity.this,
                                                "Mã QR phòng không tồn tại hoặc không hợp lệ: " + token,
                                                Toast.LENGTH_LONG).show();
                                    }));
                        }
                    })
                    .addOnFailureListener(e -> runOnUiThread(() -> {
                        btnScanQrJoinRoom.setEnabled(true);
                        btnJoinWithManualToken.setEnabled(true);
                        Toast.makeText(TenantMainActivity.this,
                                "Mã QR phòng không tồn tại hoặc không hợp lệ: " + token,
                                Toast.LENGTH_LONG).show();
                    }));
        });
    }

    private void checkAndProcessRoom(Room room) {
        btnScanQrJoinRoom.setEnabled(true);
        btnJoinWithManualToken.setEnabled(true);

        if (room == null) {
            Toast.makeText(TenantMainActivity.this,
                    "Mã QR phòng không tồn tại hoặc không hợp lệ",
                    Toast.LENGTH_LONG).show();
            return;
        }

        long currentUserId = sessionManager.getUserId();
        int maxTenants = room.getMaxTenants() > 0 ? room.getMaxTenants() : 4;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            List<User> localTenants = db.userDao().getTenantsByRoom(room.getId());
            int localCount = localTenants != null ? localTenants.size() : 0;
            if (localCount == 0 && "DANG_THUE".equalsIgnoreCase(room.getStatus())) {
                localCount = 1;
            }
            if (localCount >= maxTenants) {
                runOnUiThread(() -> new AlertDialog.Builder(TenantMainActivity.this)
                        .setTitle("Phòng đã đủ người")
                        .setMessage("Phòng này đã đủ số người tối đa (" + maxTenants + " người). Vui lòng liên hệ chủ trọ!")
                        .setPositiveButton("Đã hiểu", null)
                        .show());
                return;
            }

            User localPending = db.userDao().getPendingTenantByRoomId(room.getId());
            if (localPending != null && localPending.getId() != currentUserId) {
                runOnUiThread(() -> new AlertDialog.Builder(TenantMainActivity.this)
                        .setTitle("Phòng đang có người chờ duyệt")
                        .setMessage("Phòng này đang có khách khác chờ chủ trọ duyệt. Vui lòng thử lại sau!")
                        .setPositiveButton("Đã hiểu", null)
                        .show());
                return;
            }

            FirebaseFirestore.getInstance().collection("users")
                    .whereEqualTo("roomId", room.getId())
                    .get()
                    .addOnSuccessListener(occSnap -> {
                        int remoteCount = 0;
                        if (occSnap != null && !occSnap.isEmpty()) {
                            for (DocumentSnapshot doc : occSnap.getDocuments()) {
                                User occUser = doc.toObject(User.class);
                                if (occUser != null) {
                                    remoteCount++;
                                    AppDatabase.getDatabaseWriteExecutor().execute(() -> db.userDao().insert(occUser));
                                }
                            }
                        }
                        if (remoteCount == 0 && "DANG_THUE".equalsIgnoreCase(room.getStatus())) {
                            remoteCount = 1;
                        }
                        final int effectiveCount = Math.max(remoteCount, localTenants != null ? localTenants.size() : 0);
                        if (effectiveCount >= maxTenants) {
                            runOnUiThread(() -> new AlertDialog.Builder(TenantMainActivity.this)
                                    .setTitle("Phòng đã đủ người")
                                    .setMessage("Phòng này đã đủ số người tối đa (" + maxTenants + " người). Vui lòng liên hệ chủ trọ!")
                                    .setPositiveButton("Đã hiểu", null)
                                    .show());
                            return;
                        }

                        final boolean isOccupiedRoom = effectiveCount > 0 || "DANG_THUE".equalsIgnoreCase(room.getStatus());
                        FirebaseFirestore.getInstance().collection("users")
                                .whereEqualTo("pendingRoomId", room.getId())
                                .limit(1)
                                .get()
                                .addOnSuccessListener(snap -> {
                                    User remotePending = null;
                                    if (!snap.isEmpty()) {
                                        remotePending = snap.getDocuments().get(0).toObject(User.class);
                                    }
                                    if (remotePending != null && "TENANT".equalsIgnoreCase(remotePending.getRole())
                                            && remotePending.getId() != currentUserId) {
                                        final User foundPending = remotePending;
                                        AppDatabase.getDatabaseWriteExecutor().execute(() -> db.userDao().insert(foundPending));
                                        runOnUiThread(() -> new AlertDialog.Builder(TenantMainActivity.this)
                                                .setTitle("Phòng đang có người chờ duyệt")
                                                .setMessage("Phòng này đang có khách khác chờ chủ trọ duyệt. Vui lòng thử lại sau!")
                                                .setPositiveButton("Đã hiểu", null)
                                                .show());
                                    } else {
                                        submitJoinRoomRequest(room, isOccupiedRoom);
                                    }
                                })
                                .addOnFailureListener(e -> submitJoinRoomRequest(room, isOccupiedRoom));
                    })
                    .addOnFailureListener(e -> {
                        boolean isOccupiedRoom = "DANG_THUE".equalsIgnoreCase(room.getStatus())
                                || (localTenants != null && !localTenants.isEmpty());
                        submitJoinRoomRequest(room, isOccupiedRoom);
                    });
        });
    }

    private void submitJoinRoomRequest(Room room, boolean isOccupied) {
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            long userId = sessionManager.getUserId();
            User user = db.userDao().getUserById(userId);

            if (user != null) {
                user.setPendingRoomId(room.getId());
                db.userDao().update(user);
                FirestoreSyncManager.getInstance(TenantMainActivity.this).syncUser(user);
            }

            long targetOwnerId = room.getOwnerId();
            if (targetOwnerId <= 0) {
                User firstOwner = db.userDao().getFirstOwner();
                if (firstOwner != null) {
                    targetOwnerId = firstOwner.getId();
                }
            }

            String tenantName = (user != null && !TextUtils.isEmpty(user.getFullName()))
                    ? user.getFullName() : sessionManager.getFullName();
            String tenantPhone = (user != null && !TextUtils.isEmpty(user.getPhone()))
                    ? user.getPhone() : "";

            if (targetOwnerId > 0) {
                String title = isOccupied
                        ? "Yêu cầu ở ghép Phòng " + room.getRoomNumber()
                        : "Yêu cầu thuê Phòng " + room.getRoomNumber();
                String message = isOccupied
                        ? "Khách " + tenantName + " (" + tenantPhone + ") xin ở ghép Phòng " + room.getRoomNumber() + ". Vui lòng mở app để duyệt!"
                        : "Khách thuê " + tenantName + " (" + tenantPhone + ") vừa quét mã xin vào Phòng " + room.getRoomNumber() + ". Vui lòng mở app để duyệt!";
                long now = System.currentTimeMillis();
                AppNotification notif = new AppNotification(
                        now,
                        targetOwnerId,
                        room.getId(),
                        title,
                        message,
                        "JOIN_REQUEST",
                        now,
                        false
                );
                notif.setTargetRole("OWNER");
                notif.setOwnerId(targetOwnerId);
                notif.setTargetUserId(targetOwnerId);
                db.notificationDao().insertOrUpdate(notif);
                FirestoreSyncManager.getInstance(TenantMainActivity.this).syncNotification(notif);
            }

            runOnUiThread(() -> {
                etManualToken.setText("");
                String toastMsg = isOccupied
                        ? "Đã gửi yêu cầu ở ghép Phòng " + room.getRoomNumber() + ". Vui lòng chờ chủ trọ duyệt!"
                        : "Đã gửi yêu cầu thuê Phòng " + room.getRoomNumber() + ". Vui lòng chờ chủ trọ duyệt!";
                Toast.makeText(TenantMainActivity.this, toastMsg, Toast.LENGTH_LONG).show();
                loadTenantData();
            });
        });
    }

    private void cancelJoinRoomRequest() {
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            long userId = sessionManager.getUserId();
            User user = db.userDao().getUserById(userId);
            if (user != null) {
                user.setPendingRoomId(null);
                db.userDao().update(user);
                FirestoreSyncManager.getInstance(TenantMainActivity.this).syncUser(user);
            }

            runOnUiThread(() -> {
                Toast.makeText(TenantMainActivity.this, "Đã hủy yêu cầu nhận phòng!", Toast.LENGTH_SHORT).show();
                loadTenantData();
            });
        });
    }

    private void confirmLeaveRoom() {
        if (currentRoom == null) return;

        new AlertDialog.Builder(this)
                .setTitle("Xác nhận rời phòng")
                .setMessage("Bạn có chắc chắn muốn trả phòng " + currentRoom.getRoomNumber() + " không?")
                .setPositiveButton("Trả phòng", (dialog, which) -> {
                    AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                        long userId = sessionManager.getUserId();
                        User user = db.userDao().getUserById(userId);
                        if (user != null) {
                            user.setRoomId(null);
                            user.setJoinedAt(0L);
                            db.userDao().update(user);
                            FirestoreSyncManager.getInstance(TenantMainActivity.this).syncUser(user);
                        }

                        List<User> remainingTenants = db.userDao().getTenantsByRoom(currentRoom.getId());
                        if (remainingTenants != null && !remainingTenants.isEmpty()) {
                            if (currentContract != null && currentContract.getTenantId() == userId) {
                                currentContract.setTenantId(remainingTenants.get(0).getId());
                                db.contractDao().update(currentContract);
                                FirestoreSyncManager.getInstance(TenantMainActivity.this).syncContract(currentContract);
                            }
                        } else {
                            String cleanNum = currentRoom.getRoomNumber().replaceAll("[^a-zA-Z0-9]", "");
                            String newToken = "JOIN" + cleanNum + "_" + (1000 + new Random().nextInt(9000));
                            currentRoom.setStatus("TRONG");
                            currentRoom.setQrJoinToken(newToken);
                            db.roomDao().update(currentRoom);
                            FirestoreSyncManager.getInstance(TenantMainActivity.this).syncRoom(currentRoom);

                            if (currentContract != null) {
                                currentContract.setActive(false);
                                db.contractDao().update(currentContract);
                                FirestoreSyncManager.getInstance(TenantMainActivity.this).syncContract(currentContract);
                            }
                        }

                        sessionManager.updateRoomId(null);

                        long ownerId = (currentRoom != null && currentRoom.getOwnerId() > 0) ? currentRoom.getOwnerId() : -1L;
                        if (ownerId <= 0) {
                            User firstOwner = db.userDao().getFirstOwner();
                            if (firstOwner != null) {
                                ownerId = firstOwner.getId();
                            }
                        }

                        if (ownerId > 0) {
                            String tenantName = sessionManager.getFullName();
                            if (TextUtils.isEmpty(tenantName) && user != null && !TextUtils.isEmpty(user.getFullName())) {
                                tenantName = user.getFullName();
                            }
                            if (TextUtils.isEmpty(tenantName)) tenantName = "Khách thuê";
                            long now = System.currentTimeMillis();
                            AppNotification notif = new AppNotification(
                                    now,
                                    ownerId,
                                    currentRoom.getId(),
                                    "Khách rời phòng - Phòng " + currentRoom.getRoomNumber(),
                                    tenantName + " đã rời khỏi phòng " + currentRoom.getRoomNumber() + ".",
                                    "TENANT_LEAVE_ROOM",
                                    now,
                                    false
                            );
                            notif.setTargetRole("OWNER");
                            notif.setOwnerId(ownerId);
                            notif.setTargetUserId(ownerId);
                            db.notificationDao().insertOrUpdate(notif);
                            FirestoreSyncManager.getInstance(TenantMainActivity.this).syncNotification(notif);
                        }

                        runOnUiThread(() -> {
                            Toast.makeText(this, "Đã rời phòng thành công!", Toast.LENGTH_SHORT).show();
                            loadTenantData();
                        });
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    public void onInvoiceClick(Invoice invoice) {
        Intent intent = new Intent(this, InvoiceDetailActivity.class);
        intent.putExtra(InvoiceDetailActivity.EXTRA_INVOICE_ID, invoice.getId());
        startActivity(intent);
    }

    private void setReportImagePreview(String base64) {
        selectedIncidentImageBase64 = base64;
        Bitmap bmp = ImageBase64Helper.base64ToBitmap(base64);
        if (bmp != null && ivReportImagePreview != null) {
            ivReportImagePreview.setImageBitmap(bmp);
            ivReportImagePreview.setVisibility(View.VISIBLE);
            if (tvReportImagePlaceholder != null) {
                tvReportImagePlaceholder.setVisibility(View.GONE);
            }
        }
    }

    private void resetIncidentReportForm() {
        selectedIncidentImageBase64 = null;
        if (ivReportImagePreview != null) {
            ivReportImagePreview.setImageDrawable(null);
            ivReportImagePreview.setVisibility(View.GONE);
        }
        if (tvReportImagePlaceholder != null) {
            tvReportImagePlaceholder.setVisibility(View.VISIBLE);
        }
        if (etReportDescription != null) {
            etReportDescription.setText("");
        }
        Date now = new Date();
        if (etReportIncidentDate != null) {
            etReportIncidentDate.setText(sdf.format(now));
        }
        if (etReportDate != null) {
            etReportDate.setText(sdfDateTime.format(now));
        }
    }

    private void showIncidentDatePicker() {
        Calendar cal = Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(year, month, dayOfMonth);
                    if (etReportIncidentDate != null) {
                        etReportIncidentDate.setText(sdf.format(picked.getTime()));
                    }
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        dialog.show();
    }

    private void submitIncidentReport() {
        if (currentTenant == null || currentTenant.getRoomId() == null || currentTenant.getRoomId() <= 0 || currentRoom == null) {
            Toast.makeText(this, "Bạn cần tham gia phòng trước khi gửi báo cáo sự cố", Toast.LENGTH_SHORT).show();
            return;
        }

        String description = etReportDescription != null ? etReportDescription.getText().toString().trim() : "";
        if (TextUtils.isEmpty(description)) {
            if (etReportDescription != null) {
                etReportDescription.setError("Vui lòng nhập mô tả sự cố");
                etReportDescription.requestFocus();
            }
            return;
        }

        String incidentDate = etReportIncidentDate != null ? etReportIncidentDate.getText().toString().trim() : "";
        if (TextUtils.isEmpty(incidentDate)) {
            incidentDate = sdf.format(new Date());
        }
        long now = System.currentTimeMillis();
        String reportDate = sdfDateTime.format(new Date(now));
        String tenantName = !TextUtils.isEmpty(currentTenant.getFullName())
                ? currentTenant.getFullName()
                : sessionManager.getFullName();

        IncidentReport report = new IncidentReport(
                now,
                currentRoom.getId(),
                currentRoom.getRoomNumber(),
                currentRoom.getOwnerId(),
                currentTenant.getId(),
                tenantName,
                description,
                selectedIncidentImageBase64,
                incidentDate,
                reportDate,
                IncidentReport.STATUS_PENDING,
                now,
                now
        );

        AppNotification notif = new AppNotification(
                now + 1,
                currentRoom.getOwnerId(),
                currentRoom.getId(),
                "Báo cáo sự cố mới - Phòng " + currentRoom.getRoomNumber(),
                tenantName + " báo cáo sự cố: " + description,
                "INCIDENT_REPORT",
                now,
                false
        );
        notif.setOwnerId(currentRoom.getOwnerId());
        notif.setTargetRole("OWNER");

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            db.incidentReportDao().insertOrUpdate(report);
            db.notificationDao().insertOrUpdate(notif);

            FirestoreSyncManager syncManager = FirestoreSyncManager.getInstance(TenantMainActivity.this);
            syncManager.syncIncidentReport(report);
            syncManager.syncNotification(notif);

            runOnUiThread(() -> {
                resetIncidentReportForm();
                Toast.makeText(TenantMainActivity.this, "Đã gửi báo cáo sự cố đến chủ trọ", Toast.LENGTH_SHORT).show();
                loadTenantIncidentsData();
            });
        });
    }

    private void loadTenantIncidentsData() {
        long userId = sessionManager.getUserId();
        if (userId <= 0) return;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User tenant = db.userDao().getUserById(userId);
            List<IncidentReport> reports = new ArrayList<>();
            int pendingCount = 0;
            if (tenant != null && tenant.getRoomId() != null && tenant.getRoomId() > 0) {
                List<IncidentReport> list = db.incidentReportDao().getReportsByRoom(tenant.getRoomId());
                if (list != null) {
                    reports.addAll(list);
                }
                pendingCount = db.incidentReportDao().getPendingCountByRoom(tenant.getRoomId());
            }

            final int finalPendingCount = pendingCount;
            runOnUiThread(() -> {
                TenantBottomNavHelper.updateIncidentBadge(TenantMainActivity.this, finalPendingCount);
                if (tenantIncidentAdapter != null) {
                    tenantIncidentAdapter.setData(reports);
                }
                if (tvEmptyTenantIncidents != null && rvTenantIncidents != null) {
                    if (reports.isEmpty()) {
                        tvEmptyTenantIncidents.setVisibility(View.VISIBLE);
                        rvTenantIncidents.setVisibility(View.GONE);
                    } else {
                        tvEmptyTenantIncidents.setVisibility(View.GONE);
                        rvTenantIncidents.setVisibility(View.VISIBLE);
                    }
                }
            });
        });
    }
}
