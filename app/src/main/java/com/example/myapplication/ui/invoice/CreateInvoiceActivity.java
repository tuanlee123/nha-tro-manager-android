package com.example.myapplication.ui.invoice;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.data.FirestoreSyncManager;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.Contract;
import com.example.myapplication.data.entity.Invoice;
import com.example.myapplication.data.entity.Room;
import com.example.myapplication.data.entity.User;
import com.example.myapplication.utils.OwnerBottomNavHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class CreateInvoiceActivity extends AppCompatActivity {

    public static final String EXTRA_ROOM_ID = "EXTRA_ROOM_ID";

    private ImageButton btnBackCreateInvoice;
    private TextView tvCreateInvoiceTitle;
    private TextView tvCreateInvoiceSubtitle;

    private TextView tvPriceBase;
    private TextView tvPriceElecUnit;
    private TextView tvPriceWaterUnit;
    private TextView tvPriceServiceFixed;
    private TextView tvBikeDetailHeader;
    private TextView tvPriceBikeTotal;

    private TextInputEditText etInvoiceMonth;
    private TextInputEditText etInvoiceYear;
    private TextInputEditText etFromDate;
    private TextInputEditText etToDate;
    private TextInputEditText etOldElec;
    private TextInputEditText etNewElec;
    private TextInputLayout tilNewElec;
    private TextInputEditText etOldWater;
    private TextInputEditText etNewWater;
    private TextInputLayout tilNewWater;

    private TextView tvCalcRoomPrice;
    private TextView tvCalcElecLabel;
    private TextView tvCalcElecTotal;
    private TextView tvCalcWaterLabel;
    private TextView tvCalcWaterTotal;
    private TextView tvCalcServiceTotal;
    private TextView tvCalcBikeLabel;
    private TextView tvCalcBikeTotal;
    private TextView tvCalcGrandTotal;

    private MaterialButton btnSubmitInvoice;

    private AppDatabase db;
    private long roomId = -1L;
    private Room room;
    private User tenant;
    private String allTenantNames;
    private Invoice latestInvoice;
    private boolean datesManuallyEdited = false;

    private final DecimalFormat df = new DecimalFormat("#,###");
    private final SimpleDateFormat sdfDate = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_invoice);

        db = AppDatabase.getInstance(this);
        roomId = getIntent().getLongExtra(EXTRA_ROOM_ID, -1L);

        if (roomId <= 0) {
            Toast.makeText(this, "Không tìm thấy thông tin phòng!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        OwnerBottomNavHelper.setup(this, R.id.nav_rooms);
        setupListeners();
        loadData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        OwnerBottomNavHelper.setup(this, R.id.nav_rooms);
    }

    private void initViews() {
        btnBackCreateInvoice = findViewById(R.id.btnBackCreateInvoice);
        tvCreateInvoiceTitle = findViewById(R.id.tvCreateInvoiceTitle);
        tvCreateInvoiceSubtitle = findViewById(R.id.tvCreateInvoiceSubtitle);

        tvPriceBase = findViewById(R.id.tvPriceBase);
        tvPriceElecUnit = findViewById(R.id.tvPriceElecUnit);
        tvPriceWaterUnit = findViewById(R.id.tvPriceWaterUnit);
        tvPriceServiceFixed = findViewById(R.id.tvPriceServiceFixed);
        tvBikeDetailHeader = findViewById(R.id.tvBikeDetailHeader);
        tvPriceBikeTotal = findViewById(R.id.tvPriceBikeTotal);

        etInvoiceMonth = findViewById(R.id.etInvoiceMonth);
        etInvoiceYear = findViewById(R.id.etInvoiceYear);
        etFromDate = findViewById(R.id.etFromDate);
        etToDate = findViewById(R.id.etToDate);
        etOldElec = findViewById(R.id.etOldElec);
        etNewElec = findViewById(R.id.etNewElec);
        tilNewElec = findViewById(R.id.tilNewElec);
        etOldWater = findViewById(R.id.etOldWater);
        etNewWater = findViewById(R.id.etNewWater);
        tilNewWater = findViewById(R.id.tilNewWater);

        tvCalcRoomPrice = findViewById(R.id.tvCalcRoomPrice);
        tvCalcElecLabel = findViewById(R.id.tvCalcElecLabel);
        tvCalcElecTotal = findViewById(R.id.tvCalcElecTotal);
        tvCalcWaterLabel = findViewById(R.id.tvCalcWaterLabel);
        tvCalcWaterTotal = findViewById(R.id.tvCalcWaterTotal);
        tvCalcServiceTotal = findViewById(R.id.tvCalcServiceTotal);
        tvCalcBikeLabel = findViewById(R.id.tvCalcBikeLabel);
        tvCalcBikeTotal = findViewById(R.id.tvCalcBikeTotal);
        tvCalcGrandTotal = findViewById(R.id.tvCalcGrandTotal);

        btnSubmitInvoice = findViewById(R.id.btnSubmitInvoice);

        // Default calendar month/year & date range
        Calendar calendar = Calendar.getInstance();
        int defMonth = calendar.get(Calendar.MONTH) + 1;
        int defYear = calendar.get(Calendar.YEAR);
        etInvoiceMonth.setText(String.valueOf(defMonth));
        etInvoiceYear.setText(String.valueOf(defYear));
        setDefaultDateRangeForPeriod(defMonth, defYear);
    }

    private void setDefaultDateRangeForPeriod(int month, int year) {
        if (month < 1 || month > 12 || year < 2000 || year > 2100) return;

        Calendar calFrom = Calendar.getInstance();
        calFrom.set(Calendar.YEAR, year);
        calFrom.set(Calendar.MONTH, month - 1);
        calFrom.set(Calendar.DAY_OF_MONTH, 1);

        Calendar calTo = Calendar.getInstance();
        calTo.set(Calendar.YEAR, year);
        calTo.set(Calendar.MONTH, month - 1);
        calTo.set(Calendar.DAY_OF_MONTH, calFrom.getActualMaximum(Calendar.DAY_OF_MONTH));

        etFromDate.setText(sdfDate.format(calFrom.getTime()));
        etToDate.setText(sdfDate.format(calTo.getTime()));
    }

    private void showDatePickerFor(TextInputEditText targetField) {
        Calendar cal = Calendar.getInstance();
        String currentText = targetField.getText() != null ? targetField.getText().toString().trim() : "";
        if (!currentText.isEmpty()) {
            try {
                Date parsed = sdfDate.parse(currentText);
                if (parsed != null) {
                    cal.setTime(parsed);
                }
            } catch (Exception ignored) {
            }
        }

        new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(year, month, dayOfMonth);
                    targetField.setText(sdfDate.format(picked.getTime()));
                    datesManuallyEdited = true;
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    private void setupListeners() {
        btnBackCreateInvoice.setOnClickListener(v -> finish());

        etFromDate.setOnClickListener(v -> showDatePickerFor(etFromDate));
        etToDate.setOnClickListener(v -> showDatePickerFor(etToDate));

        TextWatcher periodWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!datesManuallyEdited) {
                    int m = parseInteger(etInvoiceMonth.getText() != null ? etInvoiceMonth.getText().toString() : "", 0);
                    int y = parseInteger(etInvoiceYear.getText() != null ? etInvoiceYear.getText().toString() : "", 0);
                    setDefaultDateRangeForPeriod(m, y);
                }
            }

            @Override
            public void afterTextChanged(Editable s) { }
        };
        etInvoiceMonth.addTextChangedListener(periodWatcher);
        etInvoiceYear.addTextChangedListener(periodWatcher);

        TextWatcher realTimeWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int count, int after) {
                calculatePreview();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        };

        etOldElec.addTextChangedListener(realTimeWatcher);
        etNewElec.addTextChangedListener(realTimeWatcher);
        etOldWater.addTextChangedListener(realTimeWatcher);
        etNewWater.addTextChangedListener(realTimeWatcher);

        btnSubmitInvoice.setOnClickListener(v -> handleSubmitInvoice());
    }

    private void loadData() {
        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            room = db.roomDao().getRoomById(roomId);
            if (room == null) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "Phòng không tồn tại!", Toast.LENGTH_SHORT).show();
                    finish();
                });
                return;
            }

            latestInvoice = db.invoiceDao().getLatestInvoiceByRoom(roomId);
            Contract contract = db.contractDao().getActiveContractByRoom(roomId);
            if (contract != null) {
                tenant = db.userDao().getUserById(contract.getTenantId());
            }

            List<User> roomTenants = db.userDao().getTenantsByRoom(roomId);
            StringBuilder namesBuilder = new StringBuilder();
            if (roomTenants != null && !roomTenants.isEmpty()) {
                for (User rt : roomTenants) {
                    if (!TextUtils.isEmpty(rt.getFullName())) {
                        if (namesBuilder.length() > 0) namesBuilder.append(", ");
                        namesBuilder.append(rt.getFullName());
                    }
                }
            } else if (tenant != null && !TextUtils.isEmpty(tenant.getFullName())) {
                namesBuilder.append(tenant.getFullName());
            }
            allTenantNames = namesBuilder.length() > 0 ? namesBuilder.toString() : null;

            runOnUiThread(() -> {
                bindRoomInfo();
                setupInitialIndices();
                calculatePreview();
            });
        });
    }

    private void bindRoomInfo() {
        tvCreateInvoiceTitle.setText("Chốt Điện Nước & Xuất Hóa Đơn");
        String tenantName = !TextUtils.isEmpty(allTenantNames) ? allTenantNames
                : (tenant != null ? tenant.getFullName() : "Chưa có người ở");
        tvCreateInvoiceSubtitle.setText("Phòng " + room.getRoomNumber() + " - Khách: " + tenantName);

        tvPriceBase.setText(df.format(room.getBasePrice()) + " đ");
        tvPriceElecUnit.setText(df.format(room.getElecUnitPrice()) + " đ/kWh");
        tvPriceWaterUnit.setText(df.format(room.getWaterUnitPrice()) + " đ/khối");

        double serviceFixed = room.getWifiFee() + room.getGarbageFee();
        tvPriceServiceFixed.setText(df.format(serviceFixed) + " đ (Wifi: " + df.format(room.getWifiFee()) + "đ, Rác: " + df.format(room.getGarbageFee()) + "đ)");

        double bikeTotal = room.getCurrentBikeCount() * room.getBikeUnitPrice();
        tvBikeDetailHeader.setText("Phí giữ xe (" + room.getCurrentBikeCount() + " xe x " + df.format(room.getBikeUnitPrice()) + " đ):");
        tvPriceBikeTotal.setText(df.format(bikeTotal) + " đ");
    }

    private void setupInitialIndices() {
        if (latestInvoice != null) {
            etOldElec.setText(String.valueOf(latestInvoice.getNewElec()));
            etOldWater.setText(String.valueOf(latestInvoice.getNewWater()));

            etNewElec.setText(String.valueOf(latestInvoice.getNewElec()));
            etNewWater.setText(String.valueOf(latestInvoice.getNewWater()));

            int nextMonth = latestInvoice.getMonth() + 1;
            int nextYear = latestInvoice.getYear();
            if (nextMonth > 12) {
                nextMonth = 1;
                nextYear++;
            }
            etInvoiceMonth.setText(String.valueOf(nextMonth));
            etInvoiceYear.setText(String.valueOf(nextYear));
            setDefaultDateRangeForPeriod(nextMonth, nextYear);
        } else {
            etOldElec.setText("0");
            etOldWater.setText("0");
            etNewElec.setText("0");
            etNewWater.setText("0");
        }
        etNewElec.selectAll();
    }

    private void calculatePreview() {
        if (room == null) return;

        int oldElec = parseInteger(etOldElec.getText() != null ? etOldElec.getText().toString() : "", 0);
        int newElec = parseInteger(etNewElec.getText() != null ? etNewElec.getText().toString() : "", oldElec);

        int oldWater = parseInteger(etOldWater.getText() != null ? etOldWater.getText().toString() : "", 0);
        int newWater = parseInteger(etNewWater.getText() != null ? etNewWater.getText().toString() : "", oldWater);

        int elecUsed = Math.max(0, newElec - oldElec);
        double elecTotal = elecUsed * room.getElecUnitPrice();

        int waterUsed = Math.max(0, newWater - oldWater);
        double waterTotal = waterUsed * room.getWaterUnitPrice();

        double roomPrice = room.getBasePrice();
        double serviceFixed = room.getWifiFee() + room.getGarbageFee();
        double bikeTotal = room.getCurrentBikeCount() * room.getBikeUnitPrice();

        double grandTotal = roomPrice + elecTotal + waterTotal + serviceFixed + bikeTotal;

        tvCalcRoomPrice.setText(df.format(roomPrice) + " đ");
        tvCalcElecLabel.setText("2. Tiền điện (" + elecUsed + " kWh x " + df.format(room.getElecUnitPrice()) + "đ):");
        tvCalcElecTotal.setText(df.format(elecTotal) + " đ");

        tvCalcWaterLabel.setText("3. Tiền nước (" + waterUsed + " khối x " + df.format(room.getWaterUnitPrice()) + "đ):");
        tvCalcWaterTotal.setText(df.format(waterTotal) + " đ");

        tvCalcServiceTotal.setText(df.format(serviceFixed) + " đ");
        tvCalcBikeLabel.setText("5. Tiền giữ xe (" + room.getCurrentBikeCount() + " xe):");
        tvCalcBikeTotal.setText(df.format(bikeTotal) + " đ");

        tvCalcGrandTotal.setText(df.format(grandTotal) + " đ");
    }

    private void handleSubmitInvoice() {
        if (room == null) return;

        String monthStr = etInvoiceMonth.getText() != null ? etInvoiceMonth.getText().toString().trim() : "";
        String yearStr = etInvoiceYear.getText() != null ? etInvoiceYear.getText().toString().trim() : "";
        String fromDateStr = etFromDate.getText() != null ? etFromDate.getText().toString().trim() : "";
        String toDateStr = etToDate.getText() != null ? etToDate.getText().toString().trim() : "";
        String oldElecStr = etOldElec.getText() != null ? etOldElec.getText().toString().trim() : "";
        String newElecStr = etNewElec.getText() != null ? etNewElec.getText().toString().trim() : "";
        String oldWaterStr = etOldWater.getText() != null ? etOldWater.getText().toString().trim() : "";
        String newWaterStr = etNewWater.getText() != null ? etNewWater.getText().toString().trim() : "";

        int month = parseInteger(monthStr, 0);
        int year = parseInteger(yearStr, 0);

        if (month < 1 || month > 12) {
            etInvoiceMonth.setError("Tháng phải từ 1 đến 12");
            etInvoiceMonth.requestFocus();
            return;
        }

        if (year < 2020 || year > 2100) {
            etInvoiceYear.setError("Năm không hợp lệ");
            etInvoiceYear.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(fromDateStr)) {
            Toast.makeText(this, "Vui lòng chọn ngày bắt đầu kỳ thanh toán!", Toast.LENGTH_SHORT).show();
            return;
        }

        if (TextUtils.isEmpty(toDateStr)) {
            Toast.makeText(this, "Vui lòng chọn ngày kết thúc kỳ thanh toán!", Toast.LENGTH_SHORT).show();
            return;
        }

        if (newElecStr.isEmpty()) {
            tilNewElec.setError("Vui lòng nhập chỉ số điện mới");
            etNewElec.requestFocus();
            return;
        }
        tilNewElec.setError(null);

        if (newWaterStr.isEmpty()) {
            tilNewWater.setError("Vui lòng nhập chỉ số nước mới");
            etNewWater.requestFocus();
            return;
        }
        tilNewWater.setError(null);

        int oldElec = parseInteger(oldElecStr, 0);
        int newElec = parseInteger(newElecStr, 0);
        if (newElec < oldElec) {
            tilNewElec.setError("Chỉ số mới (" + newElec + ") phải lớn hơn hoặc bằng chỉ số cũ (" + oldElec + ")");
            etNewElec.requestFocus();
            return;
        }

        int oldWater = parseInteger(oldWaterStr, 0);
        int newWater = parseInteger(newWaterStr, 0);
        if (newWater < oldWater) {
            tilNewWater.setError("Chỉ số mới (" + newWater + ") phải lớn hơn hoặc bằng chỉ số cũ (" + oldWater + ")");
            etNewWater.requestFocus();
            return;
        }

        int elecUsed = newElec - oldElec;
        double elecTotal = elecUsed * room.getElecUnitPrice();

        int waterUsed = newWater - oldWater;
        double waterTotal = waterUsed * room.getWaterUnitPrice();

        double roomPrice = room.getBasePrice();
        double serviceFixed = room.getWifiFee() + room.getGarbageFee();
        int bikeCount = room.getCurrentBikeCount();
        double bikeTotal = bikeCount * room.getBikeUnitPrice();

        double totalAmount = roomPrice + elecTotal + waterTotal + serviceFixed + bikeTotal;

        btnSubmitInvoice.setEnabled(false);

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            Invoice existingInvoice = db.invoiceDao().getInvoiceByRoomAndPeriod(room.getId(), month, year);
            if (existingInvoice != null) {
                runOnUiThread(() -> {
                    btnSubmitInvoice.setEnabled(true);
                    new AlertDialog.Builder(CreateInvoiceActivity.this)
                            .setTitle("Hóa đơn đã tồn tại")
                            .setMessage("Phòng này đã được xuất hóa đơn cho tháng " + month + "/" + year + " rồi! Bạn có muốn xem lại hóa đơn đó không?")
                            .setPositiveButton("Xem hóa đơn", (dialog, which) -> {
                                Intent intent = new Intent(CreateInvoiceActivity.this, InvoiceDetailActivity.class);
                                intent.putExtra(InvoiceDetailActivity.EXTRA_INVOICE_ID, existingInvoice.getId());
                                startActivity(intent);
                                finish();
                            })
                            .setNegativeButton("Hủy", null)
                            .show();
                });
                return;
            }

            Contract activeContract = db.contractDao().getActiveContractByRoom(room.getId());
            long resolvedOwnerId = room.getOwnerId();

            long newInvoiceId = System.currentTimeMillis();
            Invoice invoice = new Invoice(
                    resolvedOwnerId,
                    room.getId(),
                    month,
                    year,
                    oldElec,
                    newElec,
                    elecTotal,
                    oldWater,
                    newWater,
                    waterTotal,
                    bikeCount,
                    bikeTotal,
                    serviceFixed,
                    roomPrice,
                    totalAmount,
                    false,
                    0L,
                    System.currentTimeMillis()
            );
            invoice.setId(newInvoiceId);
            invoice.setRoomId(room.getId());
            invoice.setRoomNumber(room.getRoomNumber());
            invoice.setOwnerId(resolvedOwnerId);
            invoice.setContractId(activeContract != null ? activeContract.getId() : 0L);
            invoice.setTenantId(activeContract != null ? activeContract.getTenantId() : 0L);
            invoice.setBillingFromDate(fromDateStr);
            invoice.setBillingToDate(toDateStr);

            long invoiceId = db.invoiceDao().insert(invoice);
            FirestoreSyncManager.getInstance(CreateInvoiceActivity.this).syncInvoice(invoice);

            // Send real-time notification to all tenants in room with billing date range
            Set<Long> targetTenantIds = new HashSet<>();
            List<User> tenants = db.userDao().getTenantsByRoom(room.getId());
            if (tenants != null) {
                for (User t : tenants) {
                    if (t.getId() > 0) {
                        targetTenantIds.add(t.getId());
                    }
                }
            }
            if (activeContract != null && activeContract.getTenantId() > 0) {
                targetTenantIds.add(activeContract.getTenantId());
            }

            if (!targetTenantIds.isEmpty()) {
                String notifTitle = "Hóa đơn tiền phòng T" + month + "/" + year;
                String notifMsg = "Phòng " + room.getRoomNumber()
                        + " (Kỳ thanh toán: Từ " + fromDateStr + " đến " + toDateStr + ")"
                        + " có hóa đơn mới tổng cộng " + df.format(totalAmount) + " đ. Bấm để xem mã VietQR thanh toán.";
                for (Long targetTenantId : targetTenantIds) {
                    FirestoreSyncManager.getInstance(CreateInvoiceActivity.this)
                            .sendNotificationToTenant(targetTenantId, room.getId(), notifTitle, notifMsg, "NEW_INVOICE");
                }
            }

            runOnUiThread(() -> {
                Toast.makeText(CreateInvoiceActivity.this,
                        "Đã xuất hóa đơn tháng " + month + "/" + year + " thành công!",
                        Toast.LENGTH_SHORT).show();

                Intent intent = new Intent(CreateInvoiceActivity.this, InvoiceDetailActivity.class);
                intent.putExtra(InvoiceDetailActivity.EXTRA_INVOICE_ID, invoiceId);
                startActivity(intent);
                finish();
            });
        });
    }

    private int parseInteger(String val, int def) {
        try {
            return Integer.parseInt(val.trim());
        } catch (Exception e) {
            return def;
        }
    }
}
