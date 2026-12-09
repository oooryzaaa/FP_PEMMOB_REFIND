package com.refind.app.ui.item;

import android.content.Intent;
import android.graphics.Bitmap;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Bundle;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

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
import com.refind.app.util.PhotoPicker;
import com.refind.app.util.RepositoryCallback;

import java.util.concurrent.atomic.AtomicBoolean;


public class ItemFormActivity extends AppCompatActivity {

    private ActivityItemFormBinding binding;
    private ItemRepository repository;
    private Bitmap selectedPhoto;
    private String editItemId;
    private Item editingItem;

    private boolean waitingForNfc = false;
    private String pendingItemId;
    private NfcAdapter nfcAdapter;
    private AlertDialog nfcDialog;
    private final AtomicBoolean writingTag = new AtomicBoolean(false);

    private final PhotoPicker photoPicker = new PhotoPicker(this, photo -> {
        selectedPhoto = photo;
        binding.ivPhoto.setImageBitmap(photo);
    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityItemFormBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        repository = new ItemRepository();
        nfcAdapter = NfcAdapter.getDefaultAdapter(this);

        editItemId = getIntent().getStringExtra(Constants.EXTRA_ITEM_ID);
        setupCategoryDropdown();
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnPhoto.setOnClickListener(v -> photoPicker.show());
        binding.ivPhoto.setOnClickListener(v -> photoPicker.show());
        binding.btnSave.setOnClickListener(v -> save());
        binding.btnDelete.setOnClickListener(v -> confirmDelete());

        if (!NfcHelper.isSupported(this)) {
            binding.switchNfc.setEnabled(false);
        }

        if (editItemId != null && !editItemId.isEmpty()) {
            binding.tvTitle.setText(R.string.edit_item);
            binding.btnDelete.setVisibility(View.VISIBLE);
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
        String[] categories = {"Dompet", "Kunci", "Elektronik", "Tas", "Botol", "Lainnya"};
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
        if (!binding.switchNfc.isChecked()) {
            item.setNfcTagId(null);
        }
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
                if (data.isPhotoUploadFailed()) {
                    Toast.makeText(ItemFormActivity.this, R.string.photo_upload_failed_item,
                            Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(ItemFormActivity.this, R.string.item_saved, Toast.LENGTH_SHORT).show();
                }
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

    private void confirmDelete() {
        if (editItemId == null || editItemId.isEmpty()) {
            return;
        }
        String name = editingItem != null && editingItem.getName() != null
                ? editingItem.getName()
                : textOf(binding.etName);
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_item_confirm_title)
                .setMessage(getString(R.string.delete_item_confirm_message, name))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete_item, (dialog, which) -> deleteItem())
                .show();
    }

    private void deleteItem() {
        binding.progress.setVisibility(View.VISIBLE);
        binding.btnSave.setEnabled(false);
        binding.btnDelete.setEnabled(false);
        repository.deleteItem(editItemId, new RepositoryCallback<Void>() {
            @Override
            public void onSuccess(Void data) {
                Toast.makeText(ItemFormActivity.this, R.string.item_deleted, Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String message) {
                binding.progress.setVisibility(View.GONE);
                binding.btnSave.setEnabled(true);
                binding.btnDelete.setEnabled(true);
                Toast.makeText(ItemFormActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void promptNfcWrite(Item item) {
        if (!NfcHelper.isSupported(this)) {
            Toast.makeText(this, R.string.nfc_not_supported, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        pendingItemId = item.getId();
        waitingForNfc = true;
        writingTag.set(false);
        enableReaderModeIfReady();

        boolean enabled = nfcAdapter != null && nfcAdapter.isEnabled();
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(R.string.nfc_toggle)
                .setMessage(enabled ? R.string.paste_tag_hint : R.string.nfc_disabled)
                .setPositiveButton(R.string.simulate_write, (dialog, which) -> simulatedWrite())
                .setNegativeButton(R.string.skip, (dialog, which) -> finish())
                .setOnDismissListener(dialog -> {
                    waitingForNfc = false;
                    disableReaderMode();
                    nfcDialog = null;
                });
        if (!enabled) {
            builder.setNeutralButton(R.string.nfc_open_settings, (dialog, which) -> openNfcSettings());
        }
        nfcDialog = builder.show();
    }

    private void openNfcSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_NFC_SETTINGS));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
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

    private void enableReaderModeIfReady() {
        if (nfcAdapter != null && nfcAdapter.isEnabled()) {
            nfcAdapter.enableReaderMode(this, this::onNfcTagDiscovered, NfcHelper.READER_FLAGS, null);
        }
    }

    private void disableReaderMode() {
        if (nfcAdapter != null) {
            nfcAdapter.disableReaderMode(this);
        }
    }

    private void onNfcTagDiscovered(Tag tag) {
        if (!waitingForNfc || pendingItemId == null || !writingTag.compareAndSet(false, true)) {
            return;
        }
        NfcHelper.writeOrBindTag(tag, pendingItemId, new NfcHelper.BindCallback() {
            @Override
            public void onSuccess(String boundTagId, boolean writtenNdef) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    binding.getRoot().performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                    repository.updateNfcTag(pendingItemId, boundTagId, new RepositoryCallback<Void>() {
                        @Override
                        public void onSuccess(Void data) {
                            String msg = writtenNdef
                                    ? getString(R.string.nfc_written)
                                    : getString(R.string.nfc_bound_uid, boundTagId);
                            Toast.makeText(ItemFormActivity.this, msg, Toast.LENGTH_LONG).show();
                            if (nfcDialog != null) {
                                nfcDialog.dismiss();
                            }
                            finish();
                        }

                        @Override
                        public void onError(String message) {
                            writingTag.set(false);
                            Toast.makeText(ItemFormActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    });
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    writingTag.set(false);
                    Toast.makeText(ItemFormActivity.this, message, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (waitingForNfc) {
            enableReaderModeIfReady();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        disableReaderMode();
    }

    private String textOf(android.widget.TextView input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
