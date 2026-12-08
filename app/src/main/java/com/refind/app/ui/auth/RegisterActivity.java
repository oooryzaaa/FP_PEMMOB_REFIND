package com.refind.app.ui.auth;

import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.refind.app.R;
import com.refind.app.databinding.ActivityRegisterBinding;

public class RegisterActivity extends AppCompatActivity {

    private ActivityRegisterBinding binding;
    private AuthViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        binding.btnBack.setOnClickListener(v -> finish());
        binding.tvLogin.setOnClickListener(v -> finish());
        binding.btnRegister.setOnClickListener(v -> attemptRegister());

        viewModel.getState().observe(this, state -> {
            binding.progress.setVisibility(state.loading ? View.VISIBLE : View.GONE);
            binding.btnRegister.setEnabled(!state.loading);
            if (state.success) {
                Toast.makeText(this, R.string.register_success, Toast.LENGTH_SHORT).show();
                // Firebase already signed the new account in: go straight to the app.
                android.content.Intent intent = new android.content.Intent(
                        this, com.refind.app.ui.MainActivity.class);
                intent.setFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                        | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            } else if (state.error != null && !state.error.isEmpty()) {
                Snackbar.make(binding.getRoot(), state.error, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void attemptRegister() {
        String name = textOf(binding.etName);
        String email = textOf(binding.etEmail);
        String password = textOf(binding.etPassword);

        if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.fill_fields, Snackbar.LENGTH_SHORT).show();
            return;
        }
        if (name.length() < 3) {
            Snackbar.make(binding.getRoot(), R.string.name_short, Snackbar.LENGTH_SHORT).show();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Snackbar.make(binding.getRoot(), R.string.invalid_email, Snackbar.LENGTH_SHORT).show();
            return;
        }
        if (password.length() < 6) {
            Snackbar.make(binding.getRoot(), R.string.password_short, Snackbar.LENGTH_SHORT).show();
            return;
        }
        viewModel.register(name, email, password);
    }

    private String textOf(com.google.android.material.textfield.TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
