package com.refind.app.ui.notification;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.refind.app.data.model.AppNotification;
import com.refind.app.databinding.ItemNotificationBinding;
import com.refind.app.util.DateUtils;

import java.util.ArrayList;
import java.util.List;

public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.ViewHolder> {

    public interface Listener {
        void onNotificationClick(AppNotification notification);
    }

    private final List<AppNotification> items = new ArrayList<>();
    private final Listener listener;

    public NotificationAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<AppNotification> notifications) {
        items.clear();
        if (notifications != null) {
            items.addAll(notifications);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemNotificationBinding binding = ItemNotificationBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppNotification notification = items.get(position);
        holder.binding.tvTitle.setText(notification.getTitle());
        holder.binding.tvBody.setText(notification.getBody());
        holder.binding.tvTime.setText(DateUtils.relative(notification.getCreatedAt()));
        holder.binding.unreadDot.setVisibility(notification.isRead() ? View.GONE : View.VISIBLE);
        holder.binding.tvIcon.setText(iconFor(notification.getType()));

        holder.itemView.setOnClickListener(v -> listener.onNotificationClick(notification));
    }

    private String iconFor(String type) {
        if (AppNotification.TYPE_MATCH.equals(type)) {
            return "✨";
        }
        if (AppNotification.TYPE_CLAIM.equals(type)) {
            return "✅";
        }
        if (AppNotification.TYPE_HANDOVER.equals(type)) {
            return "🤝";
        }
        return "ℹ️";
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemNotificationBinding binding;

        ViewHolder(ItemNotificationBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
