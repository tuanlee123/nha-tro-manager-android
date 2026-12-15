package com.example.myapplication.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.data.FirestoreSyncManager;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.User;
import com.example.myapplication.ui.owner.OwnerMainActivity;
import com.example.myapplication.ui.tenant.TenantMainActivity;
import com.example.myapplication.utils.SessionManager;

public class LoginActivity extends AppCompatActivity {

    private EditText etPhone;
    private EditText etPassword;
    private Button btnLogin;
    private TextView tvGoToRegister;
    private TextView tvForgotPassword;

    private AppDatabase db;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        db = AppDatabase.getInstance(this);

        // Check if already logged in
        if (sessionManager.isLoggedIn()) {
            navigateByRole(sessionManager.getRole(), sessionManager.getRoomId());
            finish();
            return;
        }

        setContentView(R.layout.activity_login);

        // Start Firestore real-time synchronization
        FirestoreSyncManager.getInstance(this).startRealtimeSync();

        initViews();
        setupListeners();
    }

    private void initViews() {
        etPhone = findViewById(R.id.etPhone);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        tvGoToRegister = findViewById(R.id.tvGoToRegister);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
    }

    private void setupListeners() {
        btnLogin.setOnClickListener(v -> handleLogin());

        tvGoToRegister.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            startActivity(intent);
        });

        if (tvForgotPassword != null) {
            tvForgotPassword.setOnClickListener(v -> showForgotPasswordDialog());
        }
    }

    private void handleLogin() {
        String phone = etPhone.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (TextUtils.isEmpty(phone)) {
            etPhone.setError("Vui lòng nhập số điện thoại");
            etPhone.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)) {
            etPassword.setError("Vui lòng nhập mật khẩu");
            etPassword.requestFocus();
            return;
        }

        btnLogin.setEnabled(false);

        AppDatabase.getDatabaseWriteExecutor().execute(() -> {
            User user = db.userDao().login(phone, password);
            if (user != null) {
                runOnUiThread(() -> {
                    btnLogin.setEnabled(true);
                    onLoginSuccess(user);
                });
            } else {
                // Check if user exists on Cloud Firestore (for cross-device login)
                FirestoreSyncManager.getInstance(LoginActivity.this).fetchAndSaveUserByPhone(phone, remoteUser -> {
                    btnLogin.setEnabled(true);
                    if (remoteUser != null && password.equals(remoteUser.getPassword())) {
                        onLoginSuccess(remoteUser);
                    } else {
                        Toast.makeText(LoginActivity.this,
                                "Số điện thoại hoặc mật khẩu không chính xác!",
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private void onLoginSuccess(User user) {
        AlertDialog progressDialog = new AlertDialog.Builder(this)
                .setTitle("Đồng bộ dữ liệu")
                .setMessage("Đang tải dữ liệu từ máy chủ đám mây, vui lòng đợi trong giây lát...")
                .setCancelable(false)
                .show();

        Runnable onDataFetched = () -> {
            if (!isFinishing() && !isDestroyed()) {
                try {
                    progressDialog.dismiss();
                } catch (Exception ignored) {
                }
            }
            sessionManager.createLoginSession(
                    user.getId(),
                    user.getRole(),
                    user.getRoomId(),
                    user.getFullName(),
                    user.getPhone()
            );
            Toast.makeText(LoginActivity.this,
                    "Đăng nhập thành công! Xin chào " + user.getFullName(),
                    Toast.LENGTH_SHORT).show();
            navigateByRole(user.getRole(), user.getRoomId() != null ? user.getRoomId() : -1L);
            finish();
        };

        if ("OWNER".equalsIgnoreCase(user.getRole())) {
            FirestoreSyncManager.getInstance(this).fetchOwnerDataFromFirestore(user.getId(), onDataFetched);
        } else {
            FirestoreSyncManager.getInstance(this).fetchTenantDataFromFirestore(user, onDataFetched);
        }
    }

    private void navigateByRole(String role, long roomId) {
        if ("OWNER".equalsIgnoreCase(role)) {
            Intent intent = new Intent(this, OwnerMainActivity.class);
            startActivity(intent);
        } else {
            // Role TENANT
            Intent intent = new Intent(this, TenantMainActivity.class);
            startActivity(intent);
        }
    }

    private void showForgotPasswordDialog() {
        android.view.View view = getLayoutInflater().inflate(R.layout.dialog_forgot_password, null);
        EditText etForgotPhone = view.findViewById(R.id.etForgotPhone);
        EditText etForgotPrevPassword = view.findViewById(R.id.etForgotPrevPassword);
        EditText etForgotNewPassword = view.findViewById(R.id.etForgotNewPassword);
        EditText etForgotConfirmPassword = view.findViewById(R.id.etForgotConfirmPassword);
        Button btnCancel = view.findViewById(R.id.btnCancelForgot);
        Button btnSubmit = view.findViewById(R.id.btnSubmitForgot);

        if (etPhone != null && etPhone.getText() != null && !TextUtils.isEmpty(etPhone.getText().toString().trim())) {
            etForgotPhone.setText(etPhone.getText().toString().trim());
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(view)
                .create();

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnSubmit.setOnClickListener(v -> {
            String phone = etForgotPhone.getText().toString().trim();
            String prevPassword = etForgotPrevPassword.getText().toString().trim();
            String newPassword = etForgotNewPassword.getText().toString().trim();
            String confirmPassword = etForgotConfirmPassword.getText().toString().trim();

            if (TextUtils.isEmpty(phone)) {
                etForgotPhone.setError("Vui lòng nhập số điện thoại");
                etForgotPhone.requestFocus();
                return;
            }

            if (TextUtils.isEmpty(prevPassword)) {
                etForgotPrevPassword.setError("Vui lòng nhập mật khẩu gần nhất");
                etForgotPrevPassword.requestFocus();
                return;
            }

            if (TextUtils.isEmpty(newPassword) || newPassword.length() < 4) {
                etForgotNewPassword.setError("Mật khẩu mới tối thiểu 4 ký tự");
                etForgotNewPassword.requestFocus();
                return;
            }

            if (!newPassword.equals(confirmPassword)) {
                etForgotConfirmPassword.setError("Mật khẩu xác nhận không khớp");
                etForgotConfirmPassword.requestFocus();
                return;
            }

            btnSubmit.setEnabled(false);

            AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                User user = db.userDao().getUserByPhone(phone);
                if (user != null) {
                    processPasswordReset(user, prevPassword, newPassword, dialog, btnSubmit);
                } else {
                    FirestoreSyncManager.getInstance(LoginActivity.this).fetchAndSaveUserByPhone(phone, remoteUser -> {
                        if (remoteUser != null) {
                            processPasswordReset(remoteUser, prevPassword, newPassword, dialog, btnSubmit);
                        } else {
                            runOnUiThread(() -> {
                                btnSubmit.setEnabled(true);
                                Toast.makeText(LoginActivity.this, "Số điện thoại không tồn tại trên hệ thống!", Toast.LENGTH_SHORT).show();
                            });
                        }
                    });
                }
            });
        });

        dialog.show();
    }

    private void processPasswordReset(User user, String prevInput, String newPass, AlertDialog dialog, Button btnSubmit) {
        String expectedPrev = user.getPreviousPassword();
        boolean isMatch = false;

        if (!TextUtils.isEmpty(expectedPrev)) {
            isMatch = prevInput.equals(expectedPrev);
        } else {
            // Nếu chưa từng đổi lần nào, kiểm tra với password hiện tại
            isMatch = prevInput.equals(user.getPassword());
        }

        if (!isMatch) {
            runOnUiThread(() -> {
                btnSubmit.setEnabled(true);
                Toast.makeText(LoginActivity.this, "Mật khẩu gần nhất không chính xác", Toast.LENGTH_LONG).show();
            });
            return;
        }

        user.setPreviousPassword(user.getPassword());
        user.setPassword(newPass);
        db.userDao().update(user);
        FirestoreSyncManager.getInstance(LoginActivity.this).syncUser(user);

        runOnUiThread(() -> {
            btnSubmit.setEnabled(true);
            if (dialog != null && dialog.isShowing()) {
                dialog.dismiss();
            }
            Toast.makeText(LoginActivity.this, "Khôi phục mật khẩu thành công!", Toast.LENGTH_SHORT).show();
        });
    }
}
