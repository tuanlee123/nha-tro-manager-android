package com.example.myapplication.ui.invoice;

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
import com.example.myapplication.data.entity.AppNotification;
import com.example.myapplication.data.entity.Contract;
import com.example.myapplication.data.entity.Invoice;
import com.example.myapplication.data.entity.Room;
import com.example.myapplication.data.entity.User;
import com.example.myapplication.utils.InvoiceDeleteHelper;
import com.example.myapplication.utils.OwnerBottomNavHelper;
import com.example.myapplication.utils.SessionManager;
import com.google.android.material.button.MaterialButton;

import java.net.URLEncoder;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class InvoiceDetailActivity extends AppCompatActivity {

    public static final String EXTRA_INVOICE_ID = "EXTRA_INVOICE_ID";

    private ImageButton btnBackInvoiceDetail;
    private TextView tvInvoiceDetailTitle;
    private TextView tvInvoiceDetailSubtitle;
    private TextView tvInvoiceBillingPeriod;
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
    private MaterialButton btnDeleteInvoice;

    private AppDatabase db;
    private SessionManager sessionManager;
    private long invoiceId = -1L;
    private Invoice invoice;
    private Room room;
    private User owner;
    private User tenant;
    private User currentUser;
    private String allTenantNames;
    private volatile boolean isDeleting = false;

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
        OwnerBottomNavHelper.setup(this, R.id.nav_rooms);
        setupListeners();
        loadInvoiceData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        OwnerBottomNavHelper.setup(this, R.id.nav_rooms);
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
        tvInvoiceBillingPeriod = findViewById(R.id.tvInvoiceBillingPeriod);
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
        btnDeleteInvoice = findViewById(R.id.btnDeleteInvoice);
    }

    private void setupListeners() {
        btnBackInvoiceDetail.setOnClickListener(v -> finish());
        btnReloadVietQr.setOnClickListener(v -> loadVietQrImage());
        btnMarkAsPaid.setOnClickListener(v -> confirmMarkAsPaid());
        btnRemindTenantPay.setOnClickListener(v -> handleRemindTenantPay());
        btnNotifyPaid.setOnClickListener(v -> handleNotifyPaid());
        btnDeleteInvoice.setOnClickListener(v ->
                InvoiceDeleteHelper.confirmAndDelete(this, db, invoice, () -> isDeleting = true, this::finish));
    }

    private void loadInvoiceData() {
        if (isDeleting || isFinishing() || isDestroyed()) {
            return;
        }
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            if (isDeleting) return;
            invoice = db.invoiceDao().getInvoiceById(invoiceId);
            if (invoice == null) {
                runOnUiThread(() -> {
                    if (!isDeleting && !isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, "Hóa đơn không tồn tại!", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });
                return;
            }

            currentUser = db.userDao().getUserById(sessionManager.getUserId());
            room = db.roomDao().getRoomById(invoice.getRoomId());

            long targetOwnerId = (room != null && room.getOwnerId() > 0) ? room.getOwnerId() : invoice.getOwnerId();
            if (targetOwnerId > 0) {
                owner = db.userDao().getUserById(targetOwnerId);
            } else {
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
                List<User> roomTenants = db.userDao().getTenantsByRoom(room.getId());
                StringBuilder sb = new StringBuilder();
                if (roomTenants != null && !roomTenants.isEmpty()) {
                    for (User rt : roomTenants) {
                        if (!TextUtils.isEmpty(rt.getFullName())) {
                            if (sb.length() > 0) sb.append(", ");
                            sb.append(rt.getFullName());
                        }
                    }
                } else if (tenant != null && !TextUtils.isEmpty(tenant.getFullName())) {
                    sb.append(tenant.getFullName());
                }
                allTenantNames = sb.length() > 0 ? sb.toString() : null;
            }

            runOnUiThread(this::bindInvoiceViews);
        });
    }

    private void bindInvoiceViews() {
        if (invoice == null) return;

        String roomNum = room != null ? room.getRoomNumber()
                : (!TextUtils.isEmpty(invoice.getRoomNumber()) ? invoice.getRoomNumber() : String.valueOf(invoice.getRoomId()));
        tvInvoiceDetailTitle.setText("Hóa Đơn Phòng " + roomNum);
        String tenantDisplay = !TextUtils.isEmpty(allTenantNames) ? allTenantNames
                : (tenant != null ? tenant.getFullName() : null);
        String tenantName = !TextUtils.isEmpty(tenantDisplay) ? " - Khách: " + tenantDisplay : "";
        tvInvoiceDetailSubtitle.setText("Tháng " + invoice.getMonth() + "/" + invoice.getYear() + tenantName);

        if (!TextUtils.isEmpty(invoice.getBillingFromDate()) && !TextUtils.isEmpty(invoice.getBillingToDate())) {
            tvInvoiceBillingPeriod.setText("Kỳ thanh toán: Từ " + invoice.getBillingFromDate() + " đến " + invoice.getBillingToDate());
        } else {
            tvInvoiceBillingPeriod.setText("Kỳ thanh toán: Tháng " + invoice.getMonth() + "/" + invoice.getYear());
        }

        boolean isOwner = currentUser != null
                ? "OWNER".equalsIgnoreCase(currentUser.getRole())
                : "OWNER".equalsIgnoreCase(sessionManager.getRole());
        boolean isTenant = currentUser != null
                ? "TENANT".equalsIgnoreCase(currentUser.getRole())
                : "TENANT".equalsIgnoreCase(sessionManager.getRole());

        btnDeleteInvoice.setVisibility(isOwner ? View.VISIBLE : View.GONE);

        // Status badge
        if (invoice.isPaid()) {
            tvInvoiceDetailStatusBadge.setText("ĐÃ THANH TOÁN");
            tvInvoiceDetailStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.black));
            tvInvoiceDetailStatusBadge.setBackgroundResource(R.drawable.bg_badge_paid);

            tvDetailGrandTotal.setTextColor(ContextCompat.getColor(this, R.color.black));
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
            tvInvoiceDetailStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.black));
            tvInvoiceDetailStatusBadge.setBackgroundResource(R.drawable.bg_badge_unpaid);

            tvDetailGrandTotal.setTextColor(ContextCompat.getColor(this, R.color.black));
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

        String roomNum = room != null ? room.getRoomNumber()
                : (!TextUtils.isEmpty(invoice.getRoomNumber()) ? invoice.getRoomNumber() : String.valueOf(invoice.getRoomId()));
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
                        invoice.setPaid(true);
                        invoice.setPaidAt(now);
                        db.invoiceDao().update(invoice);
                        FirestoreSyncManager.getInstance(InvoiceDetailActivity.this).syncInvoice(invoice);

                        // Gửi thông báo xác nhận thanh toán tới TẤT CẢ khách thuê trong phòng
                        if (room != null) {
                            Set<Long> targetTenantIds = new HashSet<>();
                            List<User> tenants = db.userDao().getTenantsByRoom(room.getId());
                            if (tenants != null) {
                                for (User t : tenants) {
                                    if (t.getId() > 0) targetTenantIds.add(t.getId());
                                }
                            }
                            Contract c = db.contractDao().getActiveContractByRoom(room.getId());
                            if (c != null && c.getTenantId() > 0) {
                                targetTenantIds.add(c.getTenantId());
                            }
                            if (tenant != null && tenant.getId() > 0) {
                                targetTenantIds.add(tenant.getId());
                            }
                            if (!targetTenantIds.isEmpty()) {
                                String notifTitle = "Đã xác nhận thanh toán";
                                String notifMsg = "Chủ trọ đã xác nhận thanh toán hóa đơn T" + invoice.getMonth() + "/" + invoice.getYear() + " của Phòng " + room.getRoomNumber() + ".";
                                for (Long targetTenantId : targetTenantIds) {
                                    FirestoreSyncManager.getInstance(InvoiceDetailActivity.this)
                                            .sendNotificationToTenant(targetTenantId, room.getId(), notifTitle, notifMsg, "INVOICE_PAID");
                                }
                            }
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

    private void handleRemindTenantPay() {
        if (invoice == null || room == null) return;
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            Set<Long> targetTenantIds = new HashSet<>();
            List<User> tenants = db.userDao().getTenantsByRoom(room.getId());
            if (tenants != null) {
                for (User t : tenants) {
                    if (t.getId() > 0) targetTenantIds.add(t.getId());
                }
            }
            Contract c = db.contractDao().getActiveContractByRoom(room.getId());
            if (c != null && c.getTenantId() > 0) {
                targetTenantIds.add(c.getTenantId());
            }
            if (tenant != null && tenant.getId() > 0) {
                targetTenantIds.add(tenant.getId());
            }

            runOnUiThread(() -> {
                if (targetTenantIds.isEmpty()) {
                    Toast.makeText(this, "Phòng này hiện chưa có thông tin khách thuê để gửi thông báo!", Toast.LENGTH_SHORT).show();
                    return;
                }

                String notifTitle = "Nhắc nhở thanh toán tiền phòng";
                String periodPart = (!TextUtils.isEmpty(invoice.getBillingFromDate()) && !TextUtils.isEmpty(invoice.getBillingToDate()))
                        ? " (Kỳ thanh toán: Từ " + invoice.getBillingFromDate() + " đến " + invoice.getBillingToDate() + ")"
                        : "";
                String notifMsg = "Hóa đơn T" + invoice.getMonth() + "/" + invoice.getYear() + periodPart
                        + " của Phòng " + room.getRoomNumber() + " trị giá " + df.format(invoice.getTotalAmount())
                        + " đ chưa được thanh toán. Vui lòng kiểm tra và thanh toán sớm.";
                for (Long targetTenantId : targetTenantIds) {
                    FirestoreSyncManager.getInstance(InvoiceDetailActivity.this)
                            .sendNotificationToTenant(targetTenantId, room.getId(), notifTitle, notifMsg, "NEW_INVOICE");
                }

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
                        long targetOwnerId = (room != null && room.getOwnerId() > 0) ? room.getOwnerId()
                                : ((invoice.getOwnerId() > 0) ? invoice.getOwnerId()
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
                        String formattedAmount = df.format(invoice.getTotalAmount()) + " đ";
                        String title = "Khách báo đã thanh toán - Phòng " + roomNum;
                        String message = tenantName + " báo đã chuyển khoản thanh toán hóa đơn tháng "
                                + invoice.getMonth() + "/" + invoice.getYear() + " (" + formattedAmount + ").";

                        long now = System.currentTimeMillis();
                        long notifId = now;
                        AppNotification notif = new AppNotification(
                                notifId,
                                targetOwnerId,
                                (room != null ? room.getId() : invoice.getRoomId()),
                                invoice.getId(),
                                title,
                                message,
                                "TENANT_REPORT_PAID",
                                now,
                                false
                        );
                        db.notificationDao().insertOrUpdate(notif);
                        FirestoreSyncManager.getInstance(InvoiceDetailActivity.this).syncNotification(notif);

                        runOnUiThread(() -> {
                            btnNotifyPaid.setText("ĐÃ GỬI BÁO THANH TOÁN (CHỜ CHỦ XÁC NHẬN)");
                            btnNotifyPaid.setEnabled(false);
                            Toast.makeText(this, "Đã gửi thông báo cho chủ trọ! Vui lòng chờ chủ trọ xác nhận.", Toast.LENGTH_SHORT).show();
                        });
                    });
                })
                .setNegativeButton("Chưa", null)
                .show();
    }
}
