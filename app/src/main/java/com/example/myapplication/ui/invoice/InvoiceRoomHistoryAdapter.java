package com.example.myapplication.ui.invoice;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.entity.Invoice;
import com.google.android.material.card.MaterialCardView;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Adapter riêng cho màn hình "Lịch sử hóa đơn theo phòng".
 * (Không dùng lại InvoiceHistoryAdapter vì RevenueStatsActivity và TenantMainActivity đang dùng.)
 */
public class InvoiceRoomHistoryAdapter extends RecyclerView.Adapter<InvoiceRoomHistoryAdapter.VH> {

    public interface OnInvoiceClickListener {
        void onInvoiceClick(Invoice invoice);
    }

    private final List<Invoice> items = new ArrayList<>();
    private final OnInvoiceClickListener listener;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

    public InvoiceRoomHistoryAdapter(OnInvoiceClickListener listener) {
        this.listener = listener;
    }

    /** Định dạng tiền kiểu 2.335.000 (dấu chấm ngăn cách hàng nghìn). */
    public static String formatMoney(double value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.getDefault());
        symbols.setGroupingSeparator('.');
        return new DecimalFormat("#,###", symbols).format(value);
    }

    public void submit(List<Invoice> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_invoice_room_history, parent, false);
        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Invoice inv = items.get(position);
        Context ctx = h.itemView.getContext();

        h.tvMonthYear.setText(ctx.getString(R.string.inv_hist_month_year, inv.getMonth(), inv.getYear()));

        int elecUsed = Math.max(0, inv.getNewElec() - inv.getOldElec());
        int waterUsed = Math.max(0, inv.getNewWater() - inv.getOldWater());
        h.tvUsage.setText(ctx.getString(R.string.inv_hist_usage, elecUsed, waterUsed, inv.getBikeCount()));

        h.tvTotal.setText(ctx.getString(R.string.inv_hist_money, formatMoney(inv.getTotalAmount())));

        if (inv.isPaid()) {
            h.tvStatus.setText(R.string.inv_hist_badge_paid);
            h.tvStatus.setBackground(ContextCompat.getDrawable(ctx, R.drawable.bg_badge_paid));
            h.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_paid));
            h.tvTotal.setTextColor(ContextCompat.getColor(ctx, R.color.status_paid));
            if (inv.getPaidAt() > 0) {
                h.tvDate.setText(ctx.getString(R.string.inv_hist_paid_on, dateFormat.format(new Date(inv.getPaidAt()))));
            } else {
                h.tvDate.setText(R.string.inv_hist_paid_no_date);
            }
        } else {
            h.tvStatus.setText(R.string.inv_hist_badge_unpaid);
            h.tvStatus.setBackground(ContextCompat.getDrawable(ctx, R.drawable.bg_badge_unpaid));
            h.tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_unpaid));
            h.tvTotal.setTextColor(ContextCompat.getColor(ctx, R.color.status_unpaid));
            if (inv.getCreatedAt() > 0) {
                h.tvDate.setText(ctx.getString(R.string.inv_hist_created_on, dateFormat.format(new Date(inv.getCreatedAt()))));
            } else {
                h.tvDate.setText(R.string.inv_hist_unpaid_no_date);
            }
        }

        h.card.setOnClickListener(v -> {
            if (listener != null) {
                listener.onInvoiceClick(inv);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final TextView tvMonthYear;
        final TextView tvStatus;
        final TextView tvUsage;
        final TextView tvDate;
        final TextView tvTotal;

        VH(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.cardHistItem);
            tvMonthYear = itemView.findViewById(R.id.tvHistMonthYear);
            tvStatus = itemView.findViewById(R.id.tvHistStatus);
            tvUsage = itemView.findViewById(R.id.tvHistUsage);
            tvDate = itemView.findViewById(R.id.tvHistDate);
            tvTotal = itemView.findViewById(R.id.tvHistTotal);
        }
    }
}