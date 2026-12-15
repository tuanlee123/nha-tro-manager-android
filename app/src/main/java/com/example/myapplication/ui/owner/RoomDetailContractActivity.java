package com.example.myapplication.ui.owner;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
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
import java.util.Calendar;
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
    private MaterialButton btnCreateContract;

    // Card 2: Occupied State
    private LinearLayout layoutOccupiedState;
    private LinearLayout layoutTenantsList;
    private TextView tvDetailStartDate;
    private TextView tvDetailEndDate;
    private TextView tvDetailDeposit;
    private TextView tvDetailDaysRemaining;
    private MaterialButton btnUpdateContract;
    private MaterialButton btnLiquidateContract;
    private MaterialButton btnRemindContractRenew;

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
        btnCreateContract = findViewById(R.id.btnCreateContract);

        layoutOccupiedState = findViewById(R.id.layoutOccupiedState);
        layoutTenantsList = findViewById(R.id.layoutTenantsList);
        tvDetailStartDate = findViewById(R.id.tvDetailStartDate);
        tvDetailEndDate = findViewById(R.id.tvDetailEndDate);
        tvDetailDeposit = findViewById(R.id.tvDetailDeposit);
        tvDetailDaysRemaining = findViewById(R.id.tvDetailDaysRemaining);
        btnUpdateContract = findViewById(R.id.btnUpdateContract);
        btnLiquidateContract = findViewById(R.id.btnLiquidateContract);
        btnRemindContractRenew = findViewById(R.id.btnRemindContractRenew);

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
        btnCreateContract.setOnClickListener(v -> showCreateContractDialog());
        btnUpdateContract.setOnClickListener(v -> showUpdateContractDialog());
        btnLiquidateContract.setOnClickListener(v -> confirmLiquidateContract());
        btnRemindContractRenew.setOnClickListener(v -> handleRemindContractRenew());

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

        int maxTenants = room.getMaxTenants() > 0 ? room.getMaxTenants() : 4;
        List<User> displayTenants = new ArrayList<>();
        if (roomTenants != null && !roomTenants.isEmpty()) {
            displayTenants.addAll(roomTenants);
        } else if (currentTenant != null) {
            displayTenants.add(currentTenant);
        }

        boolean isOccupied = "DANG_THUE".equals(room.getStatus());
        tvTenantOccupancyCount.setText(displayTenants.size() + "/" + maxTenants + " người");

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

            if (activeContract != null) {
                tvDetailStartDate.setText(sdf.format(new Date(activeContract.getStartDate())));
                tvDetailEndDate.setText(sdf.format(new Date(activeContract.getEndDate())));
                tvDetailDeposit.setText(df.format(activeContract.getDepositAmount()) + " đ");

                long now = System.currentTimeMillis();
                long remainingMs = activeContract.getEndDate() - now;
                long remainingDays = remainingMs / (24L * 60 * 60 * 1000L);

                if (remainingDays < 0) {
                    tvDetailDaysRemaining.setText("⚠️ Đã quá hạn " + Math.abs(remainingDays) + " ngày!");
                } else if (remainingDays <= 15) {
                    tvDetailDaysRemaining.setText("⚠️ Sắp hết hạn! Còn " + remainingDays + " ngày");
                } else {
                    tvDetailDaysRemaining.setText("⏳ Còn " + remainingDays + " ngày nữa hết hạn");
                }
                tvDetailDaysRemaining.setBackgroundColor(ContextCompat.getColor(this, R.color.gray_bg));
                tvDetailDaysRemaining.setTextColor(ContextCompat.getColor(this, R.color.black));
            } else {
                tvDetailStartDate.setText("Chưa có hợp đồng");
                tvDetailEndDate.setText("—");
                tvDetailDeposit.setText("0 đ");
                tvDetailDaysRemaining.setText("Chưa thiết lập thời hạn hợp đồng");
            }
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
            tvEmpty.setText("Phòng hiện đang trống");
            tvEmpty.setTextColor(ContextCompat.getColor(this, R.color.gray_text));
            tvEmpty.setTextSize(14f);
            layoutTenantsList.addView(tvEmpty);
            return;
        }

        String joinedDateStr = (activeContract != null && activeContract.getStartDate() > 0)
                ? sdf.format(new Date(activeContract.getStartDate()))
                : "Chưa cập nhật";

        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(12 * density);
        int marginBottom = Math.round(10 * density);

        for (int i = 0; i < tenants.size(); i++) {
            User u = tenants.get(i);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(ContextCompat.getDrawable(this, R.drawable.bg_input_border));
            card.setPadding(pad, pad, pad, pad);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            if (i < tenants.size() - 1) {
                lp.bottomMargin = marginBottom;
            }
            card.setLayoutParams(lp);

            TextView tvHeader = new TextView(this);
            tvHeader.setText("Thành viên #" + (i + 1));
            tvHeader.setTextColor(ContextCompat.getColor(this, R.color.gray_text));
            tvHeader.setTextSize(11f);
            tvHeader.setTypeface(null, Typeface.BOLD);
            card.addView(tvHeader);

            String name = !TextUtils.isEmpty(u.getFullName()) ? u.getFullName() : "Chưa cập nhật";
            String phone = !TextUtils.isEmpty(u.getPhone()) ? u.getPhone() : "Chưa cập nhật";
            String cccd = !TextUtils.isEmpty(u.getIdCard()) ? u.getIdCard() : "Chưa cập nhật";

            addTenantDetailRow(card, "Họ và tên:", name, true);
            addTenantDetailRow(card, "Số điện thoại:", phone, false);
            addTenantDetailRow(card, "Số CCCD:", cccd, false);
            addTenantDetailRow(card, "Ngày tham gia phòng:", joinedDateStr, false);

            layoutTenantsList.addView(card);
        }
    }

    private void addTenantDetailRow(LinearLayout parent, String label, String value, boolean boldValue) {
        float density = getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.topMargin = Math.round(4 * density);
        row.setLayoutParams(lp);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label + " ");
        tvLabel.setTextColor(ContextCompat.getColor(this, R.color.gray_text));
        tvLabel.setTextSize(13f);
        row.addView(tvLabel);

        TextView tvValue = new TextView(this);
        tvValue.setText(value);
        tvValue.setTextColor(ContextCompat.getColor(this, R.color.black));
        tvValue.setTextSize(13f);
        if (boldValue) {
            tvValue.setTypeface(null, Typeface.BOLD);
        }
        row.addView(tvValue);

        parent.addView(row);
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

    private void showCreateContractDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Lập Hợp Đồng Thuê");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 20);

        final EditText etTenantName = new EditText(this);
        etTenantName.setHint("Họ và tên khách thuê");
        layout.addView(etTenantName);

        final EditText etTenantPhone = new EditText(this);
        etTenantPhone.setHint("Số điện thoại khách");
        layout.addView(etTenantPhone);

        final EditText etTenantIdCard = new EditText(this);
        etTenantIdCard.setHint("Số CCCD khách thuê");
        layout.addView(etTenantIdCard);

        final EditText etDeposit = new EditText(this);
        etDeposit.setHint("Tiền đặt cọc (VNĐ)");
        etDeposit.setText(String.valueOf((long) room.getBasePrice()));
        layout.addView(etDeposit);

        final Calendar calStart = Calendar.getInstance();
        final Calendar calEnd = Calendar.getInstance();
        calEnd.add(Calendar.MONTH, 6);

        final TextView tvDateRange = new TextView(this);
        tvDateRange.setPadding(0, 20, 0, 10);
        tvDateRange.setText("Thời hạn: " + sdf.format(calStart.getTime()) + " - " + sdf.format(calEnd.getTime()) + " (Bấm để đổi)");
        tvDateRange.setTextColor(ContextCompat.getColor(this, R.color.black));
        layout.addView(tvDateRange);

        tvDateRange.setOnClickListener(v -> {
            new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                calEnd.set(year, month, dayOfMonth);
                tvDateRange.setText("Thời hạn: " + sdf.format(calStart.getTime()) + " - " + sdf.format(calEnd.getTime()) + " (Bấm để đổi)");
            }, calEnd.get(Calendar.YEAR), calEnd.get(Calendar.MONTH), calEnd.get(Calendar.DAY_OF_MONTH)).show();
        });

        builder.setView(layout);
        builder.setPositiveButton("LẬP HỢP ĐỒNG", (dialog, which) -> {
            String name = etTenantName.getText().toString().trim();
            String phone = etTenantPhone.getText().toString().trim();
            String idCard = etTenantIdCard.getText().toString().trim();
            String depStr = etDeposit.getText().toString().trim();

            if (name.isEmpty() || phone.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập tên và số điện thoại khách!", Toast.LENGTH_SHORT).show();
                return;
            }

            double deposit = 0.0;
            try {
                deposit = Double.parseDouble(depStr);
            } catch (Exception ignored) {
            }

            final double finalDeposit = deposit;

            AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                User tenant = db.userDao().getUserByPhone(phone);
                long tenantId;
                if (tenant == null) {
                    tenantId = System.currentTimeMillis();
                    tenant = new User(name, phone, "123456", "TENANT", idCard, null, null, null, null, room.getId());
                    tenant.setId(tenantId);
                    db.userDao().insert(tenant);
                } else {
                    tenant.setFullName(name);
                    tenant.setIdCard(idCard);
                    tenant.setRoomId(room.getId());
                    db.userDao().update(tenant);
                    tenantId = tenant.getId();
                }
                FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncUser(tenant);

                Contract old = db.contractDao().getActiveContractByRoom(room.getId());
                if (old != null) {
                    old.setActive(false);
                    db.contractDao().update(old);
                    FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncContract(old);
                }

                long newContractId = System.currentTimeMillis();
                Contract newContract = new Contract(
                        room.getOwnerId(),
                        room.getId(),
                        tenantId,
                        calStart.getTimeInMillis(),
                        calEnd.getTimeInMillis(),
                        finalDeposit,
                        true
                );
                newContract.setId(newContractId);
                db.contractDao().insert(newContract);
                FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncContract(newContract);

                room.setStatus("DANG_THUE");
                db.roomDao().update(room);
                FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncRoom(room);

                runOnUiThread(() -> {
                    Toast.makeText(this, "Đã lập hợp đồng thành công!", Toast.LENGTH_SHORT).show();
                    loadRoomAndContractData();
                });
            });
        });
        builder.setNegativeButton("HỦY", null);
        builder.show();
    }

    private void showUpdateContractDialog() {
        if (activeContract == null) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Cập Nhật Hợp Đồng");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 20);

        final Calendar calStart = Calendar.getInstance();
        calStart.setTimeInMillis(activeContract.getStartDate());

        final Calendar calEnd = Calendar.getInstance();
        calEnd.setTimeInMillis(activeContract.getEndDate());

        final TextView tvStartDate = new TextView(this);
        tvStartDate.setPadding(0, 16, 0, 16);
        tvStartDate.setText("Ngày bắt đầu: " + sdf.format(calStart.getTime()) + " (Bấm để đổi)");
        layout.addView(tvStartDate);

        tvStartDate.setOnClickListener(v -> {
            new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                calStart.set(year, month, dayOfMonth);
                tvStartDate.setText("Ngày bắt đầu: " + sdf.format(calStart.getTime()) + " (Bấm để đổi)");
            }, calStart.get(Calendar.YEAR), calStart.get(Calendar.MONTH), calStart.get(Calendar.DAY_OF_MONTH)).show();
        });

        final TextView tvEndDate = new TextView(this);
        tvEndDate.setPadding(0, 16, 0, 16);
        tvEndDate.setText("Ngày kết thúc: " + sdf.format(calEnd.getTime()) + " (Bấm để đổi)");
        layout.addView(tvEndDate);

        tvEndDate.setOnClickListener(v -> {
            new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
                calEnd.set(year, month, dayOfMonth);
                tvEndDate.setText("Ngày kết thúc: " + sdf.format(calEnd.getTime()) + " (Bấm để đổi)");
            }, calEnd.get(Calendar.YEAR), calEnd.get(Calendar.MONTH), calEnd.get(Calendar.DAY_OF_MONTH)).show();
        });

        final EditText etDeposit = new EditText(this);
        etDeposit.setHint("Tiền đặt cọc (VNĐ)");
        etDeposit.setText(String.valueOf((long) activeContract.getDepositAmount()));
        layout.addView(etDeposit);

        builder.setView(layout);
        builder.setPositiveButton("LƯU THAY ĐỔI", (dialog, which) -> {
            double deposit = activeContract.getDepositAmount();
            try {
                deposit = Double.parseDouble(etDeposit.getText().toString().trim());
            } catch (Exception ignored) {
            }

            activeContract.setStartDate(calStart.getTimeInMillis());
            activeContract.setEndDate(calEnd.getTimeInMillis());
            activeContract.setDepositAmount(deposit);

            AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                db.contractDao().update(activeContract);
                FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncContract(activeContract);
                runOnUiThread(() -> {
                    Toast.makeText(this, "Đã cập nhật hợp đồng!", Toast.LENGTH_SHORT).show();
                    loadRoomAndContractData();
                });
            });
        });
        builder.setNegativeButton("HỦY", null);
        builder.show();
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
                                db.userDao().update(t);
                                FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncUser(t);
                                unassignedIds.add(t.getId());
                            }
                        }
                        if (currentTenant != null && !unassignedIds.contains(currentTenant.getId())) {
                            currentTenant.setRoomId(null);
                            db.userDao().update(currentTenant);
                            FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).syncUser(currentTenant);
                        }

                        String cleanNum = room.getRoomNumber().replaceAll("[^a-zA-Z0-9]", "");
                        String newToken = "JOIN" + cleanNum + "_" + (1000 + new Random().nextInt(9000));
                        room.setStatus("TRONG");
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

    private void handleRemindContractRenew() {
        if (room == null) return;
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            Set<Long> targetTenantIds = new HashSet<>();
            List<User> tenants = db.userDao().getTenantsByRoom(room.getId());
            if (tenants != null) {
                for (User t : tenants) {
                    if (t.getId() > 0) targetTenantIds.add(t.getId());
                }
            }
            if (activeContract != null && activeContract.getTenantId() > 0) {
                targetTenantIds.add(activeContract.getTenantId());
            }
            if (currentTenant != null && currentTenant.getId() > 0) {
                targetTenantIds.add(currentTenant.getId());
            }

            if (targetTenantIds.isEmpty()) {
                runOnUiThread(() -> Toast.makeText(this, "Không tìm thấy khách thuê để gửi thông báo!", Toast.LENGTH_SHORT).show());
                return;
            }

            String expDateStr = (activeContract != null) ? sdf.format(new Date(activeContract.getEndDate())) : "sắp tới";
            String title = "Thông báo hợp đồng thuê phòng";
            String message = "Hợp đồng Phòng " + room.getRoomNumber() + " sắp đến hạn vào ngày " + expDateStr + ". Vui lòng liên hệ chủ trọ để gia hạn.";

            for (Long targetTenantId : targetTenantIds) {
                FirestoreSyncManager.getInstance(RoomDetailContractActivity.this).sendNotificationToTenant(
                        targetTenantId,
                        room.getId(),
                        title,
                        message,
                        "CONTRACT_REMINDER"
                );
            }

            runOnUiThread(() -> Toast.makeText(this, "Đã gửi thông báo nhắc gia hạn hợp đồng tới khách thuê!", Toast.LENGTH_SHORT).show());
        });
    }
}
