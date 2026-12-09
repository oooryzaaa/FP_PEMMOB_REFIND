package com.refind.app.ui.item;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.refind.app.R;
import com.refind.app.data.model.Item;
import com.refind.app.databinding.ItemItemBinding;

import java.util.ArrayList;
import java.util.List;

public class ItemAdapter extends RecyclerView.Adapter<ItemAdapter.ViewHolder> {

    public interface Listener {
        void onItemClick(Item item);

        void onDeleteClick(Item item);
    }

    private final List<Item> items = new ArrayList<>();
    private final Listener listener;

    public ItemAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<Item> data) {
        items.clear();
        if (data != null) {
            items.addAll(data);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemItemBinding binding = ItemItemBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Item item = items.get(position);
        holder.binding.tvName.setText(item.getName());
        holder.binding.tvMeta.setText(
                (item.getCategory() == null ? "Barang" : item.getCategory())
                        + (item.getColor() == null ? "" : " · " + item.getColor()));

        boolean hasNfc = item.getNfcTagId() != null && !item.getNfcTagId().isEmpty();
        holder.binding.tvNfc.setText(hasNfc ? R.string.nfc_available : R.string.nfc_not_set);

        if (item.getPhotoUrl() != null && !item.getPhotoUrl().isEmpty()) {
            Glide.with(holder.binding.ivPhoto)
                    .load(item.getPhotoUrl())
                    .centerCrop()
                    .into(holder.binding.ivPhoto);
        } else {
            holder.binding.ivPhoto.setImageDrawable(null);
        }

        holder.itemView.setOnClickListener(v -> listener.onItemClick(item));
        holder.binding.btnEdit.setOnClickListener(v -> listener.onItemClick(item));
        holder.binding.btnDelete.setOnClickListener(v -> listener.onDeleteClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemItemBinding binding;

        ViewHolder(ItemItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
