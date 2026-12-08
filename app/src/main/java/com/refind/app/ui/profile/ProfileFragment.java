package com.refind.app.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.refind.app.R;
import com.refind.app.data.repository.AuthRepository;
import com.refind.app.databinding.FragmentProfileBinding;
import com.refind.app.ui.MainActivity;
import com.refind.app.ui.auth.LoginActivity;
import com.refind.app.ui.item.ItemsActivity;

public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            String name = user.getDisplayName();
            if (name == null || name.isEmpty()) {
                name = user.getEmail() == null ? getString(R.string.unknown_user) : user.getEmail();
            }
            binding.tvName.setText(name);
            binding.tvEmail.setText(user.getEmail());
            binding.tvAvatar.setText(name.substring(0, 1).toUpperCase());
        }

        binding.btnItems.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ItemsActivity.class)));
        binding.btnReports.setOnClickListener(v -> startActivity(
                new Intent(requireContext(), com.refind.app.ui.report.MyReportsActivity.class)));

        binding.btnLogout.setOnClickListener(v -> {
            new AuthRepository().logout();
            Toast.makeText(requireContext(), R.string.logout_success, Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(requireContext(), LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            requireActivity().finish();
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
