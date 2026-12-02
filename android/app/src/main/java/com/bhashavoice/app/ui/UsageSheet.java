package com.bhashavoice.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.bhashavoice.app.R;
import com.bhashavoice.app.data.Models;
import com.bhashavoice.app.databinding.SheetUsageBinding;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.Locale;

/** Shows the backend's demo budget and character usage. */
public class UsageSheet extends BottomSheetDialogFragment {
    public static final String TAG = "usage";
    private SheetUsageBinding binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = SheetUsageBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        MainViewModel vm = new ViewModelProvider(requireActivity()).get(MainViewModel.class);
        vm.usage().observe(getViewLifecycleOwner(), this::show);
        binding.loading.setVisibility(View.VISIBLE);
        vm.loadUsage(() -> { if (isAdded()) dismissAllowingStateLoss(); });
    }

    private void show(Models.Usage u) {
        if (binding == null || u == null) return;
        binding.loading.setVisibility(View.GONE);
        binding.content.setVisibility(View.VISIBLE);
        Motion.countRupees(binding.remaining, u.remainingInr);
        binding.budgetLine.setText(getString(R.string.usage_spent_of, rupees(u.totalCostInr), rupees(u.budgetInr)));
        int pct = u.budgetInr <= 0 ? 100 : (int) Math.min(100, Math.round(u.totalCostInr * 100 / u.budgetInr));
        binding.budgetProgress.setProgressCompat(pct, true);
        binding.translationChars.setText(getString(R.string.usage_chars, u.translationChars, u.maxTranslationChars));
        binding.translationCost.setText(rupees(u.translationCostInr));
        binding.ttsChars.setText(getString(R.string.usage_chars, u.ttsChars, u.maxTtsChars));
        binding.ttsCost.setText(rupees(u.ttsCostInr));
        binding.requests.setText(String.valueOf(u.apiRequests));
        binding.limitBanner.setVisibility(u.limitReached ? View.VISIBLE : View.GONE);
    }

    private static String rupees(double v) {
        return String.format(Locale.US, "₹%.2f", v);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
