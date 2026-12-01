package com.refind.app.ui.item;

import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;
import com.refind.app.R;
import com.refind.app.data.model.Item;
import com.refind.app.data.repository.ItemRepository;
import com.refind.app.databinding.ActivityItemFormBinding;
import com.refind.app.sensor.NfcHelper;
import com.refind.app.util.Constants;
import com.refind.app.util.RepositoryCallback;

import java.io.InputStream;

public class ItemFormActivity extends AppCompatActivity {

    private ActivityItemFormBinding binding;
    private ItemRepository repository;
    private Bitmap selectedPhoto;
    private String editItemId;
    private Item editingItem;

    private boolean waitingForNfc = false;
    private String pendingItemId;
    private NfcAdapter nfcAdapter;
    private PendingIntent nfcPendingIntent;
    private IntentFilter[] nfcFilters;
    private AlertDialog nfcDialog;

    private final ActivityResultLauncher<String> photoPicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    loadPhoto(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityItemFormBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        repository = new ItemRepository();
        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
        setupNfcDispatch();

        editItemId = getIntent().getStringExtra(Constants.EXTRA_ITEM_ID);
        setupCategoryDropdown();
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnPhoto.setOnClickListener(v -> photoPicker.launch("image/*"));
        binding.btnSave.setOnClickListener(v -> save());

        if (!NfcHelper.isSupported(this)) {
            binding.switchNfc.setEnabled(false);
        }

        if (editItemId != null && !editItemId.isEmpty()) {
            binding.tvTitle.setText(R.string.edit_item);
            repository.getItem(editItemId, new RepositoryCallback<Item>() {
                @Override
                public void onSuccess(Item data) {
                    if (data != null) {
                        editingItem = data;
                        prefill(data);
                    }
                }

                @Override
                public void onError(String message) {
                    Toast.makeText(ItemFormActivity.this, message, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void setupCategoryDropdown() {
        String[] categories = {"Elektronik", "Aksesoris", "Tas", "Dokumen", "Pakaian", "Kunci", "Lainnya"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_1, categories);
        binding.etCategory.setAdapter(adapter);
    }

    private void prefill(Item item) {
        binding.etName.setText(item.getName());
        binding.etCategory.setText(item.getCategory() == null ? "" : item.getCategory(), false);
        binding.etColor.setText(item.getColor());
        binding.etDescription.setText(item.getDescription());
        boolean hasNfc = item.getNfcTagId() != null && !item.getNfcTagId().isEmpty();
        binding.switchNfc.setChecked(hasNfc);
        if (item.getPhotoUrl() != null && !item.getPhotoUrl().isEmpty()) {
            Glide.with(this).load(item.getPhotoUrl()).centerCrop().into(binding.ivPhoto);
        }
    }

    private void loadPhoto(Uri uri) {
        try {
            InputStream stream = getContentResolver().openInputStream(uri);
            selectedPhoto = BitmapFactory.decodeStream(stream);
            if (stream != null) {
                stream.close();
            }
            binding.ivPhoto.setImageBitmap(selectedPhoto);
        } catch (Exception e) {
            Toast.makeText(this, R.string.photo_permission_needed, Toast.LENGTH_SHORT).show();
        }
    }

    private void save() {
        String name = textOf(binding.etName);
        String category = textOf(binding.etCategory);
        if (name.isEmpty() || category.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.fill_fields, Snackbar.LENGTH_SHORT).show();
            return;
        }

        FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }

        Item item = editingItem != null ? editingItem : new Item();
        item.setOwnerId(user.getUid());
        item.setName(name);
        item.setCategory(category);
        item.setColor(textOf(binding.etColor));
        item.setDescription(textOf(binding.etDescription));
        if (item.getCreatedAt() == 0) {
            item.setCreatedAt(System.currentTimeMillis());
        }

        binding.progress.setVisibility(View.VISIBLE);
        binding.btnSave.setEnabled(false);

        RepositoryCallback<Item> callback = new RepositoryCallback<Item>() {
            @Override
            public void onSuccess(Item data) {
                binding.progress.setVisibility(View.GONE);
                binding.btnSave.setEnabled(true);
                Toast.makeText(ItemFormActivity.this, R.string.item_saved, Toast.LENGTH_SHORT).show();
                if (binding.switchNfc.isChecked()) {
                    promptNfcWrite(data);
                } else {
                    finish();
                }
            }

            @Override
            public void onError(String message) {
                binding.progress.setVisibility(View.GONE);
                binding.btnSave.setEnabled(true);
                Toast.makeText(ItemFormActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        };

        if (editingItem != null) {
            repository.updateItem(item, selectedPhoto, callback);
        } else {
            repository.createItem(item, selectedPhoto, callback);
        }
    }

    private void promptNfcWrite(Item item) {
        if (!NfcHelper.isSupported(this)) {
            Toast.makeText(this, R.string.nfc_not_supported, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        pendingItemId = item.getId();
        waitingForNfc = true;
        enableNfcDispatch();

        nfcDialog = new AlertDialog.Builder(this)
                .setTitle(R.string.nfc_toggle)
                .setMessage(R.string.paste_tag_hint)
                .setPositiveButton(R.string.simulate_write, (dialog, which) -> simulatedWrite())
                .setNegativeButton(R.string.skip, (dialog, which) -> finish())
                .setOnDismissListener(dialog -> {
                    waitingForNfc = false;
                    disableNfcDispatch();
                    nfcDialog = null;
                })
                .show();
    }

    private void simulatedWrite() {
        if (pendingItemId == null) {
            return;
        }
        repository.updateNfcTag(pendingItemId, pendingItemId, new RepositoryCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                Toast.makeText(ItemFormActivity.this, R.string.nfc_written, Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(ItemFormActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupNfcDispatch() {
        if (nfcAdapter == null) {
            return;
        }
        Intent intent = new Intent(this, getClass()).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            flags |= PendingIntent.FLAG_MUTABLE;
        }
        nfcPendingIntent = PendingIntent.getActivity(this, 0, intent, flags);

        IntentFilter ndef = new IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED);
        try {
            ndef.addDataType("*/*");
        } catch (IntentFilter.MalformedMimeTypeException e) {
            // ignore
        }
        nfcFilters = new IntentFilter[]{
                ndef,
                new IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED),
                new IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED)
        };
    }

    private void enableNfcDispatch() {
        if (nfcAdapter != null && nfcAdapter.isEnabled() && nfcPendingIntent != null) {
            nfcAdapter.enableForegroundDispatch(this, nfcPendingIntent, nfcFilters, null);
        }
    }

    private void disableNfcDispatch() {
        if (nfcAdapter != null) {
            nfcAdapter.disableForegroundDispatch(this);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (waitingForNfc) {
            enableNfcDispatch();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        disableNfcDispatch();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (!waitingForNfc || pendingItemId == null) {
            return;
        }
        Tag tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
        if (tag == null) {
            return;
        }
        NfcHelper.writeItemTag(tag, pendingItemId, new NfcHelper.WriteCallback() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> repository.updateNfcTag(pendingItemId, pendingItemId,
                        new RepositoryCallback<Void>() {
                            @Override
                            public void onSuccess(Void data) {
                                Toast.makeText(ItemFormActivity.this,
                                        R.string.nfc_written, Toast.LENGTH_SHORT).show();
                                if (nfcDialog != null) {
                                    nfcDialog.dismiss();
                                }
                                finish();
                            }

                            @Override
                            public void onError(String message) {
                                Toast.makeText(ItemFormActivity.this, message, Toast.LENGTH_SHORT).show();
                            }
                        }));
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() ->
                        Toast.makeText(ItemFormActivity.this, message, Toast.LENGTH_SHORT).show());
            }
        });
    }

    private String textOf(android.widget.TextView input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
