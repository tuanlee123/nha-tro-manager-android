package com.example.myapplication.ui.owner;

import android.content.Context;
import android.graphics.Bitmap;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.entity.IncidentReport;
import com.example.myapplication.utils.ImageBase64Helper;

import java.util.ArrayList;
import java.util.List;

public class IncidentReportAdapter extends RecyclerView.Adapter<IncidentReportAdapter.IncidentViewHolder> {

    public interface OnIncidentClickListener {
        void onIncidentClick(IncidentReport report);
    }

    private final List<IncidentReport> items = new ArrayList<>();
    private final OnIncidentClickListener listener;
    private final boolean isTenantView;

    public IncidentReportAdapter(boolean isTenantView, OnIncidentClickListener listener) {
        this.isTenantView = isTenantView;
        this.listener = listener;
    }

    public void setData(List<IncidentReport> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public IncidentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_incident_report, parent, false);
        return new IncidentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull IncidentViewHolder holder, int position) {
        IncidentReport report = items.get(position);
        Context context = holder.itemView.getContext();

        String roomLabel = !TextUtils.isEmpty(report.getRoomNumber())
                ? "Phòng " + report.getRoomNumber()
                : "Phòng #" + report.getRoomId();
        holder.tvRoomNumber.setText(roomLabel);

        String tenantName = !TextUtils.isEmpty(report.getTenantName()) ? report.getTenantName() : "Khách thuê";
        holder.tvTenantName.setText("Người báo: " + tenantName);
        holder.tvDescription.setText(!TextUtils.isEmpty(report.getDescription()) ? report.getDescription() : "");

        String incidentDate = !TextUtils.isEmpty(report.getIncidentDate()) ? report.getIncidentDate() : "-";
        String reportDate = !TextUtils.isEmpty(report.getReportDate()) ? report.getReportDate() : "-";
        holder.tvDates.setText("Xảy ra: " + incidentDate + " • Báo lúc: " + reportDate);

        String status = report.getStatus();
        if (IncidentReport.STATUS_RESOLVED.equals(status)) {
            holder.tvStatusBadge.setText("ĐÃ XỬ LÝ");
            holder.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_paid);
            holder.tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.black));
        } else if (IncidentReport.STATUS_RECEIVED.equals(status)) {
            holder.tvStatusBadge.setText(isTenantView ? "ĐÃ NHẬN BÁO CÁO" : "ĐÃ TIẾP NHẬN");
            holder.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_received);
            holder.tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.blue_primary));
        } else {
            holder.tvStatusBadge.setText("CHỜ TIẾP NHẬN");
            holder.tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_debt);
            holder.tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.red_danger));
        }

        Bitmap thumb = ImageBase64Helper.base64ToBitmap(report.getImageData());
        if (thumb != null) {
            holder.ivThumbnail.setVisibility(View.VISIBLE);
            holder.ivThumbnail.setImageBitmap(thumb);
        } else {
            holder.ivThumbnail.setVisibility(View.GONE);
            holder.ivThumbnail.setImageDrawable(null);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onIncidentClick(report);
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class IncidentViewHolder extends RecyclerView.ViewHolder {
        final TextView tvRoomNumber;
        final TextView tvStatusBadge;
        final TextView tvTenantName;
        final TextView tvDescription;
        final TextView tvDates;
        final ImageView ivThumbnail;

        IncidentViewHolder(@NonNull View itemView) {
            super(itemView);
            tvRoomNumber = itemView.findViewById(R.id.tvIncidentRoomNumber);
            tvStatusBadge = itemView.findViewById(R.id.tvIncidentStatusBadge);
            tvTenantName = itemView.findViewById(R.id.tvIncidentTenantName);
            tvDescription = itemView.findViewById(R.id.tvIncidentDescription);
            tvDates = itemView.findViewById(R.id.tvIncidentDates);
            ivThumbnail = itemView.findViewById(R.id.ivIncidentThumbnail);
        }
    }
}
