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
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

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

    // State 2: Has room
    private LinearLayout layoutHasRoom;

    // Card 1: Room Info
    private TextView tvTenantRoomNumber;
    private TextView tvTenantRoomPrice;
    private TextView tvTenantUtilityRates;
    private TextView tvTenantBikeFee;
    private TextView tvTenantBikeCount;

    // Card 2: Contract Info
    private TextView tvTenantContractPeriod;
    private TextView tvTenantContractDeposit;
    private TextView tvTenantDaysRemaining;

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

        layoutHasRoom = findViewById(R.id.layoutHasRoom);
        tvTenantRoomNumber = findViewById(R.id.tvTenantRoomNumber);
        tvTenantRoomPrice = findViewById(R.id.tvTenantRoomPrice);
        tvTenantUtilityRates = findViewById(R.id.tvTenantUtilityRates);
        tvTenantBikeFee = findViewById(R.id.tvTenantBikeFee);
        tvTenantBikeCount = findViewById(R.id.tvTenantBikeCount);

        tvTenantContractPeriod = findViewById(R.id.tvTenantContractPeriod);
        tvTenantContractDeposit = findViewById(R.id.tvTenantContractDeposit);
        tvTenantDaysRemaining = findViewById(R.id.tvTenantDaysRemaining);

        tvNoTenantInvoices = findViewById(R.id.tvNoTenantInvoices);
        rvTenantInvoices = findViewById(R.id.rvTenantInvoices);

        if (!TextUtils.isEmpty(sessionManager.getFullName())) {
            tvHelloTenant.setText("Xin chào, " + sessionManager.getFullName());
        }
    }

    private void setupRecyclerView() {
        invoiceAdapter = new InvoiceHistoryAdapter(this);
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
    }

    private void loadTenantData() {
        long userId = sessionManager.getUserId();
        if (userId <= 0) return;

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            currentTenant = db.userDao().getUserById(userId);
            if (currentTenant == null) return;

            Long roomId = currentTenant.getRoomId();

            if (roomId == null || roomId <= 0) {
                // State 1: No room
                currentRoom = null;
                currentContract = null;
                User owner = db.userDao().getFirstOwner();

                runOnUiThread(() -> {
                    sessionManager.updateRoomId(null);
                    layoutNoRoom.setVisibility(View.VISIBLE);
                    layoutHasRoom.setVisibility(View.GONE);
                    btnLeaveRoomTenant.setVisibility(View.GONE);

                    if (owner != null && owner.getBoardingHouseName() != null) {
                        tvTenantBoardingHouse.setText(owner.getBoardingHouseName());
                    } else {
                        tvTenantBoardingHouse.setText("Khu trọ");
                    }
                });
            } else {
                // State 2: Has room
                currentRoom = db.roomDao().getRoomById(roomId);
                currentContract = db.contractDao().getActiveContractByRoom(roomId);
                List<Invoice> invoices = db.invoiceDao().getInvoicesByRoom(roomId);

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
                    layoutHasRoom.setVisibility(View.VISIBLE);
                    btnLeaveRoomTenant.setVisibility(View.VISIBLE);

                    if (finalOwner != null && finalOwner.getBoardingHouseName() != null) {
                        tvTenantBoardingHouse.setText(finalOwner.getBoardingHouseName());
                    }

                    bindRoomData();
                    bindContractData();
                    bindInvoicesData(invoices, map);
                });
            }
        });
    }

    private void bindRoomData() {
        if (currentRoom == null) return;

        tvTenantRoomNumber.setText("Phòng " + currentRoom.getRoomNumber());
        tvTenantRoomPrice.setText("Giá thuê cơ bản: " + df.format(currentRoom.getBasePrice()) + " đ/tháng");

        String rates = String.format(Locale.getDefault(),
                "⚡ Điện: %s đ/kWh | 💧 Nước: %s đ/khối\n📶 Wifi: %s đ/tháng | 🗑️ Rác: %s đ/tháng",
                df.format(currentRoom.getElecUnitPrice()),
                df.format(currentRoom.getWaterUnitPrice()),
                df.format(currentRoom.getWifiFee()),
                df.format(currentRoom.getGarbageFee()));
        tvTenantUtilityRates.setText(rates);

        tvTenantBikeFee.setText("🛵 Phí xe: " + df.format(currentRoom.getBikeUnitPrice()) + " đ/xe/tháng");
        tvTenantBikeCount.setText(currentRoom.getCurrentBikeCount() + " xe đăng ký");
    }

    private void bindContractData() {
        if (currentContract != null) {
            tvTenantContractPeriod.setText(sdf.format(new Date(currentContract.getStartDate())) + " - " + sdf.format(new Date(currentContract.getEndDate())));
            tvTenantContractDeposit.setText(df.format(currentContract.getDepositAmount()) + " đ");

            long now = System.currentTimeMillis();
            long remainingMs = currentContract.getEndDate() - now;
            long remainingDays = remainingMs / (24L * 60 * 60 * 1000L);

            if (remainingDays < 0) {
                tvTenantDaysRemaining.setText("⚠️ Đã quá hạn hợp đồng " + Math.abs(remainingDays) + " ngày!");
                tvTenantDaysRemaining.setBackgroundColor(ContextCompat.getColor(this, R.color.status_unpaid_bg));
                tvTenantDaysRemaining.setTextColor(ContextCompat.getColor(this, R.color.status_unpaid));
            } else if (remainingDays <= 15) {
                tvTenantDaysRemaining.setText("⚠️ Sắp hết hạn! Còn " + remainingDays + " ngày");
                tvTenantDaysRemaining.setBackgroundColor(0xFFFEF3C7);
                tvTenantDaysRemaining.setTextColor(0xFFB45309);
            } else {
                tvTenantDaysRemaining.setText("⏳ Hạn hợp đồng: Còn " + remainingDays + " ngày");
                tvTenantDaysRemaining.setBackgroundColor(0xFFEFF6FF);
                tvTenantDaysRemaining.setTextColor(ContextCompat.getColor(this, R.color.primary));
            }
        } else {
            tvTenantContractPeriod.setText("Chưa có hợp đồng chính thức");
            tvTenantContractDeposit.setText("0 đ");
            tvTenantDaysRemaining.setText("⏳ Chưa xác định hạn");
            tvTenantDaysRemaining.setBackgroundColor(0xFFF1F5F9);
            tvTenantDaysRemaining.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        }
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

        // Chặn quét QR đè lên phòng đang có người ở
        if (!"TRONG".equalsIgnoreCase(room.getStatus())) {
            new AlertDialog.Builder(TenantMainActivity.this)
                    .setTitle("Phòng đã có người ở")
                    .setMessage("Phòng này hiện đã có người thuê. Vui lòng liên hệ chủ trọ để lấy mã phòng trống!")
                    .setPositiveButton("Đã hiểu", null)
                    .show();
            return;
        }

        processJoinRoom(room);
    }

    private void processJoinRoom(Room room) {
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            long userId = sessionManager.getUserId();
            User user = db.userDao().getUserById(userId);

            long ownerId = room.getOwnerId();
            if (user != null) {
                user.setRoomId(room.getId());
                db.userDao().update(user);
                FirestoreSyncManager.getInstance(TenantMainActivity.this).syncUser(user);
            }

            // Update room status and regenerate QR join token immediately
            room.setStatus("DANG_THUE");
            String cleanNum = room.getRoomNumber() != null ? room.getRoomNumber().replaceAll("[^a-zA-Z0-9]", "") : "";
            String newToken = "JOIN" + cleanNum + "_" + (1000 + new Random().nextInt(9000));
            room.setQrJoinToken(newToken);
            db.roomDao().update(room);
            FirestoreSyncManager.getInstance(TenantMainActivity.this).syncRoom(room);

            // Check / create active contract
            Contract activeContract = db.contractDao().getActiveContractByRoom(room.getId());
            if (activeContract == null) {
                long now = System.currentTimeMillis();
                long sixMonthsLater = now + (180L * 24 * 60 * 60 * 1000);
                long newContractId = System.currentTimeMillis();
                Contract newContract = new Contract(
                        ownerId,
                        room.getId(),
                        userId,
                        now,
                        sixMonthsLater,
                        room.getBasePrice(),
                        true
                );
                newContract.setId(newContractId);
                db.contractDao().insert(newContract);
                FirestoreSyncManager.getInstance(TenantMainActivity.this).syncContract(newContract);
            } else {
                if (activeContract.getOwnerId() <= 0) {
                    activeContract.setOwnerId(ownerId);
                    db.contractDao().update(activeContract);
                }
                FirestoreSyncManager.getInstance(TenantMainActivity.this).syncContract(activeContract);
            }

            sessionManager.updateRoomId(room.getId());

            runOnUiThread(() -> {
                Toast.makeText(TenantMainActivity.this,
                        "Nhận phòng " + room.getRoomNumber() + " thành công!",
                        Toast.LENGTH_SHORT).show();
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

                        // Regenerate token & set status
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

                        sessionManager.updateRoomId(null);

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
