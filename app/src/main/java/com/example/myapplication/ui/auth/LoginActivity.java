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
    }

    private void setupListeners() {
        btnLogin.setOnClickListener(v -> handleLogin());

        tvGoToRegister.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            startActivity(intent);
        });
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
}
