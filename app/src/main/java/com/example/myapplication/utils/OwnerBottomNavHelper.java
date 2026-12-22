package com.example.myapplication.utils;

import android.app.Activity;
import android.content.Intent;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.example.myapplication.R;
import com.example.myapplication.data.database.AppDatabase;
import com.example.myapplication.ui.owner.OwnerMainActivity;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public final class OwnerBottomNavHelper {

    public static final String EXTRA_SELECTED_TAB = "EXTRA_SELECTED_TAB";

    private OwnerBottomNavHelper() {
    }

    public static void setup(Activity activity, int activeTabId) {
        if (activity == null) return;
        View container = activity.findViewById(R.id.layoutBottomNavContainer);
        BottomNavigationView bottomNav = activity.findViewById(R.id.bottomNavOwner);
        if (container == null || bottomNav == null) return;

        SessionManager sessionManager = new SessionManager(activity);
        if (!"OWNER".equalsIgnoreCase(sessionManager.getRole())) {
            container.setVisibility(View.GONE);
            return;
        }

        container.setVisibility(View.VISIBLE);
        bottomNav.setOnItemSelectedListener(null);
        if (activeTabId != 0) {
            bottomNav.setSelectedItemId(activeTabId);
        }

        // Fetch unread & pending incident counts to display badges
        long ownerId = sessionManager.getUserId();
        if (ownerId > 0) {
            AppDatabase.getDatabaseWriteExecutor().execute(() -> {
                AppDatabase db = AppDatabase.getInstance(activity);
                int unreadCount = db.notificationDao().getUnreadCountForOwner(ownerId);
                int pendingIncidents = db.incidentReportDao().getPendingCountByOwner(ownerId);
                activity.runOnUiThread(() -> {
                    updateNotificationBadge(activity, unreadCount);
                    updateIncidentBadge(activity, pendingIncidents);
                });
            });
        }

        bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (activity instanceof OwnerMainActivity) {
                return true;
            }
            Intent intent = new Intent(activity, OwnerMainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION);
            intent.putExtra(EXTRA_SELECTED_TAB, itemId);
            activity.startActivity(intent);
            return true;
        });
    }

    public static void updateNotificationBadge(Activity activity, int unreadCount) {
        if (activity == null) return;
        BottomNavigationView bottomNav = activity.findViewById(R.id.bottomNavOwner);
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
        BottomNavigationView bottomNav = activity.findViewById(R.id.bottomNavOwner);
        if (bottomNav == null) return;

        BadgeDrawable badge = bottomNav.getOrCreateBadge(R.id.nav_incidents);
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
