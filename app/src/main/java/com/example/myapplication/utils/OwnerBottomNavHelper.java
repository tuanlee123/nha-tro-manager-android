package com.example.myapplication.utils;

import android.app.Activity;
import android.content.Intent;
import android.view.View;

import com.example.myapplication.R;
import com.example.myapplication.ui.owner.OwnerMainActivity;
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
}
