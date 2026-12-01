package com.refind.app.ui.item;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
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

        adapter = new ItemAdapter(item -> {
            Intent intent = new Intent(this, ItemFormActivity.class);
            intent.putExtra(Constants.EXTRA_ITEM_ID, item.getId());
            startActivity(intent);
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

    @Override
    protected void onDestroy() {
        if (registration != null) {
            registration.remove();
        }
        super.onDestroy();
    }
}
