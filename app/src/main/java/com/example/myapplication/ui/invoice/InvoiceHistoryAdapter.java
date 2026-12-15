package com.example.myapplication.ui.invoice;

import android.text.TextUtils;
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
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class InvoiceHistoryAdapter extends RecyclerView.Adapter<InvoiceHistoryAdapter.InvoiceViewHolder> {

    public interface OnInvoiceClickListener {
        void onInvoiceClick(Invoice invoice);
    }

    private final List<Invoice> invoices = new ArrayList<>();
    private final Map<Long, String> roomNumberMap = new HashMap<>();
    private final OnInvoiceClickListener listener;
    private boolean isTenantView = false;
    private final DecimalFormat df = new DecimalFormat("#,###");
    private final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

    public InvoiceHistoryAdapter(OnInvoiceClickListener listener) {
        this.listener = listener;
    }

    public InvoiceHistoryAdapter(OnInvoiceClickListener listener, boolean isTenantView) {
        this.listener = listener;
        this.isTenantView = isTenantView;
    }

    public void setTenantView(boolean isTenantView) {
        this.isTenantView = isTenantView;
    }

    public void setData(List<Invoice> newInvoices, Map<Long, String> newRoomMap) {
        invoices.clear();
        if (newInvoices != null) {
            invoices.addAll(newInvoices);
        }
        roomNumberMap.clear();
        if (newRoomMap != null) {
            roomNumberMap.putAll(newRoomMap);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public InvoiceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_invoice_history, parent, false);
        return new InvoiceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull InvoiceViewHolder holder, int position) {
        Invoice invoice = invoices.get(position);

        String roomNum = roomNumberMap.get(invoice.getRoomId());
        if (TextUtils.isEmpty(roomNum)) {
            roomNum = invoice.getRoomNumber();
        }
        if (TextUtils.isEmpty(roomNum)) {
            roomNum = String.valueOf(invoice.getRoomId());
        }
        String displayRoom = roomNum.trim().toLowerCase(Locale.getDefault()).startsWith("phòng")
                ? roomNum.trim()
                : "Phòng " + roomNum.trim();
        holder.tvHistoryRoomNumber.setText(displayRoom);
        holder.tvHistoryMonthYear.setText(String.format(Locale.getDefault(), "• Tháng %02d/%d", invoice.getMonth(), invoice.getYear()));

        int elecUsed = invoice.getNewElec() - invoice.getOldElec();
        int waterUsed = invoice.getNewWater() - invoice.getOldWater();
        holder.tvHistoryBriefUsage.setText(String.format(Locale.getDefault(),
                "Điện: %d kWh • Nước: %d khối • Xe: %d chiếc",
                elecUsed, waterUsed, invoice.getBikeCount()));

        holder.tvHistoryTotalAmount.setText(df.format(invoice.getTotalAmount()) + " đ");

        if (invoice.isPaid()) {
            holder.tvHistoryStatusBadge.setText(isTenantView ? "ĐÃ THANH TOÁN" : "ĐÃ THU");
            holder.tvHistoryStatusBadge.setBackground(ContextCompat.getDrawable(holder.itemView.getContext(), R.drawable.bg_badge_paid));
            holder.tvHistoryStatusBadge.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.black));
            holder.tvHistoryTotalAmount.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.black));

            if (invoice.getPaidAt() > 0) {
                holder.tvHistoryDate.setText("Đã thu: " + sdf.format(new Date(invoice.getPaidAt())));
            } else {
                holder.tvHistoryDate.setText("Đã thanh toán");
            }
        } else {
            holder.tvHistoryStatusBadge.setText(isTenantView ? "CHƯA THANH TOÁN" : "CHƯA THU");
            holder.tvHistoryStatusBadge.setBackground(ContextCompat.getDrawable(holder.itemView.getContext(), R.drawable.bg_badge_unpaid));
            holder.tvHistoryStatusBadge.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), isTenantView ? R.color.red_danger : R.color.black));
            holder.tvHistoryTotalAmount.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.black));

            if (invoice.getCreatedAt() > 0) {
                holder.tvHistoryDate.setText("Lập ngày: " + sdf.format(new Date(invoice.getCreatedAt())));
            } else {
                holder.tvHistoryDate.setText("Chưa thanh toán");
            }
        }

        holder.cardInvoiceHistoryItem.setOnClickListener(v -> {
            if (listener != null) {
                listener.onInvoiceClick(invoice);
            }
        });
    }

    @Override
    public int getItemCount() {
        return invoices.size();
    }

    static class InvoiceViewHolder extends RecyclerView.ViewHolder {
        MaterialCardView cardInvoiceHistoryItem;
        TextView tvHistoryRoomNumber;
        TextView tvHistoryMonthYear;
        TextView tvHistoryStatusBadge;
        TextView tvHistoryBriefUsage;
        TextView tvHistoryDate;
        TextView tvHistoryTotalAmount;

        InvoiceViewHolder(@NonNull View itemView) {
            super(itemView);
            cardInvoiceHistoryItem = itemView.findViewById(R.id.cardInvoiceHistoryItem);
            tvHistoryRoomNumber = itemView.findViewById(R.id.tvHistoryRoomNumber);
            tvHistoryMonthYear = itemView.findViewById(R.id.tvHistoryMonthYear);
            tvHistoryStatusBadge = itemView.findViewById(R.id.tvHistoryStatusBadge);
            tvHistoryBriefUsage = itemView.findViewById(R.id.tvHistoryBriefUsage);
            tvHistoryDate = itemView.findViewById(R.id.tvHistoryDate);
            tvHistoryTotalAmount = itemView.findViewById(R.id.tvHistoryTotalAmount);
        }
    }
}
