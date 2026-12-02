package com.example.myapplication.ui.owner;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatSpinner;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.example.myapplication.R;
import com.example.myapplication.data.FirestoreSyncManager;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.Contract;
import com.example.myapplication.data.entity.Invoice;
import com.example.myapplication.data.entity.Room;
import com.example.myapplication.data.entity.User;
import com.example.myapplication.ui.auth.LoginActivity;
import com.example.myapplication.ui.invoice.InvoiceDetailActivity;
import com.example.myapplication.utils.SessionManager;
import com.example.myapplication.worker.ContractReminderWorker;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class OwnerMainActivity extends AppCompatActivity implements RoomAdapter.OnRoomActionListener {

    private TextView tvOwnerName;
    private TextView tvBoardingHouseName;
    private Button btnLogoutOwner;
    private Button btnRevenueStats;
    private Button btnConfigVietQr;
    private User currentOwner;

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
    private ExtendedFloatingActionButton fabAddRoom;

    private AppDatabase db;
    private SessionManager sessionManager;
    private RoomAdapter adapter;

    private final List<RoomAdapter.RoomItem> allRoomItems = new ArrayList<>();
    private int currentFilterId = R.id.chipAll;
    private final DecimalFormat df = new DecimalFormat("#,###");

    private final FirestoreSyncManager.OnSyncChangeListener syncChangeListener = this::loadOwnerAndRoomData;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_owner_main);

        db = AppDatabase.getInstance(this);
        sessionManager = new SessionManager(this);

        initViews();
        setupRecyclerView();
        setupListeners();
        checkNotificationPermission();
        schedulePeriodicContractReminder();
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
    }

    private void initViews() {
        tvOwnerName = findViewById(R.id.tvOwnerName);
        tvBoardingHouseName = findViewById(R.id.tvBoardingHouseName);
        btnLogoutOwner = findViewById(R.id.btnLogoutOwner);
        btnRevenueStats = findViewById(R.id.btnRevenueStats);
        btnConfigVietQr = findViewById(R.id.btnConfigVietQr);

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
        fabAddRoom = findViewById(R.id.fabAddRoom);

        tvOwnerName.setText("Xin chào, " + sessionManager.getFullName());
    }

    private void setupRecyclerView() {
        adapter = new RoomAdapter(this);
        rvRooms.setLayoutManager(new LinearLayoutManager(this));
        rvRooms.setAdapter(adapter);
    }

    private void setupListeners() {
        btnLogoutOwner.setOnClickListener(v -> {
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).stopListeningNotifications();
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).stopRealtimeSync();
            sessionManager.logout();
            Intent intent = new Intent(OwnerMainActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        btnRevenueStats.setOnClickListener(v -> {
            Intent intent = new Intent(OwnerMainActivity.this, RevenueStatsActivity.class);
            startActivity(intent);
        });

        btnConfigVietQr.setOnClickListener(v -> showConfigVietQrDialog());

        fabAddRoom.setOnClickListener(v -> {
            Intent intent = new Intent(OwnerMainActivity.this, RoomFormActivity.class);
            startActivity(intent);
        });

        chipGroupFilter.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == View.NO_ID) {
                chipAll.setChecked(true);
                currentFilterId = R.id.chipAll;
            } else {
                currentFilterId = checkedId;
            }
            applyFilter();
        });
    }

    private void loadOwnerAndRoomData() {
        long ownerId = sessionManager.getUserId();
        if (ownerId <= 0) return;
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User owner = db.userDao().getUserById(ownerId);
            List<Room> rooms = db.roomDao().getRoomsByOwner(ownerId);
            List<Long> debtRoomIds = db.invoiceDao().getRoomIdsWithUnpaidInvoicesByOwner(ownerId);
            Set<Long> debtSet = new HashSet<>();
            if (debtRoomIds != null) {
                debtSet.addAll(debtRoomIds);
            }

            // Build map of room -> tenant names + occupancy count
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
                    int maxT = r.getMaxTenants() > 0 ? r.getMaxTenants() : 4;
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
                        tenantNameMap.put(r.getId(), namesSb + " (" + count + "/" + maxT + " người)");
                    }
                }
            }

            // Build map of room -> pending tenant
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
                    boolean hasDebt = debtSet.contains(r.getId());
                    if (hasDebt) {
                        debtCount++;
                    }
                    if ("DANG_THUE".equals(r.getStatus())) {
                        occupiedCount++;
                    } else {
                        vacantCount++;
                    }
                    String tenantName = tenantNameMap.get(r.getId());
                    int maxT = r.getMaxTenants() > 0 ? r.getMaxTenants() : 4;
                    Integer countObj = occupantCountMap.get(r.getId());
                    int count = countObj != null ? countObj : 0;
                    User pendingTenant = (!"DANG_THUE".equals(r.getStatus()) || count < maxT)
                            ? pendingTenantMap.get(r.getId()) : null;
                    items.add(new RoomAdapter.RoomItem(r, tenantName, hasDebt, pendingTenant));
                }
            }

            final int finalTotal = rooms != null ? rooms.size() : 0;
            final int finalVacant = vacantCount;
            final int finalOccupied = occupiedCount;
            final int finalDebt = debtCount;

            runOnUiThread(() -> {
                currentOwner = owner;
                if (owner != null && owner.getBoardingHouseName() != null) {
                    tvBoardingHouseName.setText("Khu trọ: " + owner.getBoardingHouseName());
                }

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
                applyFilter();
            });
        });
    }

    private void applyFilter() {
        List<RoomAdapter.RoomItem> filtered = new ArrayList<>();
        for (RoomAdapter.RoomItem item : allRoomItems) {
            if (currentFilterId == R.id.chipVacant) {
                if (!"DANG_THUE".equals(item.room.getStatus())) {
                    filtered.add(item);
                }
            } else if (currentFilterId == R.id.chipOccupied) {
                if ("DANG_THUE".equals(item.room.getStatus())) {
                    filtered.add(item);
                }
            } else if (currentFilterId == R.id.chipDebt) {
                if (item.hasDebt) {
                    filtered.add(item);
                }
            } else {
                // All
                filtered.add(item);
            }
        }

        adapter.setData(filtered);
        if (filtered.isEmpty()) {
            tvEmptyRooms.setVisibility(View.VISIBLE);
            rvRooms.setVisibility(View.GONE);
        } else {
            tvEmptyRooms.setVisibility(View.GONE);
            rvRooms.setVisibility(View.VISIBLE);
        }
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

    private void showConfigVietQrDialog() {
        if (currentOwner == null) {
            long ownerId = sessionManager.getUserId();
            AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                User u = db.userDao().getUserById(ownerId);
                runOnUiThread(() -> {
                    currentOwner = u;
                    openConfigVietQrDialogActual();
                });
            });
        } else {
            openConfigVietQrDialogActual();
        }
    }

    private void openConfigVietQrDialogActual() {
        if (isFinishing() || isDestroyed()) return;

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_config_vietqr, null);
        TextInputEditText etBoardingHouseName = dialogView.findViewById(R.id.etDialogBoardingHouseName);
        AppCompatSpinner spBank = dialogView.findViewById(R.id.spDialogBank);
        TextInputEditText etBankAccountNo = dialogView.findViewById(R.id.etDialogBankAccountNo);
        TextInputEditText etBankAccountName = dialogView.findViewById(R.id.etDialogBankAccountName);

        List<BankItem> bankList = new ArrayList<>();
        bankList.add(new BankItem("MB Bank", "970422"));
        bankList.add(new BankItem("Vietcombank", "970436"));
        bankList.add(new BankItem("Techcombank", "970407"));
        bankList.add(new BankItem("BIDV", "970418"));
        bankList.add(new BankItem("VietinBank", "970415"));
        bankList.add(new BankItem("Agribank", "970405"));
        bankList.add(new BankItem("ACB", "970416"));
        bankList.add(new BankItem("VPBank", "970432"));

        ArrayAdapter<BankItem> bankAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, bankList);
        spBank.setAdapter(bankAdapter);

        // Pre-fill existing data
        if (currentOwner != null) {
            if (!TextUtils.isEmpty(currentOwner.getBoardingHouseName())) {
                etBoardingHouseName.setText(currentOwner.getBoardingHouseName());
            }
            if (!TextUtils.isEmpty(currentOwner.getBankAccountNo())) {
                etBankAccountNo.setText(currentOwner.getBankAccountNo());
            }
            if (!TextUtils.isEmpty(currentOwner.getBankAccountName())) {
                etBankAccountName.setText(currentOwner.getBankAccountName());
            }
            if (!TextUtils.isEmpty(currentOwner.getBankBin())) {
                for (int i = 0; i < bankList.size(); i++) {
                    if (bankList.get(i).bin.equals(currentOwner.getBankBin())) {
                        spBank.setSelection(i);
                        break;
                    }
                }
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setPositiveButton("Lưu cấu hình", null)
                .setNegativeButton("Hủy", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btnSave.setOnClickListener(v -> {
                String bName = etBoardingHouseName.getText() != null ? etBoardingHouseName.getText().toString().trim() : "";
                String accNo = etBankAccountNo.getText() != null ? etBankAccountNo.getText().toString().trim() : "";
                String accName = etBankAccountName.getText() != null ? etBankAccountName.getText().toString().trim() : "";

                if (TextUtils.isEmpty(bName)) {
                    etBoardingHouseName.setError("Vui lòng nhập tên khu trọ");
                    etBoardingHouseName.requestFocus();
                    return;
                }
                if (TextUtils.isEmpty(accNo)) {
                    etBankAccountNo.setError("Vui lòng nhập số tài khoản ngân hàng");
                    etBankAccountNo.requestFocus();
                    return;
                }
                if (TextUtils.isEmpty(accName)) {
                    etBankAccountName.setError("Vui lòng nhập tên chủ tài khoản");
                    etBankAccountName.requestFocus();
                    return;
                }

                BankItem selectedBank = (BankItem) spBank.getSelectedItem();
                String bankBin = selectedBank != null ? selectedBank.bin : "970422";

                if (currentOwner != null) {
                    currentOwner.setBoardingHouseName(bName);
                    currentOwner.setBankBin(bankBin);
                    currentOwner.setBankAccountNo(accNo);
                    currentOwner.setBankAccountName(accName.toUpperCase(Locale.US));

                    AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                        db.userDao().update(currentOwner);
                        FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncUser(currentOwner);

                        runOnUiThread(() -> {
                            tvBoardingHouseName.setText("Khu trọ: " + currentOwner.getBoardingHouseName());
                            Toast.makeText(OwnerMainActivity.this,
                                    "Đã lưu cấu hình VietQR thành công!",
                                    Toast.LENGTH_SHORT).show();
                            dialog.dismiss();
                        });
                    });
                } else {
                    dialog.dismiss();
                }
            });
        });

        dialog.show();
    }

    @Override
    public void onRoomClick(Room room) {
        Intent intent = new Intent(this, RoomDetailContractActivity.class);
        intent.putExtra(RoomDetailContractActivity.EXTRA_ROOM_ID, room.getId());
        startActivity(intent);
    }

    @Override
    public void onEditClick(Room room) {
        Intent intent = new Intent(this, RoomFormActivity.class);
        intent.putExtra(RoomFormActivity.EXTRA_ROOM_ID, room.getId());
        startActivity(intent);
    }

    @Override
    public void onDebtClick(Room room) {
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            Invoice unpaid = db.invoiceDao().getLatestInvoiceByRoom(room.getId());
            if (unpaid != null) {
                runOnUiThread(() -> {
                    Intent intent = new Intent(this, InvoiceDetailActivity.class);
                    intent.putExtra(InvoiceDetailActivity.EXTRA_INVOICE_ID, unpaid.getId());
                    startActivity(intent);
                });
            } else {
                runOnUiThread(() -> {
                    Toast.makeText(this, "Không tìm thấy hóa đơn nợ cho phòng này!", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    @Override
    public void onRemindPayClick(Room room) {
        if (room == null) return;
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            Invoice unpaidInvoice = db.invoiceDao().getUnpaidInvoiceByRoom(room.getId());
            if (unpaidInvoice == null) {
                runOnUiThread(() -> Toast.makeText(this,
                        "Phòng này chưa có hóa đơn nợ. Hãy bấm 'Chốt điện nước' để tạo hóa đơn trước!",
                        Toast.LENGTH_SHORT).show());
                return;
            }

            Set<Long> targetTenantIds = new HashSet<>();
            StringBuilder namesSb = new StringBuilder();
            List<User> tenants = db.userDao().getTenantsByRoom(room.getId());
            if (tenants != null) {
                for (User t : tenants) {
                    if (t.getId() > 0) {
                        targetTenantIds.add(t.getId());
                        if (!TextUtils.isEmpty(t.getFullName())) {
                            if (namesSb.length() > 0) namesSb.append(", ");
                            namesSb.append(t.getFullName());
                        }
                    }
                }
            }

            Contract activeContract = db.contractDao().getActiveContractByRoom(room.getId());
            if (activeContract != null && activeContract.getTenantId() > 0) {
                if (targetTenantIds.add(activeContract.getTenantId())) {
                    User rep = db.userDao().getUserById(activeContract.getTenantId());
                    if (rep != null && !TextUtils.isEmpty(rep.getFullName())) {
                        if (namesSb.length() > 0) namesSb.append(", ");
                        namesSb.append(rep.getFullName());
                    }
                }
            }

            if (targetTenantIds.isEmpty()) {
                runOnUiThread(() -> Toast.makeText(this,
                        "Không tìm thấy thông tin khách thuê của phòng này!",
                        Toast.LENGTH_SHORT).show());
                return;
            }

            String title = "Nhắc thanh toán tiền Phòng " + room.getRoomNumber();
            String message = "Bạn có hóa đơn T" + unpaidInvoice.getMonth() + "/" + unpaidInvoice.getYear()
                    + " số tiền " + df.format(unpaidInvoice.getTotalAmount()) + " đ chưa thanh toán. Vui lòng mở app để quét mã VietQR!";

            for (Long targetTenantId : targetTenantIds) {
                FirestoreSyncManager.getInstance(OwnerMainActivity.this).sendNotificationToTenant(
                        targetTenantId,
                        room.getId(),
                        title,
                        message,
                        "PAYMENT_REMINDER"
                );
            }

            final String displayName = namesSb.length() > 0 ? namesSb.toString() : "khách thuê";
            runOnUiThread(() -> Toast.makeText(this,
                    "Đã gửi thông báo nhắc chuyển tiền tới " + displayName + "!",
                    Toast.LENGTH_SHORT).show());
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

            // 1. Assign tenant to room and clear pendingRoomId
            freshTenant.setRoomId(freshRoom.getId());
            freshTenant.setPendingRoomId(null);
            db.userDao().update(freshTenant);
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncUser(freshTenant);

            // 2. Update room status to DANG_THUE; only regenerate QR token when room is full
            freshRoom.setStatus("DANG_THUE");
            int newCount = currentCount + 1;
            if (newCount >= maxTenants) {
                String cleanNum = freshRoom.getRoomNumber() != null ? freshRoom.getRoomNumber().replaceAll("[^a-zA-Z0-9]", "") : "";
                String newToken = "JOIN" + cleanNum + "_" + (1000 + new Random().nextInt(9000));
                freshRoom.setQrJoinToken(newToken);
            }
            db.roomDao().update(freshRoom);
            FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncRoom(freshRoom);

            // 3. Create 6-month active Contract only if no active contract exists yet; roommates share the existing contract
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

            // 4. Send real-time approval notification to tenant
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

    @Override
    public void onDeleteClick(Room room) {
        boolean isOccupied = "DANG_THUE".equals(room.getStatus());
        String message = isOccupied
                ? "Phòng " + room.getRoomNumber() + " đang có người thuê. Xóa phòng sẽ hủy toàn bộ hợp đồng và hóa đơn liên quan. Bạn có chắc chắn muốn xóa không?"
                : "Bạn có chắc chắn muốn xóa phòng " + room.getRoomNumber() + " không?";

        new AlertDialog.Builder(this)
                .setTitle("Xác nhận xóa phòng")
                .setMessage(message)
                .setPositiveButton("Xóa phòng", (dialog, which) -> {
                    AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                        // Unassign tenants
                        List<User> tenants = db.userDao().getTenantsByRoom(room.getId());
                        if (tenants != null) {
                            for (User t : tenants) {
                                t.setRoomId(null);
                                db.userDao().update(t);
                                FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncUser(t);
                            }
                        }
                        // Clear pending tenant if any
                        User pendingTenant = db.userDao().getPendingTenantByRoomId(room.getId());
                        if (pendingTenant != null) {
                            pendingTenant.setPendingRoomId(null);
                            db.userDao().update(pendingTenant);
                            FirestoreSyncManager.getInstance(OwnerMainActivity.this).syncUser(pendingTenant);
                        }
                        // Delete contracts & invoices locally & on cloud
                        List<Contract> contracts = db.contractDao().getContractsByRoom(room.getId());
                        if (contracts != null) {
                            for (Contract c : contracts) {
                                FirestoreSyncManager.getInstance(OwnerMainActivity.this).deleteContract(c.getId());
                            }
                        }
                        db.contractDao().deleteByRoomId(room.getId());

                        List<Invoice> invoices = db.invoiceDao().getInvoicesByRoom(room.getId());
                        if (invoices != null) {
                            for (Invoice inv : invoices) {
                                FirestoreSyncManager.getInstance(OwnerMainActivity.this).deleteInvoice(inv.getId());
                            }
                        }
                        db.invoiceDao().deleteByRoomId(room.getId());

                        // Delete room locally & on cloud
                        db.roomDao().delete(room);
                        FirestoreSyncManager.getInstance(OwnerMainActivity.this).deleteRoom(room.getId());

                        runOnUiThread(() -> {
                            Toast.makeText(this, "Đã xóa phòng " + room.getRoomNumber(), Toast.LENGTH_SHORT).show();
                            loadOwnerAndRoomData();
                        });
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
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
}
