package com.refind.app.ui.item;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.refind.app.R;
import com.refind.app.databinding.ActivityItemsBinding;
import com.refind.app.data.model.Item;
import com.refind.app.data.repository.ItemRepository;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;

import java.util.List;

public class ItemsActivity extends AppCompatActivity {

    private ActivityItemsBinding binding;
    private ItemRepository repository;
    private ItemAdapter adapter;
    private ListenerRegistration registration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityItemsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        repository = new ItemRepository();

        adapter = new ItemAdapter(new ItemAdapter.Listener() {
            @Override
            public void onItemClick(Item item) {
                Intent intent = new Intent(ItemsActivity.this, ItemFormActivity.class);
                intent.putExtra(Constants.EXTRA_ITEM_ID, item.getId());
                startActivity(intent);
            }

            @Override
            public void onDeleteClick(Item item) {
                confirmDelete(item);
            }
        });
        binding.rvItems.setLayoutManager(new LinearLayoutManager(this));
        binding.rvItems.setAdapter(adapter);

        binding.btnBack.setOnClickListener(v -> finish());
        binding.fabAdd.setOnClickListener(v ->
                startActivity(new Intent(this, ItemFormActivity.class)));

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        registration = repository.listenItems(user.getUid(), new RepositoryCallback<List<Item>>() {
            @Override
            public void onSuccess(List<Item> data) {
                adapter.submit(data);
                binding.tvEmpty.setVisibility(
                        data == null || data.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message) {
            }
        });
    }

    private void confirmDelete(Item item) {
        if (item == null || item.getId() == null) {
            return;
        }
        String name = item.getName() == null ? "" : item.getName();
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_item_confirm_title)
                .setMessage(getString(R.string.delete_item_confirm_message, name))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete_item, (dialog, which) ->
                        repository.deleteItem(item.getId(), new RepositoryCallback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                Toast.makeText(ItemsActivity.this, R.string.item_deleted, Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String message) {
                                Toast.makeText(ItemsActivity.this, message, Toast.LENGTH_SHORT).show();
                            }
                        }))
                .show();
    }

    @Override
    protected void onDestroy() {
        if (registration != null) {
            registration.remove();
        }
        super.onDestroy();
    }
}
