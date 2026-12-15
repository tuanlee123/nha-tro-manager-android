package com.example.myapplication.ui.owner;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.entity.AppNotification;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder> {

    public interface OnNotificationClickListener {
        void onNotificationClick(AppNotification notification);
    }

    private final List<AppNotification> notifications = new ArrayList<>();
    private final OnNotificationClickListener listener;
    private final SimpleDateFormat sdf = new SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault());

    public NotificationAdapter(OnNotificationClickListener listener) {
        this.listener = listener;
    }

    public void setData(List<AppNotification> newNotifications) {
        notifications.clear();
        if (newNotifications != null) {
            notifications.addAll(newNotifications);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public NotificationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_notification, parent, false);
        return new NotificationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NotificationViewHolder holder, int position) {
        AppNotification notification = notifications.get(position);

        holder.tvNotifTitle.setText(notification.getTitle() != null ? notification.getTitle() : "Thông báo hệ thống");
        holder.tvNotifMessage.setText(notification.getMessage() != null ? notification.getMessage() : "");
        holder.tvNotifTime.setText(notification.getCreatedAt() > 0 ? sdf.format(new Date(notification.getCreatedAt())) : "");

        if (!notification.isRead()) {
            holder.viewUnreadDot.setVisibility(View.VISIBLE);
            holder.cardNotificationItem.setCardBackgroundColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.gray_bg));
        } else {
            holder.viewUnreadDot.setVisibility(View.GONE);
            holder.cardNotificationItem.setCardBackgroundColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.card_bg));
        }

        holder.cardNotificationItem.setOnClickListener(v -> {
            if (listener != null) {
                listener.onNotificationClick(notification);
            }
        });
    }

    @Override
    public int getItemCount() {
        return notifications.size();
    }

    static class NotificationViewHolder extends RecyclerView.ViewHolder {
        MaterialCardView cardNotificationItem;
        View viewUnreadDot;
        TextView tvNotifTitle;
        TextView tvNotifTime;
        TextView tvNotifMessage;

        NotificationViewHolder(@NonNull View itemView) {
            super(itemView);
            cardNotificationItem = itemView.findViewById(R.id.cardNotificationItem);
            viewUnreadDot = itemView.findViewById(R.id.viewUnreadDot);
            tvNotifTitle = itemView.findViewById(R.id.tvNotifTitle);
            tvNotifTime = itemView.findViewById(R.id.tvNotifTime);
            tvNotifMessage = itemView.findViewById(R.id.tvNotifMessage);
        }
    }
}
