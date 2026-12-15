package com.example.myapplication.ui.tenant;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.FirestoreSyncManager;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.AppNotification;
import com.example.myapplication.data.entity.Contract;
import com.example.myapplication.data.entity.Invoice;
import com.example.myapplication.data.entity.Room;
import com.example.myapplication.data.entity.User;
import com.example.myapplication.ui.auth.LoginActivity;
import com.example.myapplication.ui.invoice.InvoiceDetailActivity;
import com.example.myapplication.ui.invoice.InvoiceHistoryAdapter;
import com.example.myapplication.utils.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.FirebaseFirestore;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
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
    private MaterialButton btnLeaveRoomTenant;
    private MaterialButton btnLogoutTenant;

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

    // Card 1 extra: Join Date
    private TextView tvTenantJoinDate;

    // Card 3: Invoices
    private TextView tvNoTenantInvoices;
    private RecyclerView rvTenantInvoices;

    private AppDatabase db;
    private SessionManager sessionManager;
    private InvoiceHistoryAdapter invoiceAdapter;

    private User currentTenant;
    private Room currentRoom;
    private Contract currentContract;

    private final DecimalFormat df = new DecimalFormat("#,###");
    private final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

    private final FirestoreSyncManager.OnSyncChangeListener syncChangeListener = this::loadTenantData;

    private final ActivityResultLauncher<ScanOptions> qrScannerLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                if (result.getContents() != null) {
                    String scannedToken = result.getContents().trim();
                    handleJoinWithToken(scannedToken);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tenant_main);

        db = AppDatabase.getInstance(this);
        sessionManager = new SessionManager(this);

        initViews();
        setupRecyclerView();
        setupListeners();
        checkNotificationPermission();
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
    }

    private void initViews() {
        tvHelloTenant = findViewById(R.id.tvHelloTenant);
        tvTenantBoardingHouse = findViewById(R.id.tvTenantBoardingHouse);
        btnLeaveRoomTenant = findViewById(R.id.btnLeaveRoomTenant);
        btnLogoutTenant = findViewById(R.id.btnLogoutTenant);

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

        tvNoTenantInvoices = findViewById(R.id.tvNoTenantInvoices);
        rvTenantInvoices = findViewById(R.id.rvTenantInvoices);

        if (!TextUtils.isEmpty(sessionManager.getFullName())) {
            tvHelloTenant.setText("Xin chào, " + sessionManager.getFullName());
        }
    }

    private void setupRecyclerView() {
        invoiceAdapter = new InvoiceHistoryAdapter(this, true);
        rvTenantInvoices.setLayoutManager(new LinearLayoutManager(this));
        rvTenantInvoices.setAdapter(invoiceAdapter);
    }

    private void setupListeners() {
        btnLogoutTenant.setOnClickListener(v -> {
            FirestoreSyncManager.getInstance(TenantMainActivity.this).stopRealtimeSync();
            FirestoreSyncManager.getInstance(TenantMainActivity.this).stopListeningNotifications();
            sessionManager.logout();
            Intent intent = new Intent(TenantMainActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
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
                        btnLeaveRoomTenant.setVisibility(View.GONE);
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
                        btnLeaveRoomTenant.setVisibility(View.GONE);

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

                // Cô lập hóa đơn theo hợp đồng hiện tại (khách mới không thấy hóa đơn của chủ/khách cũ)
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
                    // Fallback cho hóa đơn cũ (contractId == 0) phát sinh trong thời gian hợp đồng hiện tại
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
                    btnLeaveRoomTenant.setVisibility(View.VISIBLE);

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

            // Fallback: check directly from Firestore if not yet synced locally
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
                            // Try by roomNumber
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

            // Kiểm tra phòng đã có người khác đang chờ duyệt hay chưa (local)
            User localPending = db.userDao().getPendingTenantByRoomId(room.getId());
            if (localPending != null && localPending.getId() != currentUserId) {
                runOnUiThread(() -> new AlertDialog.Builder(TenantMainActivity.this)
                        .setTitle("Phòng đang có người chờ duyệt")
                        .setMessage("Phòng này đang có khách khác chờ chủ trọ duyệt. Vui lòng thử lại sau!")
                        .setPositiveButton("Đã hiểu", null)
                        .show());
                return;
            }

            // Double check Firestore for current occupants and pending requests across devices
            FirebaseFirestore.getInstance().collection("users")
                    .whereEqualTo("roomId", room.getId())
                    .get()
                    .addOnSuccessListener(occSnap -> {
                        int remoteCount = 0;
                        if (occSnap != null && !occSnap.isEmpty()) {
                            for (com.google.firebase.firestore.DocumentSnapshot doc : occSnap.getDocuments()) {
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
                            db.userDao().update(user);
                            FirestoreSyncManager.getInstance(TenantMainActivity.this).syncUser(user);
                        }

                        // Kiểm tra xem trong phòng còn người ở ghép nào không
                        List<User> remainingTenants = db.userDao().getTenantsByRoom(currentRoom.getId());
                        if (remainingTenants != null && !remainingTenants.isEmpty()) {
                            // Vẫn còn bạn cùng phòng -> giữ nguyên trạng thái DANG_THUE và hợp đồng đang hoạt động
                            if (currentContract != null && currentContract.getTenantId() == userId) {
                                currentContract.setTenantId(remainingTenants.get(0).getId());
                                db.contractDao().update(currentContract);
                                FirestoreSyncManager.getInstance(TenantMainActivity.this).syncContract(currentContract);
                            }
                        } else {
                            // Không còn ai trong phòng -> trả phòng về TRONG, đổi QR token mới và kết thúc hợp đồng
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
}
