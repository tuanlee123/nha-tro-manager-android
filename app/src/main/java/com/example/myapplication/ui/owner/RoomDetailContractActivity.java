package com.example.myapplication.ui.owner;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.myapplication.R;
import com.example.myapplication.data.FirestoreSyncManager;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.Contract;
import com.example.myapplication.data.entity.Invoice;
import com.example.myapplication.data.entity.Room;
import com.example.myapplication.data.entity.User;
import com.example.myapplication.ui.invoice.CreateInvoiceActivity;
import com.example.myapplication.ui.invoice.InvoiceDetailActivity;
import com.example.myapplication.utils.OwnerBottomNavHelper;
import com.google.android.material.button.MaterialButton;
import com.google.zxing.BarcodeFormat;
import com.journeyapps.barcodescanner.BarcodeEncoder;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

public class RoomDetailContractActivity extends AppCompatActivity {

    public static final String EXTRA_ROOM_ID = "EXTRA_ROOM_ID";

    private ImageButton btnBackDetail;
    private TextView tvDetailTitle;
    private TextView tvDetailRoomPrice;
    private TextView tvDetailRoomStatus;
    private MaterialButton btnEditRoomDetail;
    private MaterialButton btnDeleteRoomDetail;

    // Card 1: QR
    private ImageView ivRoomQrCode;
    private TextView tvDetailQrToken;
    private MaterialButton btnRefreshQr;

    // Card 2: Vacant State & Tenants
    private TextView tvTenantOccupancyCount;
    private LinearLayout layoutVacantState;

    // Card 2: Occupied State
    private LinearLayout layoutOccupiedState;
    private LinearLayout layoutTenantsList;
    private MaterialButton btnLiquidateContract;

    // Card 3: Invoices
    private LinearLayout layoutInvoiceSummary;
    private TextView tvDetailInvoiceMonth;
    private TextView tvDetailInvoiceStatus;
    private TextView tvDetailInvoiceTotal;
    private TextView tvNoInvoiceSummary;
    private MaterialButton btnGoCreateInvoice;
    private MaterialButton btnViewPaidInvoices;
    private MaterialButton btnViewLatestInvoice;

    private AppDatabase db;
    private long roomId = -1L;
    private Room room;
    private Contract activeContract;
    private User currentTenant;
    private List<User> roomTenants;
    private Invoice latestInvoice;

    private final DecimalFormat df = new DecimalFormat("#,###");
    private final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
    private final SimpleDateFormat sdfDateTime = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());

    private final FirestoreSyncManager.OnSyncChangeListener syncChangeListener = this::loadRoomAndContractData;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_room_detail_contract);

        db = AppDatabase.getInstance(this);
        roomId = getIntent().getLongExtra(EXTRA_ROOM_ID, -1L);

        if (roomId <= 0) {
            Toast.makeText(this, "Không tìm thấy phòng!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        OwnerBottomNavHelper.setup(this, R.id.nav_rooms);
        setupListeners();
        loadRoomAndContractData();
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
        OwnerBottomNavHelper.setup(this, R.id.nav_rooms);
        if (roomId > 0) {
            loadRoomAndContractData();
        }
    }

    private void initViews() {
        btnBackDetail = findViewById(R.id.btnBackDetail);
        tvDetailTitle = findViewById(R.id.tvDetailTitle);
        tvDetailRoomPrice = findViewById(R.id.tvDetailRoomPrice);
        tvDetailRoomStatus = findViewById(R.id.tvDetailRoomStatus);
        btnEditRoomDetail = findViewById(R.id.btnEditRoomDetail);
        btnDeleteRoomDetail = findViewById(R.id.btnDeleteRoomDetail);

        ivRoomQrCode = findViewById(R.id.ivRoomQrCode);
        tvDetailQrToken = findViewById(R.id.tvDetailQrToken);
        btnRefreshQr = findViewById(R.id.btnRefreshQr);

        tvTenantOccupancyCount = findViewById(R.id.tvTenantOccupancyCount);
        layoutVacantState = findViewById(R.id.layoutVacantState);

        layoutOccupiedState = findViewById(R.id.layoutOccupiedState);
        layoutTenantsList = findViewById(R.id.layoutTenantsList);
        btnLiquidateContract = findViewById(R.id.btnLiquidateContract);

        layoutInvoiceSummary = findViewById(R.id.layoutInvoiceSummary);
        tvDetailInvoiceMonth = findViewById(R.id.tvDetailInvoiceMonth);
        tvDetailInvoiceStatus = findViewById(R.id.tvDetailInvoiceStatus);
        tvDetailInvoiceTotal = findViewById(R.id.tvDetailInvoiceTotal);
        tvNoInvoiceSummary = findViewById(R.id.tvNoInvoiceSummary);
        btnGoCreateInvoice = findViewById(R.id.btnGoCreateInvoice);
        btnViewPaidInvoices = findViewById(R.id.btnViewPaidInvoices);
        btnViewLatestInvoice = findViewById(R.id.btnViewLatestInvoice);
    }

    private void setupListeners() {
        btnBackDetail.setOnClickListener(v -> finish());

        btnEditRoomDetail.setOnClickListener(v -> {
            Intent intent = new Intent(this, RoomFormActivity.class);
            intent.putExtra(RoomFormActivity.EXTRA_ROOM_ID, roomId);
            startActivity(intent);
        });

        btnDeleteRoomDetail.setOnClickListener(v -> confirmDeleteRoom());
        btnRefreshQr.setOnClickListener(v -> confirmRefreshQr());
        btnLiquidateContract.setOnClickListener(v -> confirmLiquidateContract());

        btnGoCreateInvoice.setOnClickListener(v -> {
            Intent intent = new Intent(this, CreateInvoiceActivity.class);
            intent.putExtra(CreateInvoiceActivity.EXTRA_ROOM_ID, roomId);
            startActivity(intent);
        });

        btnViewPaidInvoices.setOnClickListener(v -> showPaidInvoicesDialog());

        btnViewLatestInvoice.setOnClickListener(v -> {
            if (latestInvoice != null) {
                Intent intent = new Intent(this, InvoiceDetailActivity.class);
                intent.putExtra(InvoiceDetailActivity.EXTRA_INVOICE_ID, latestInvoice.getId());
                startActivity(intent);
            } else {
                Toast.makeText(this, "Chưa có hóa đơn nào cho phòng này!", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadRoomAndContractData() {
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            room = db.roomDao().getRoomById(roomId);
            if (room == null) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "Phòng không tồn tại!", Toast.LENGTH_SHORT).show();
                    finish();
                });
                return;
            }

            activeContract = db.contractDao().getActiveContractByRoom(roomId);
            currentTenant = null;
            if (activeContract != null) {
                currentTenant = db.userDao().getUserById(activeContract.getTenantId());
            }
            roomTenants = db.userDao().getTenantsByRoom(roomId);

            latestInvoice = db.invoiceDao().getLatestInvoiceByRoom(roomId);

            runOnUiThread(this::bindDataToViews);
        });
    }

    private void bindDataToViews() {
        if (room == null) return;

        tvDetailTitle.setText("Chi Tiết Phòng " + room.getRoomNumber());
        tvDetailRoomPrice.setText("Giá thuê: " + df.format(room.getBasePrice()) + " đ/tháng");

        List<User> displayTenants = new ArrayList<>();
        if (roomTenants != null && !roomTenants.isEmpty()) {
            displayTenants.addAll(roomTenants);
        } else if (currentTenant != null) {
            displayTenants.add(currentTenant);
        }

        boolean isOccupied = "DANG_THUE".equals(room.getStatus());
        tvTenantOccupancyCount.setText(displayTenants.size() + " người");

        if (isOccupied) {
            tvDetailRoomStatus.setText("ĐANG THUÊ");
            tvDetailRoomStatus.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_badge_paid));
            tvDetailRoomStatus.setTextColor(ContextCompat.getColor(this, R.color.black));
            layoutVacantState.setVisibility(View.GONE);
            layoutOccupiedState.setVisibility(View.VISIBLE);
        } else {
            tvDetailRoomStatus.setText("TRỐNG");
            tvDetailRoomStatus.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_badge_vacant));
            tvDetailRoomStatus.setTextColor(ContextCompat.getColor(this, R.color.black));
            layoutVacantState.setVisibility(View.VISIBLE);
            layoutOccupiedState.setVisibility(View.GONE);
        }

        // Render QR Code
        String token = room.getQrJoinToken();
        tvDetailQrToken.setText(token != null ? token : "—");
        renderQrCodeBitmap(token);

        // Bind Occupied Data: Detailed list of all tenants in room
        if (isOccupied) {
            renderTenantsList(displayTenants);
        }

        // Bind Invoice Summary
        if (latestInvoice != null) {
            layoutInvoiceSummary.setVisibility(View.VISIBLE);
            tvNoInvoiceSummary.setVisibility(View.GONE);

            tvDetailInvoiceMonth.setText(String.format(Locale.getDefault(),
                    "Hóa đơn gần nhất: T%02d/%d", latestInvoice.getMonth(), latestInvoice.getYear()));
            tvDetailInvoiceTotal.setText("Tổng cộng: " + df.format(latestInvoice.getTotalAmount()) + " đ");

            if (latestInvoice.isPaid()) {
                tvDetailInvoiceStatus.setText("ĐÃ THU");
                tvDetailInvoiceStatus.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_badge_paid));
            } else {
                tvDetailInvoiceStatus.setText("CHƯA THU");
                tvDetailInvoiceStatus.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_badge_unpaid));
            }
            tvDetailInvoiceStatus.setTextColor(ContextCompat.getColor(this, R.color.black));
        } else {
            layoutInvoiceSummary.setVisibility(View.GONE);
            tvNoInvoiceSummary.setVisibility(View.VISIBLE);
        }
    }

    private void renderTenantsList(List<User> tenants) {
        layoutTenantsList.removeAllViews();
        if (tenants == null || tenants.isEmpty()) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("Chưa có thành viên nào trong phòng");
            tvEmpty.setTextColor(ContextCompat.getColor(this, R.color.gray_text));
            tvEmpty.setTextSize(14f);
            layoutTenantsList.addView(tvEmpty);
            return;
        }

        String joinedDateStr = (activeContract != null && activeContract.getStartDate() > 0)
                ? sdf.format(new Date(activeContract.getStartDate()))
                : "Chưa cập nhật";

        LayoutInflater inflater = LayoutInflater.from(this);

        for (int i = 0; i < tenants.size(); i++) {
            User tenant = tenants.get(i);
            View itemView = inflater.inflate(R.layout.item_room_tenant, layoutTenantsList, false);

            TextView tvTenantIndex = itemView.findViewById(R.id.tvTenantIndex);
            TextView tvTenantFullName = itemView.findViewById(R.id.tvTenantFullName);
            TextView tvTenantPhone = itemView.findViewById(R.id.tvTenantPhone);
            TextView tvTenantIdCard = itemView.findViewById(R.id.tvTenantIdCard);
            TextView tvTenantJoinDate = itemView.findViewById(R.id.tvTenantJoinDate);
            MaterialButton btnKickTenant = itemView.findViewById(R.id.btnKickTenant);

            tvTenantIndex.setText("Thành viên #" + (i + 1));
            tvTenantFullName.setText(!TextUtils.isEmpty(tenant.getFullName()) ? tenant.getFullName() : "Chưa cập nhật");
            tvTenantPhone.setText(!TextUtils.isEmpty(tenant.getPhone()) ? tenant.getPhone() : "Chưa cập nhật");
            tvTenantIdCard.setText(!TextUtils.isEmpty(tenant.getIdCard()) ? tenant.getIdCard() : "Chưa cập nhật");
            tvTenantJoinDate.setText(joinedDateStr);

            btnKickTenant.setOnClickListener(v -> confirmKickTenant(tenant));

            layoutTenantsList.addView(itemView);
        }
    }

    private void confirmDeleteRoom() {
        if (room == null) return;
        boolean isOccupied = "DANG_THUE".equals(room.getStatus());
        if (isOccupied) {
            new AlertDialog.Builder(this)
                    .setTitle("Không thể xóa phòng")
                    .setMessage("Phòng " + room.getRoomNumber() + " đang có người thuê. Vui lòng bấm \"THANH LÝ / TRẢ PHÒNG\" trước khi xóa phòng!")
                    .setPositiveButton("Đã hiểu", null)
                    .show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Xác nhận xóa phòng")
                .setMessage("Bạn có chắc chắn muốn xóa phòng " + room.getRoomNumber() + " không?")
                .setPositiveButton("Xóa phòng", (dialog, which) -> {
                    AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                        User pendingTenant = db.userDao().getPendingTenantByRoomId(room.getId());
                        if (pendingTenant != null) {
                            pendingTenant.setPendingRoomId(null);
                            db.userDao().update(pendingTenant);
                            FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncUser(pendingTenant);
                        }

                        List<Contract> contracts = db.contractDao().getContractsByRoom(room.getId());
                        if (contracts != null) {
                            for (Contract c : contracts) {
                                FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).deleteContract(c.getId());
                            }
                        }
                        db.contractDao().deleteByRoomId(room.getId());

                        List<Invoice> invoices = db.invoiceDao().getInvoicesByRoom(room.getId());
                        if (invoices != null) {
                            for (Invoice inv : invoices) {
                                FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).deleteInvoice(inv.getId());
                            }
                        }
                        db.invoiceDao().deleteByRoomId(room.getId());

                        db.roomDao().delete(room);
                        FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).deleteRoom(room.getId());

                        runOnUiThread(() -> {
                            Toast.makeText(this, "Đã xóa phòng " + room.getRoomNumber(), Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showPaidInvoicesDialog() {
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            List<Invoice> allRoomInvoices = db.invoiceDao().getInvoicesByRoom(roomId);
            List<Invoice> paidInvoices = new ArrayList<>();
            if (allRoomInvoices != null) {
                for (Invoice inv : allRoomInvoices) {
                    if (!inv.isPaid()) continue;
                    if (activeContract != null) {
                        if (inv.getContractId() == 0L || inv.getContractId() == activeContract.getId()) {
                            paidInvoices.add(inv);
                        }
                    } else {
                        paidInvoices.add(inv);
                    }
                }
            }

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;

                if (paidInvoices.isEmpty()) {
                    new AlertDialog.Builder(this)
                            .setTitle("Danh sách hóa đơn đã thanh toán")
                            .setMessage("Phòng/hợp đồng hiện tại chưa có hóa đơn nào đã thanh toán thành công.")
                            .setPositiveButton("Đóng", null)
                            .show();
                    return;
                }

                float density = getResources().getDisplayMetrics().density;
                int pad = Math.round(16 * density);
                int itemPad = Math.round(12 * density);
                int itemGap = Math.round(8 * density);

                ScrollView scrollView = new ScrollView(this);
                LinearLayout container = new LinearLayout(this);
                container.setOrientation(LinearLayout.VERTICAL);
                container.setPadding(pad, itemGap, pad, itemGap);
                scrollView.addView(container);

                AlertDialog dialog = new AlertDialog.Builder(this)
                        .setTitle("Hóa đơn đã thanh toán (" + paidInvoices.size() + ")")
                        .setView(scrollView)
                        .setNegativeButton("Đóng", null)
                        .create();

                for (Invoice inv : paidInvoices) {
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_input_border));
                    row.setPadding(itemPad, itemPad, itemPad, itemPad);

                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );
                    lp.bottomMargin = itemGap;
                    row.setLayoutParams(lp);

                    TextView tvPeriod = new TextView(this);
                    String periodText = String.format(Locale.getDefault(), "Tháng %02d/%d", inv.getMonth(), inv.getYear());
                    if (!TextUtils.isEmpty(inv.getBillingFromDate()) && !TextUtils.isEmpty(inv.getBillingToDate())) {
                        periodText += " (" + inv.getBillingFromDate() + " - " + inv.getBillingToDate() + ")";
                    }
                    tvPeriod.setText(periodText);
                    tvPeriod.setTextColor(ContextCompat.getColor(this, R.color.black));
                    tvPeriod.setTextSize(14f);
                    tvPeriod.setTypeface(null, Typeface.BOLD);
                    row.addView(tvPeriod);

                    TextView tvPaidDate = new TextView(this);
                    String paidDateStr = inv.getPaidAt() > 0
                            ? "Đã thu: " + sdfDateTime.format(new Date(inv.getPaidAt()))
                            : "Đã thanh toán";
                    tvPaidDate.setText(paidDateStr);
                    tvPaidDate.setTextColor(ContextCompat.getColor(this, R.color.gray_text));
                    tvPaidDate.setTextSize(12f);
                    row.addView(tvPaidDate);

                    TextView tvTotal = new TextView(this);
                    tvTotal.setText("Tổng tiền: " + df.format(inv.getTotalAmount()) + " đ");
                    tvTotal.setTextColor(ContextCompat.getColor(this, R.color.black));
                    tvTotal.setTextSize(14f);
                    tvTotal.setTypeface(null, Typeface.BOLD);
                    row.addView(tvTotal);

                    row.setOnClickListener(v -> {
                        dialog.dismiss();
                        Intent intent = new Intent(RoomDetailContractActivity.this, InvoiceDetailActivity.class);
                        intent.putExtra(InvoiceDetailActivity.EXTRA_INVOICE_ID, inv.getId());
                        startActivity(intent);
                    });

                    container.addView(row);
                }

                dialog.show();
            });
        });
    }

    private void renderQrCodeBitmap(String token) {
        if (token == null || token.trim().isEmpty()) {
            ivRoomQrCode.setImageBitmap(null);
            return;
        }

        try {
            BarcodeEncoder barcodeEncoder = new BarcodeEncoder();
            Bitmap bitmap = barcodeEncoder.encodeBitmap(token, BarcodeFormat.QR_CODE, 400, 400);
            ivRoomQrCode.setImageBitmap(bitmap);
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Không thể tạo ảnh QR: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmRefreshQr() {
        new AlertDialog.Builder(this)
                .setTitle("Đổi mã QR mới")
                .setMessage("Bạn có chắc chắn muốn đổi mã QR và Token cho phòng này? Khách mới sẽ cần mã mới này để quét vào phòng.")
                .setPositiveButton("Đổi mã", (dialog, which) -> {
                    String cleanNum = room.getRoomNumber().replaceAll("[^a-zA-Z0-9]", "");
                    String newToken = "JOIN" + cleanNum + "_" + (1000 + new Random().nextInt(9000));
                    room.setQrJoinToken(newToken);

                    AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                        db.roomDao().update(room);
                        FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncRoom(room);
                        runOnUiThread(() -> {
                            tvDetailQrToken.setText(newToken);
                            renderQrCodeBitmap(newToken);
                            Toast.makeText(this, "Đã cập nhật mã QR mới: " + newToken, Toast.LENGTH_SHORT).show();
                        });
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void confirmKickTenant(User tenant) {
        if (tenant == null || room == null) return;
        String tenantName = !TextUtils.isEmpty(tenant.getFullName()) ? tenant.getFullName() : "thành viên";

        new AlertDialog.Builder(this)
                .setTitle("Mời rời khỏi phòng")
                .setMessage("Xác nhận mời " + tenantName + " rời khỏi phòng này?")
                .setPositiveButton("Xác nhận", (dialog, which) -> {
                    AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                        tenant.setRoomId(null);
                        tenant.setPendingRoomId(null);
                        tenant.setJoinedAt(0L);
                        db.userDao().update(tenant);
                        FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncUser(tenant);

                        String title = "Mời rời khỏi phòng";
                        String message = "Chủ trọ đã mời bạn rời khỏi Phòng " + room.getRoomNumber() + ".";
                        FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).sendNotificationToTenant(
                                tenant.getId(),
                                room.getId(),
                                title,
                                message,
                                "ROOM_KICKED"
                        );

                        List<User> remainingTenants = db.userDao().getTenantsByRoom(room.getId());
                        if (remainingTenants == null || remainingTenants.isEmpty()) {
                            if (activeContract != null) {
                                activeContract.setActive(false);
                                db.contractDao().update(activeContract);
                                FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncContract(activeContract);
                            }

                            String cleanNum = room.getRoomNumber() != null ? room.getRoomNumber().replaceAll("[^a-zA-Z0-9]", "") : "";
                            String newToken = "JOIN" + cleanNum + "_" + (1000 + new Random().nextInt(9000));
                            room.setStatus("TRONG");
                            room.setCurrentBikeCount(0);
                            room.setQrJoinToken(newToken);
                            db.roomDao().update(room);
                            FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncRoom(room);
                        }

                        runOnUiThread(() -> {
                            Toast.makeText(this, "Đã mời " + tenantName + " rời khỏi phòng!", Toast.LENGTH_SHORT).show();
                            loadRoomAndContractData();
                        });
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void confirmLiquidateContract() {
        new AlertDialog.Builder(this)
                .setTitle("Thanh lý & Trả phòng")
                .setMessage("Bạn có chắc chắn muốn thanh lý hợp đồng và trả phòng " + room.getRoomNumber() + "? Trạng thái phòng sẽ chuyển về TRỐNG và mã QR nhận phòng sẽ được tự động đổi mới.")
                .setPositiveButton("Xác nhận trả phòng", (dialog, which) -> {
                    AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                        if (activeContract != null) {
                            activeContract.setActive(false);
                            db.contractDao().update(activeContract);
                            FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncContract(activeContract);
                        }

                        Set<Long> unassignedIds = new HashSet<>();
                        List<User> tenantsInRoom = db.userDao().getTenantsByRoom(room.getId());
                        if (tenantsInRoom != null) {
                            for (User t : tenantsInRoom) {
                                t.setRoomId(null);
                                t.setPendingRoomId(null);
                                t.setJoinedAt(0L);
                                db.userDao().update(t);
                                FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncUser(t);
                                unassignedIds.add(t.getId());
                            }
                        }
                        if (currentTenant != null && !unassignedIds.contains(currentTenant.getId())) {
                            currentTenant.setRoomId(null);
                            currentTenant.setPendingRoomId(null);
                            currentTenant.setJoinedAt(0L);
                            db.userDao().update(currentTenant);
                            FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncUser(currentTenant);
                        }

                        String cleanNum = room.getRoomNumber() != null ? room.getRoomNumber().replaceAll("[^a-zA-Z0-9]", "") : "";
                        String newToken = "JOIN" + cleanNum + "_" + (1000 + new Random().nextInt(9000));
                        room.setStatus("TRONG");
                        room.setCurrentBikeCount(0);
                        room.setQrJoinToken(newToken);
                        db.roomDao().update(room);
                        FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncRoom(room);

                        runOnUiThread(() -> {
                            Toast.makeText(this, "Đã thanh lý hợp đồng và trả phòng thành công!", Toast.LENGTH_SHORT).show();
                            loadRoomAndContractData();
                        });
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}
