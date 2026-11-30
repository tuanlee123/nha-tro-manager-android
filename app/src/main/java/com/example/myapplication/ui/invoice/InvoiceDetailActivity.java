package com.example.myapplication.ui.invoice;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.myapplication.R;
import com.example.myapplication.data.FirestoreSyncManager;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.Contract;
import com.example.myapplication.data.entity.Invoice;
import com.example.myapplication.data.entity.Room;
import com.example.myapplication.data.entity.User;
import com.example.myapplication.utils.SessionManager;
import com.google.android.material.button.MaterialButton;

import java.net.URLEncoder;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class InvoiceDetailActivity extends AppCompatActivity {

    public static final String EXTRA_INVOICE_ID = "EXTRA_INVOICE_ID";

    private ImageButton btnBackInvoiceDetail;
    private TextView tvInvoiceDetailTitle;
    private TextView tvInvoiceDetailSubtitle;
    private TextView tvInvoiceDetailStatusBadge;

    private TextView tvDetailRoomPrice;
    private TextView tvDetailElecDetail;
    private TextView tvDetailElecTotal;
    private TextView tvDetailWaterDetail;
    private TextView tvDetailWaterTotal;
    private TextView tvDetailServiceTotal;
    private TextView tvDetailBikeLabel;
    private TextView tvDetailBikeTotal;
    private TextView tvDetailGrandTotal;
    private TextView tvDetailCreatedAt;
    private TextView tvDetailPaidAt;

    private LinearLayout layoutPaymentQr;
    private TextView tvVietQrNotConfigured;
    private ImageView ivInvoiceVietQr;
    private MaterialButton btnReloadVietQr;
    private TextView tvDetailBankInfo;
    private TextView tvDetailAccountName;
    private TextView tvDetailAddInfo;
    private LinearLayout layoutPaidNotice;

    private MaterialButton btnMarkAsPaid;
    private MaterialButton btnRemindTenantPay;
    private MaterialButton btnNotifyPaid;
    private MaterialButton btnShareInvoice;

    private AppDatabase db;
    private SessionManager sessionManager;
    private long invoiceId = -1L;
    private Invoice invoice;
    private Room room;
    private User owner;
    private User tenant;

    private final DecimalFormat df = new DecimalFormat("#,###");
    private final SimpleDateFormat sdfDate = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());

    private final FirestoreSyncManager.OnSyncChangeListener syncChangeListener = this::loadInvoiceData;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_invoice_detail);

        db = AppDatabase.getInstance(this);
        sessionManager = new SessionManager(this);
        invoiceId = getIntent().getLongExtra(EXTRA_INVOICE_ID, -1L);

        if (invoiceId <= 0) {
            Toast.makeText(this, "Không tìm thấy thông tin hóa đơn!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        setupListeners();
        loadInvoiceData();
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

    private void initViews() {
        btnBackInvoiceDetail = findViewById(R.id.btnBackInvoiceDetail);
        tvInvoiceDetailTitle = findViewById(R.id.tvInvoiceDetailTitle);
        tvInvoiceDetailSubtitle = findViewById(R.id.tvInvoiceDetailSubtitle);
        tvInvoiceDetailStatusBadge = findViewById(R.id.tvInvoiceDetailStatusBadge);

        tvDetailRoomPrice = findViewById(R.id.tvDetailRoomPrice);
        tvDetailElecDetail = findViewById(R.id.tvDetailElecDetail);
        tvDetailElecTotal = findViewById(R.id.tvDetailElecTotal);
        tvDetailWaterDetail = findViewById(R.id.tvDetailWaterDetail);
        tvDetailWaterTotal = findViewById(R.id.tvDetailWaterTotal);
        tvDetailServiceTotal = findViewById(R.id.tvDetailServiceTotal);
        tvDetailBikeLabel = findViewById(R.id.tvDetailBikeLabel);
        tvDetailBikeTotal = findViewById(R.id.tvDetailBikeTotal);
        tvDetailGrandTotal = findViewById(R.id.tvDetailGrandTotal);
        tvDetailCreatedAt = findViewById(R.id.tvDetailCreatedAt);
        tvDetailPaidAt = findViewById(R.id.tvDetailPaidAt);

        layoutPaymentQr = findViewById(R.id.layoutPaymentQr);
        tvVietQrNotConfigured = findViewById(R.id.tvVietQrNotConfigured);
        ivInvoiceVietQr = findViewById(R.id.ivInvoiceVietQr);
        btnReloadVietQr = findViewById(R.id.btnReloadVietQr);
        tvDetailBankInfo = findViewById(R.id.tvDetailBankInfo);
        tvDetailAccountName = findViewById(R.id.tvDetailAccountName);
        tvDetailAddInfo = findViewById(R.id.tvDetailAddInfo);
        layoutPaidNotice = findViewById(R.id.layoutPaidNotice);

        btnMarkAsPaid = findViewById(R.id.btnMarkAsPaid);
        btnRemindTenantPay = findViewById(R.id.btnRemindTenantPay);
        btnNotifyPaid = findViewById(R.id.btnNotifyPaid);
        btnShareInvoice = findViewById(R.id.btnShareInvoice);
    }

    private void setupListeners() {
        btnBackInvoiceDetail.setOnClickListener(v -> finish());
        btnReloadVietQr.setOnClickListener(v -> loadVietQrImage());
        btnMarkAsPaid.setOnClickListener(v -> confirmMarkAsPaid());
        btnRemindTenantPay.setOnClickListener(v -> handleRemindTenantPay());
        btnNotifyPaid.setOnClickListener(v -> handleNotifyPaid());
        btnShareInvoice.setOnClickListener(v -> handleShareInvoice());
    }

    private void loadInvoiceData() {
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            invoice = db.invoiceDao().getInvoiceById(invoiceId);
            if (invoice == null) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "Hóa đơn không tồn tại!", Toast.LENGTH_SHORT).show();
                    finish();
                });
                return;
            }

            room = db.roomDao().getRoomById(invoice.getRoomId());

            long targetOwnerId = (room != null && room.getOwnerId() > 0) ? room.getOwnerId() : invoice.getOwnerId();
            if (targetOwnerId > 0) {
                owner = db.userDao().getUserById(targetOwnerId);
            } else {
                long currentUserId = sessionManager.getUserId();
                User currentUser = db.userDao().getUserById(currentUserId);
                if (currentUser != null && "OWNER".equalsIgnoreCase(currentUser.getRole())) {
                    owner = currentUser;
                } else {
                    owner = db.userDao().getFirstOwner();
                }
            }

            if (room != null) {
                Contract contract = db.contractDao().getActiveContractByRoom(room.getId());
                if (contract != null) {
                    tenant = db.userDao().getUserById(contract.getTenantId());
                }
            }

            runOnUiThread(this::bindInvoiceViews);
        });
    }

    private void bindInvoiceViews() {
        if (invoice == null) return;

        String roomNum = room != null ? room.getRoomNumber() : String.valueOf(invoice.getRoomId());
        tvInvoiceDetailTitle.setText("Hóa Đơn Phòng " + roomNum);
        String tenantName = tenant != null ? " - Khách: " + tenant.getFullName() : "";
        tvInvoiceDetailSubtitle.setText("Kỳ thanh toán: Tháng " + invoice.getMonth() + "/" + invoice.getYear() + tenantName);

        // Status badge
        if (invoice.isPaid()) {
            tvInvoiceDetailStatusBadge.setText("ĐÃ THANH TOÁN");
            tvInvoiceDetailStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.status_paid));
            tvInvoiceDetailStatusBadge.setBackgroundResource(R.drawable.bg_badge_paid);

            tvDetailGrandTotal.setTextColor(ContextCompat.getColor(this, R.color.status_paid));
            btnMarkAsPaid.setVisibility(View.GONE);
            btnRemindTenantPay.setVisibility(View.GONE);
            btnNotifyPaid.setVisibility(View.GONE);
            layoutPaymentQr.setVisibility(View.GONE);
            layoutPaidNotice.setVisibility(View.VISIBLE);

            if (invoice.getPaidAt() > 0) {
                tvDetailPaidAt.setVisibility(View.VISIBLE);
                tvDetailPaidAt.setText("Đã thanh toán ngày: " + sdfDate.format(new Date(invoice.getPaidAt())));
            } else {
                tvDetailPaidAt.setVisibility(View.VISIBLE);
                tvDetailPaidAt.setText("Đã thanh toán");
            }
        } else {
            tvInvoiceDetailStatusBadge.setText("CHƯA THANH TOÁN");
            tvInvoiceDetailStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.status_unpaid));
            tvInvoiceDetailStatusBadge.setBackgroundResource(R.drawable.bg_badge_unpaid);

            tvDetailGrandTotal.setTextColor(ContextCompat.getColor(this, R.color.status_unpaid));
            boolean isOwner = "OWNER".equalsIgnoreCase(sessionManager.getRole());
            boolean isTenant = "TENANT".equalsIgnoreCase(sessionManager.getRole());
            btnMarkAsPaid.setVisibility(isOwner ? View.VISIBLE : View.GONE);
            btnRemindTenantPay.setVisibility(isOwner ? View.VISIBLE : View.GONE);
            btnNotifyPaid.setVisibility(isTenant ? View.VISIBLE : View.GONE);
            layoutPaymentQr.setVisibility(View.VISIBLE);
            layoutPaidNotice.setVisibility(View.GONE);
            tvDetailPaidAt.setVisibility(View.GONE);
        }

        // Card 1: Breakdown
        tvDetailRoomPrice.setText(df.format(invoice.getRoomPrice()) + " đ");

        int elecUsed = invoice.getNewElec() - invoice.getOldElec();
        tvDetailElecDetail.setText("Số cũ: " + invoice.getOldElec() + " - Số mới: " + invoice.getNewElec() + " (" + elecUsed + " kWh)");
        tvDetailElecTotal.setText(df.format(invoice.getElecTotal()) + " đ");

        int waterUsed = invoice.getNewWater() - invoice.getOldWater();
        tvDetailWaterDetail.setText("Số cũ: " + invoice.getOldWater() + " - Số mới: " + invoice.getNewWater() + " (" + waterUsed + " khối)");
        tvDetailWaterTotal.setText(df.format(invoice.getWaterTotal()) + " đ");

        tvDetailServiceTotal.setText(df.format(invoice.getServiceFee()) + " đ");

        tvDetailBikeLabel.setText("5. Tiền giữ xe (" + invoice.getBikeCount() + " xe):");
        tvDetailBikeTotal.setText(df.format(invoice.getBikeTotal()) + " đ");

        tvDetailGrandTotal.setText(df.format(invoice.getTotalAmount()) + " đ");

        if (invoice.getCreatedAt() > 0) {
            tvDetailCreatedAt.setText("Lập ngày: " + sdfDate.format(new Date(invoice.getCreatedAt())));
        } else {
            tvDetailCreatedAt.setText("Kỳ hóa đơn: Tháng " + invoice.getMonth() + "/" + invoice.getYear());
        }

        // Card 2: VietQR
        if (invoice.isPaid()) {
            layoutPaidNotice.setVisibility(View.VISIBLE);
            layoutPaymentQr.setVisibility(View.GONE);
            tvVietQrNotConfigured.setVisibility(View.GONE);
        } else {
            layoutPaidNotice.setVisibility(View.GONE);
            layoutPaymentQr.setVisibility(View.VISIBLE);
            loadVietQrImage();
        }
    }

    private void loadVietQrImage() {
        if (invoice == null) return;

        boolean hasBankConfig = owner != null
                && !TextUtils.isEmpty(owner.getBankBin())
                && !TextUtils.isEmpty(owner.getBankAccountNo());

        String roomNum = room != null ? room.getRoomNumber() : String.valueOf(invoice.getRoomId());
        String addInfo = String.format(Locale.US, "P%s T%d%d", roomNum, invoice.getMonth(), invoice.getYear());

        if (!hasBankConfig) {
            tvVietQrNotConfigured.setVisibility(View.VISIBLE);
            ivInvoiceVietQr.setVisibility(View.GONE);
            btnReloadVietQr.setVisibility(View.GONE);
            tvDetailBankInfo.setText("Ngân hàng: Chưa thiết lập");
            tvDetailAccountName.setText("Chủ tài khoản: Chưa thiết lập");
            tvDetailAddInfo.setText("Nội dung chuyển khoản: " + addInfo);
            return;
        }

        tvVietQrNotConfigured.setVisibility(View.GONE);
        ivInvoiceVietQr.setVisibility(View.VISIBLE);
        btnReloadVietQr.setVisibility(View.VISIBLE);

        String bankBin = owner.getBankBin();
        String accountNo = owner.getBankAccountNo();
        String accountName = !TextUtils.isEmpty(owner.getBankAccountName()) ? owner.getBankAccountName() : "CHU TRO";

        tvDetailBankInfo.setText("Ngân hàng: (BIN " + bankBin + ") - STK: " + accountNo);
        tvDetailAccountName.setText("Chủ tài khoản: " + accountName);
        tvDetailAddInfo.setText("Nội dung chuyển khoản: " + addInfo);

        try {
            long amount = Math.round(invoice.getTotalAmount());
            String encodedAddInfo = URLEncoder.encode(addInfo, "UTF-8");
            String encodedAccountName = URLEncoder.encode(accountName, "UTF-8");

            String vietQrUrl = String.format(Locale.US,
                    "https://img.vietqr.io/image/%s-%s-compact2.png?amount=%d&addInfo=%s&accountName=%s",
                    bankBin, accountNo, amount, encodedAddInfo, encodedAccountName);

            Glide.with(this)
                    .load(vietQrUrl)
                    .diskCacheStrategy(DiskCacheStrategy.NONE)
                    .skipMemoryCache(true)
                    .placeholder(android.R.drawable.progress_indeterminate_horizontal)
                    .error(android.R.drawable.stat_notify_error)
                    .into(ivInvoiceVietQr);

        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Không thể tải ảnh VietQR: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmMarkAsPaid() {
        if (invoice == null) return;

        new AlertDialog.Builder(this)
                .setTitle("Xác nhận đã thu tiền")
                .setMessage("Bạn có chắc chắn đã nhận đủ số tiền " + df.format(invoice.getTotalAmount()) + " đ cho phòng "
                        + (room != null ? room.getRoomNumber() : "") + " (Tháng " + invoice.getMonth() + "/" + invoice.getYear() + ")?")
                .setPositiveButton("Đã thu tiền", (dialog, which) -> {
                    long now = System.currentTimeMillis();
                    AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                        db.invoiceDao().markAsPaid(invoice.getId(), now);
                        invoice.setPaid(true);
                        invoice.setPaidAt(now);
                        FirestoreSyncManager.getInstance(InvoiceDetailActivity.this).syncInvoice(invoice);

                        // Gửi thông báo xác nhận thanh toán tới khách thuê
                        long targetTenantId = (tenant != null) ? tenant.getId() : -1L;
                        if (targetTenantId <= 0 && room != null) {
                            Contract c = db.contractDao().getActiveContractByRoom(room.getId());
                            if (c != null) targetTenantId = c.getTenantId();
                        }
                        if (targetTenantId <= 0 && room != null) {
                            List<User> tenants = db.userDao().getTenantsByRoom(room.getId());
                            if (tenants != null && !tenants.isEmpty()) targetTenantId = tenants.get(0).getId();
                        }
                        if (targetTenantId > 0 && room != null) {
                            String notifTitle = "Đã xác nhận thanh toán";
                            String notifMsg = "Chủ trọ đã xác nhận thanh toán hóa đơn T" + invoice.getMonth() + "/" + invoice.getYear() + " của Phòng " + room.getRoomNumber() + ".";
                            FirestoreSyncManager.getInstance(InvoiceDetailActivity.this)
                                    .sendNotificationToTenant(targetTenantId, room.getId(), notifTitle, notifMsg, "INVOICE_PAID");
                        }

                        runOnUiThread(() -> {
                            Toast.makeText(InvoiceDetailActivity.this,
                                    "Đã xác nhận thu tiền thành công!",
                                    Toast.LENGTH_SHORT).show();
                            bindInvoiceViews();
                        });
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void handleShareInvoice() {
        if (invoice == null) return;

        String roomNum = room != null ? room.getRoomNumber() : String.valueOf(invoice.getRoomId());
        String tenantName = tenant != null ? tenant.getFullName() : "Khách thuê";

        String addInfo = String.format(Locale.US, "P%s T%d%d", roomNum, invoice.getMonth(), invoice.getYear());

        int elecUsed = invoice.getNewElec() - invoice.getOldElec();
        int waterUsed = invoice.getNewWater() - invoice.getOldWater();

        StringBuilder sb = new StringBuilder();
        sb.append("📢 [HÓA ĐƠN TIỀN TRỌ - PHÒNG ").append(roomNum).append("]\n");
        sb.append("Kỳ thanh toán: Tháng ").append(invoice.getMonth()).append("/").append(invoice.getYear()).append("\n");
        sb.append("Người thuê: ").append(tenantName).append("\n");
        sb.append("---------------------------------\n");
        sb.append("1. Tiền phòng: ").append(df.format(invoice.getRoomPrice())).append(" đ\n");
        sb.append("2. Tiền điện: ").append(invoice.getOldElec()).append(" -> ").append(invoice.getNewElec())
                .append(" (").append(elecUsed).append(" kWh): ").append(df.format(invoice.getElecTotal())).append(" đ\n");
        sb.append("3. Tiền nước: ").append(invoice.getOldWater()).append(" -> ").append(invoice.getNewWater())
                .append(" (").append(waterUsed).append(" khối): ").append(df.format(invoice.getWaterTotal())).append(" đ\n");
        sb.append("4. Phí dịch vụ (Wifi, rác): ").append(df.format(invoice.getServiceFee())).append(" đ\n");
        sb.append("5. Tiền giữ xe (").append(invoice.getBikeCount()).append(" xe): ").append(df.format(invoice.getBikeTotal())).append(" đ\n");
        sb.append("---------------------------------\n");
        sb.append("👉 TỔNG TIỀN PHẢI THANH TOÁN: ").append(df.format(invoice.getTotalAmount())).append(" đ\n");
        sb.append("Trạng thái: ").append(invoice.isPaid() ? "ĐÃ THANH TOÁN" : "CHƯA THANH TOÁN").append("\n\n");

        if (!invoice.isPaid()) {
            if (owner != null && !TextUtils.isEmpty(owner.getBankBin()) && !TextUtils.isEmpty(owner.getBankAccountNo())) {
                sb.append("🏦 THÔNG TIN CHUYỂN KHOẢN (VIETQR):\n");
                sb.append("- Ngân hàng: BIN ").append(owner.getBankBin()).append("\n");
                sb.append("- Số tài khoản: ").append(owner.getBankAccountNo()).append("\n");
                sb.append("- Tên chủ tài khoản: ").append(!TextUtils.isEmpty(owner.getBankAccountName()) ? owner.getBankAccountName() : "CHU TRO").append("\n");
                sb.append("- Nội dung CK bắt buộc: ").append(addInfo).append("\n");
            } else {
                sb.append("🏦 THÔNG TIN CHUYỂN KHOẢN:\n");
                sb.append("(Chủ trọ chưa cập nhật tài khoản ngân hàng, vui lòng liên hệ trực tiếp chủ trọ)\n");
            }
        }

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Hóa đơn phòng " + roomNum + " Tháng " + invoice.getMonth() + "/" + invoice.getYear());
        shareIntent.putExtra(Intent.EXTRA_TEXT, sb.toString());

        startActivity(Intent.createChooser(shareIntent, "Chia sẻ hóa đơn qua..."));
    }

    private void handleRemindTenantPay() {
        if (invoice == null || room == null) return;
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            long targetTenantId = (tenant != null) ? tenant.getId() : -1L;
            if (targetTenantId <= 0) {
                Contract c = db.contractDao().getActiveContractByRoom(room.getId());
                if (c != null) targetTenantId = c.getTenantId();
            }
            if (targetTenantId <= 0) {
                List<User> tenants = db.userDao().getTenantsByRoom(room.getId());
                if (tenants != null && !tenants.isEmpty()) {
                    targetTenantId = tenants.get(0).getId();
                }
            }

            final long finalTenantId = targetTenantId;
            runOnUiThread(() -> {
                if (finalTenantId <= 0) {
                    Toast.makeText(this, "Phòng này hiện chưa có thông tin khách thuê để gửi thông báo!", Toast.LENGTH_SHORT).show();
                    return;
                }

                String notifTitle = "Nhắc nhở thanh toán tiền phòng";
                String notifMsg = "Hóa đơn T" + invoice.getMonth() + "/" + invoice.getYear() + " của Phòng " + room.getRoomNumber() + " trị giá " + df.format(invoice.getTotalAmount()) + " đ chưa được thanh toán. Vui lòng kiểm tra và thanh toán sớm.";
                FirestoreSyncManager.getInstance(InvoiceDetailActivity.this)
                        .sendNotificationToTenant(finalTenantId, room.getId(), notifTitle, notifMsg, "NEW_INVOICE");

                Toast.makeText(InvoiceDetailActivity.this, "Đã gửi thông báo nhắc đóng tiền tới khách thuê!", Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void handleNotifyPaid() {
        if (invoice == null) return;

        new AlertDialog.Builder(this)
                .setTitle("Xác nhận báo thanh toán?")
                .setMessage("Bạn đã chuyển khoản thanh toán hóa đơn T" + invoice.getMonth() + "/" + invoice.getYear()
                        + " số tiền " + df.format(invoice.getTotalAmount())
                        + " đ qua VietQR chưa? Hệ thống sẽ gửi thông báo để chủ trọ kiểm tra và xác nhận.")
                .setPositiveButton("Gửi thông báo", (dialog, which) -> {
                    AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                        long targetOwnerId = (invoice.getOwnerId() > 0) ? invoice.getOwnerId()
                                : ((room != null && room.getOwnerId() > 0) ? room.getOwnerId()
                                : (owner != null ? owner.getId() : -1L));

                        if (targetOwnerId <= 0) {
                            User firstOwner = db.userDao().getFirstOwner();
                            if (firstOwner != null) {
                                targetOwnerId = firstOwner.getId();
                            }
                        }

                        if (targetOwnerId <= 0) {
                            runOnUiThread(() -> Toast.makeText(this,
                                    "Không tìm thấy thông tin chủ trọ để gửi thông báo!",
                                    Toast.LENGTH_SHORT).show());
                            return;
                        }

                        String tenantName = sessionManager.getFullName();
                        if (TextUtils.isEmpty(tenantName) && tenant != null && !TextUtils.isEmpty(tenant.getFullName())) {
                            tenantName = tenant.getFullName();
                        }
                        if (TextUtils.isEmpty(tenantName)) {
                            tenantName = "Khách thuê";
                        }

                        String roomNum = (room != null) ? room.getRoomNumber() : String.valueOf(invoice.getRoomId());
                        String title = "Khách báo đã đóng tiền Phòng " + roomNum;
                        String message = "Khách thuê " + tenantName + " báo đã chuyển khoản hóa đơn T"
                                + invoice.getMonth() + "/" + invoice.getYear() + " ("
                                + df.format(invoice.getTotalAmount()) + " đ). Vui lòng kiểm tra tài khoản và xác nhận!";

                        FirestoreSyncManager.getInstance(InvoiceDetailActivity.this).sendNotification(
                                targetOwnerId,
                                (room != null ? room.getId() : invoice.getRoomId()),
                                title,
                                message,
                                "TENANT_REPORT_PAID"
                        );

                        runOnUiThread(() -> {
                            btnNotifyPaid.setText("⏳ ĐÃ GỬI BÁO THANH TOÁN (CHỜ CHỦ XÁC NHẬN)");
                            btnNotifyPaid.setEnabled(false);
                            Toast.makeText(this, "Đã gửi thông báo cho chủ trọ! Vui lòng chờ chủ trọ xác nhận.", Toast.LENGTH_SHORT).show();
                        });
                    });
                })
                .setNegativeButton("Chưa", null)
                .show();
    }
}
