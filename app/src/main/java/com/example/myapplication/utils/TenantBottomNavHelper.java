package com.example.myapplication.utils;

import android.app.Activity;
import android.content.Intent;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.example.myapplication.R;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.data.entity.User;
import com.example.myapplication.ui.tenant.TenantMainActivity;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public final class TenantBottomNavHelper {

    public static final String EXTRA_SELECTED_TAB = "EXTRA_SELECTED_TAB";

    private TenantBottomNavHelper() {
    }

    public static void setup(Activity activity, int activeTabId) {
        if (activity == null) return;
        View container = activity.findViewById(R.id.layoutTenantBottomNavContainer);
        BottomNavigationView bottomNav = activity.findViewById(R.id.bottomNavTenant);
        if (container == null || bottomNav == null) return;

        SessionManager sessionManager = new SessionManager(activity);
        if (!"TENANT".equalsIgnoreCase(sessionManager.getRole())) {
            container.setVisibility(View.GONE);
            return;
        }

        container.setVisibility(View.VISIBLE);
        bottomNav.setOnItemSelectedListener(null);
        if (activeTabId != 0) {
            bottomNav.setSelectedItemId(activeTabId);
        }

        // Fetch unread & pending incident counts to display badges for tenant
        long tenantId = sessionManager.getUserId();
        if (tenantId > 0) {
            AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                AppDatabase db = AppDatabase.getInstance(activity);
                User tenant = db.userDao().getUserById(tenantId);
                int unreadCount;
                int pendingIncidents = 0;
                if (tenant != null && tenant.getRoomId() != null && tenant.getRoomId() > 0) {
                    unreadCount = db.notificationDao()
                            .getUnreadCountForTenantWithRoom(tenantId, tenant.getRoomId(), tenant.getJoinedAt());
                    pendingIncidents = db.incidentReportDao().getPendingCountByRoom(tenant.getRoomId());
                } else {
                    unreadCount = db.notificationDao()
                            .getUnreadCountForTenantWithoutRoom(tenantId);
                }
                final int finalPendingIncidents = pendingIncidents;
                activity.runOnUiThread(() -> {
                    updateNotificationBadge(activity, unreadCount);
                    updateIncidentBadge(activity, finalPendingIncidents);
                });
            });
        }

        bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (activity instanceof TenantMainActivity) {
                return true;
            }
            Intent intent = new Intent(activity, TenantMainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            intent.putExtra(EXTRA_SELECTED_TAB, itemId);
            activity.startActivity(intent);
            return true;
        });
    }

    public static void updateNotificationBadge(Activity activity, int unreadCount) {
        if (activity == null) return;
        BottomNavigationView bottomNav = activity.findViewById(R.id.bottomNavTenant);
        if (bottomNav == null) return;

        BadgeDrawable badge = bottomNav.getOrCreateBadge(R.id.nav_notifications);
        if (unreadCount > 0) {
            badge.setVisible(true);
            badge.setNumber(unreadCount);
            badge.setBackgroundColor(ContextCompat.getColor(activity, R.color.red_danger));
            badge.setBadgeTextColor(ContextCompat.getColor(activity, R.color.white));
        } else {
            badge.setVisible(false);
            badge.clearNumber();
        }
    }

    public static void updateIncidentBadge(Activity activity, int pendingCount) {
        if (activity == null) return;
        BottomNavigationView bottomNav = activity.findViewById(R.id.bottomNavTenant);
        if (bottomNav == null) return;

        BadgeDrawable badge = bottomNav.getOrCreateBadge(R.id.nav_report);
        if (pendingCount > 0) {
            badge.setVisible(true);
            badge.setNumber(pendingCount);
            badge.setBackgroundColor(ContextCompat.getColor(activity, R.color.red_danger));
            badge.setBadgeTextColor(ContextCompat.getColor(activity, R.color.white));
        } else {
            badge.setVisible(false);
            badge.clearNumber();
        }
    }
}
