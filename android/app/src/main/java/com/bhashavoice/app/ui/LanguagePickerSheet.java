package com.bhashavoice.app.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bhashavoice.app.R;
import com.bhashavoice.app.data.Models;
import com.bhashavoice.app.databinding.SheetLanguagePickerBinding;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.List;

/** Searchable bottom-sheet language picker for the source or target slot. */
public class LanguagePickerSheet extends BottomSheetDialogFragment {
    private static final String ARG_TARGET = "target";
    public static final String TAG = "language_picker";

    public static LanguagePickerSheet forSlot(boolean target) {
        LanguagePickerSheet s = new LanguagePickerSheet();
        Bundle b = new Bundle();
        b.putBoolean(ARG_TARGET, target);
        s.setArguments(b);
        return s;
    }

    private SheetLanguagePickerBinding binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        binding = SheetLanguagePickerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        MainViewModel vm = new ViewModelProvider(requireActivity()).get(MainViewModel.class);
        boolean target = requireArguments().getBoolean(ARG_TARGET);
        binding.title.setText(target ? R.string.choose_target : R.string.choose_source);

        List<Models.Language> list = vm.languages().getValue();
        if (list == null) {
            dismiss();
            return;
        }
        Models.Language current = (target ? vm.target() : vm.source()).getValue();
        LanguageAdapter adapter = new LanguageAdapter(list, current == null ? null : current.code, picked -> {
            if (target) vm.setTarget(picked); else vm.setSource(picked);
            dismiss();
        });
        binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.list.setAdapter(adapter);
        binding.search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                adapter.filter(s.toString());
                binding.emptyText.setVisibility(adapter.shownCount() == 0 ? View.VISIBLE : View.GONE);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
