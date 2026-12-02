package com.bhashavoice.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bhashavoice.app.R;
import com.bhashavoice.app.data.Models;
import com.bhashavoice.app.databinding.ItemLanguageBinding;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Filterable language list for the picker sheet. */
final class LanguageAdapter extends RecyclerView.Adapter<LanguageAdapter.Holder> {
    private final List<Models.Language> all;
    private final List<Models.Language> shown = new ArrayList<>();
    private final String selectedCode;
    private final Consumer<Models.Language> onPick;

    LanguageAdapter(List<Models.Language> all, String selectedCode, Consumer<Models.Language> onPick) {
        this.all = all;
        this.selectedCode = selectedCode;
        this.onPick = onPick;
        filter("");
    }

    /** Matches English name, native name or code. */
    @SuppressWarnings("NotifyDataSetChanged")
    void filter(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Models.Language l : all) {
            if (q.isEmpty() || l.name.toLowerCase(Locale.ROOT).contains(q)
                    || l.nativeName.toLowerCase(Locale.ROOT).contains(q)
                    || l.code.toLowerCase(Locale.ROOT).startsWith(q)) {
                shown.add(l);
            }
        }
        notifyDataSetChanged();
    }

    int shownCount() {
        return shown.size();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemLanguageBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Models.Language l = shown.get(position);
        h.b.textName.setText(l.name);
        h.b.textNative.setText(l.nativeName);
        boolean selected = l.code.equals(selectedCode);
        h.b.iconSelected.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
        h.b.getRoot().setBackgroundResource(selected ? R.drawable.clay_button_selected : R.drawable.clay_button);
        h.b.getRoot().setOnClickListener(v -> onPick.accept(l));
    }

    @Override
    public int getItemCount() {
        return shown.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemLanguageBinding b;

        Holder(ItemLanguageBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
