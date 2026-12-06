package com.refind.app.ui.report;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.refind.app.data.model.Report;
import com.refind.app.databinding.ItemReportBinding;
import com.refind.app.ui.common.UiUtils;
import com.refind.app.util.DateUtils;

import java.util.ArrayList;
import java.util.List;

public class ReportAdapter extends RecyclerView.Adapter<ReportAdapter.ViewHolder> {

    public interface Listener {
        void onReportClick(Report report);
    }

    private final List<Report> items = new ArrayList<>();
    private final Listener listener;

    public ReportAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<Report> reports) {
        items.clear();
        if (reports != null) {
            items.addAll(reports);
        }
        notifyDataSetChanged();
    }

    public int getItemCountSafe() {
        return items.size();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemReportBinding binding = ItemReportBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Report report = items.get(position);
        holder.binding.tvName.setText(report.getItemName());

        UiUtils.applyReportBadge(holder.binding.tvBadge, report.getType());
        UiUtils.applyStatusChip(holder.binding.tvStatus, report.getStatus());
        holder.binding.tvMeta.setText(
                UiUtils.reportMeta(report) + " · " + DateUtils.relative(report.getCreatedAt()));
        holder.binding.tvDescription.setText(report.getDescription());

        if (report.getPhotoUrl() != null && !report.getPhotoUrl().isEmpty()) {
            Glide.with(holder.binding.ivPhoto)
                    .load(report.getPhotoUrl())
                    .centerCrop()
                    .into(holder.binding.ivPhoto);
        } else {
            holder.binding.ivPhoto.setImageDrawable(null);
        }

        holder.itemView.setOnClickListener(v -> listener.onReportClick(report));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemReportBinding binding;

        ViewHolder(ItemReportBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
