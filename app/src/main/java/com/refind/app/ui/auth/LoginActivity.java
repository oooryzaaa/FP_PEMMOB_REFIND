package com.refind.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.refind.app.R;
import com.refind.app.databinding.ActivityLoginBinding;
import com.refind.app.ui.MainActivity;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private AuthViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        binding.btnLogin.setOnClickListener(v -> attemptLogin());
        binding.tvRegister.setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));

        viewModel.getState().observe(this, state -> {
            binding.progress.setVisibility(state.loading ? View.VISIBLE : View.GONE);
            binding.btnLogin.setEnabled(!state.loading);
            if (state.success) {
                Toast.makeText(this, R.string.login_success, Toast.LENGTH_SHORT).show();
                openMain();
            } else if (state.error != null && !state.error.isEmpty()) {
                Snackbar.make(binding.getRoot(), state.error, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void attemptLogin() {
        String email = textOf(binding.etEmail);
        String password = textOf(binding.etPassword);

        if (email.isEmpty() || password.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.fill_fields, Snackbar.LENGTH_SHORT).show();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Snackbar.make(binding.getRoot(), R.string.invalid_email, Snackbar.LENGTH_SHORT).show();
            return;
        }
        viewModel.login(email, password);
    }

    private String textOf(com.google.android.material.textfield.TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private void openMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
