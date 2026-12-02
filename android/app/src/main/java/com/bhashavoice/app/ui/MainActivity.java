package com.bhashavoice.app.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.splashscreen.SplashScreenViewProvider;
import androidx.lifecycle.ViewModelProvider;
import androidx.transition.TransitionManager;

import com.bhashavoice.app.R;
import com.bhashavoice.app.data.Models;
import com.bhashavoice.app.data.Prefs;
import com.bhashavoice.app.databinding.ActivityMainBinding;
import com.bhashavoice.app.databinding.DialogSettingsBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding b;
    private MainViewModel vm;
    private AudioPlayerController player;
    private List<String> voiceIds = new ArrayList<>();
    private String selectedVoice;
    private UiState lastRendered;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(new Prefs(this).nightMode());
        SplashScreen splash = SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        // The system splash is a plain background matching the intro, so hand over without a seam.
        splash.setOnExitAnimationListener(SplashScreenViewProvider::remove);
        b = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        vm = new ViewModelProvider(this).get(MainViewModel.class);
        player = new AudioPlayerController(b.player, this::snack);

        setupToolbar();
        setupLanguageRow();
        setupInput();
        setupVoiceOptions();
        setupActions();
        observe();
        if (savedInstanceState == null) {   // not on rotation or theme switch
            IntroAnimator.play(findViewById(android.R.id.content), () ->
                    Motion.staggerIn(b.header, b.languageCard, b.inputCard, b.buttonGenerate, b.actionRow, b.emptyState));
        }
    }

    private void setupToolbar() {
        b.buttonUsage.setOnClickListener(v -> {
            if (getSupportFragmentManager().findFragmentByTag(UsageSheet.TAG) == null) {
                new UsageSheet().show(getSupportFragmentManager(), UsageSheet.TAG);
            }
        });
        b.buttonSettings.setOnClickListener(v -> showSettings());
    }

    private void setupLanguageRow() {
        b.buttonSource.setOnClickListener(v -> pickLanguage(false));
        b.buttonTarget.setOnClickListener(v -> pickLanguage(true));
        b.buttonSwap.setOnClickListener(v -> {
            v.animate().rotationBy(180f).setDuration(320).setInterpolator(Motion.EASE).start();
            Motion.swap(b.buttonSource, b.buttonTarget, vm::swapLanguages);
        });
    }

    private void pickLanguage(boolean target) {
        if (vm.languages().getValue() == null) {
            vm.loadLanguages();
            return;
        }
        if (getSupportFragmentManager().findFragmentByTag(LanguagePickerSheet.TAG) == null) {
            LanguagePickerSheet.forSlot(target).show(getSupportFragmentManager(), LanguagePickerSheet.TAG);
        }
    }

    private void setupInput() {
        b.inputText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable s) {
                b.inputLayout.setError(null);
                updateButtons();
            }
        });
    }

    private void setupVoiceOptions() {
        b.speedSlider.setValue(clampSpeed(vm.prefs().speed()));
        b.speedValue.setText(formatSpeed(b.speedSlider.getValue()));
        b.speedSlider.addOnChangeListener((s, value, fromUser) -> b.speedValue.setText(formatSpeed(value)));
        b.voiceDropdown.setOnItemClickListener((parent, view, pos, id) -> selectedVoice = voiceIds.get(pos));
        b.voiceDropdown.setOnClickListener(v -> b.voiceDropdown.showDropDown());
    }

    private void setupActions() {
        b.buttonGenerate.setOnClickListener(v -> {
            String text = validInput();
            if (text != null) vm.generate(text, selectedVoice, b.speedSlider.getValue());
        });
        b.buttonTranslate.setOnClickListener(v -> {
            String text = validInput();
            if (text != null) vm.translateOnly(text);
        });
        b.buttonClear.setOnClickListener(v -> {
            b.inputText.setText(null);
            player.release();
            vm.clearResult();
        });
        b.buttonCopy.setOnClickListener(v -> {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            cm.setPrimaryClip(ClipData.newPlainText("translation", b.resultText.getText()));
            snack(getString(R.string.copied));
        });
        b.player.buttonDownload.setOnClickListener(v -> {
            Motion.press(v);
            vm.saveAudio();
        });
        b.buttonCopy.setOnTouchListener((v, e) -> {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) Motion.press(v);
            return false;
        });
        b.buttonRetry.setOnClickListener(v -> vm.loadLanguages());
    }

    private void observe() {
        vm.source().observe(this, l -> {
            b.buttonSource.setText(l == null ? getString(R.string.source) : l.name);
            updateButtons();
        });
        vm.target().observe(this, l -> {
            b.buttonTarget.setText(l == null ? getString(R.string.target) : l.name);
            bindVoices(l);
            updateButtons();
        });
        vm.languages().observe(this, l -> updateButtons());
        vm.languagesError().observe(this, err -> {
            TransitionManager.beginDelayedTransition(b.content, Motion.layoutTransition());
            b.connectionCard.setVisibility(err == null ? View.GONE : View.VISIBLE);
            b.connectionText.setText(err);
        });
        vm.state().observe(this, this::render);
        vm.messages().observe(this, e -> {
            String msg = e.consume();
            if (msg != null) snack(msg);
        });
    }

    private void render(UiState s) {
        boolean resultWasShown = b.resultCard.getVisibility() == View.VISIBLE;
        boolean freshResult = s.hasResult() && (!resultWasShown || lastRendered != s);
        TransitionManager.beginDelayedTransition(b.content, Motion.layoutTransition(b.resultCard, b.playerCard));
        b.progress.setVisibility(s.loading ? View.VISIBLE : View.GONE);
        b.progressText.setVisibility(s.loading ? View.VISIBLE : View.GONE);
        b.progressText.setText(s.loadingText);
        b.errorCard.setVisibility(s.error != null ? View.VISIBLE : View.GONE);
        b.errorText.setText(s.error);
        b.emptyState.setVisibility(!s.loading && !s.hasResult() && s.error == null ? View.VISIBLE : View.GONE);
        b.resultCard.setVisibility(s.hasResult() ? View.VISIBLE : View.GONE);
        if (s.hasResult()) {
            b.resultLabel.setText(getString(R.string.translation_in, s.resultLanguage));
            b.resultText.setText(s.translatedText);
            if (freshResult && lastRendered != null) {
                Motion.enter(b.resultCard, 0);
                if (s.audioFile != null) Motion.enter(b.playerCard, 90);
                scrollToResultAfterLayout();
            }
        }
        lastRendered = s;
        b.playerCard.setVisibility(s.audioFile != null ? View.VISIBLE : View.GONE);
        if (s.audioFile != null) {
            // Auto-play fresh results only, not when the activity is recreated.
            player.load(s.audioFile, !isChangingConfigurations() && getLifecycle().getCurrentState().isAtLeast(
                    androidx.lifecycle.Lifecycle.State.RESUMED));
        } else if (!s.loading) {
            player.release();
        }
        updateButtons();
    }

    /** Once the new cards are measured, scroll so the translation and the player are both on screen. */
    private void scrollToResultAfterLayout() {
        b.content.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                b.content.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                int pad = (int) (24 * getResources().getDisplayMetrics().density);
                View last = b.playerCard.getVisibility() == View.VISIBLE ? b.playerCard : b.resultCard;
                int showAll = last.getBottom() + pad - b.scroll.getHeight();
                int target = Math.max(0, Math.min(showAll, b.resultCard.getTop() - pad));
                // Wait for the layout transition to finish; a scroll issued during it is dropped.
                b.scroll.postDelayed(() -> b.scroll.smoothScrollTo(0, target, 450), 260);
            }
        });
    }

    private void bindVoices(Models.Language l) {
        voiceIds = l == null || l.voices == null ? new ArrayList<>() : l.voices;
        List<String> labels = new ArrayList<>();
        for (String id : voiceIds) labels.add(prettyVoice(id));
        b.voiceDropdown.setAdapter(new ArrayAdapter<>(this, R.layout.item_dropdown, labels));
        selectedVoice = l == null ? null : l.defaultVoice;
        int idx = voiceIds.indexOf(selectedVoice);
        b.voiceDropdown.setText(idx >= 0 ? labels.get(idx) : "", false);
    }

    /** "shubh_hi_customer" → "Shubh · Customer". */
    static String prettyVoice(String id) {
        String[] parts = id.split("_");
        String name = cap(parts[0]);
        return parts.length >= 3 ? name + " · " + cap(parts[parts.length - 1]) : name;
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    private void updateButtons() {
        UiState s = vm.state().getValue();
        boolean busy = s != null && s.loading;
        boolean ready = vm.source().getValue() != null && vm.target().getValue() != null;
        boolean hasText = b.inputText.getText() != null && b.inputText.getText().toString().trim().length() > 0;
        b.buttonGenerate.setEnabled(ready && hasText && !busy);
        b.buttonTranslate.setEnabled(ready && hasText && !busy);
        b.buttonSwap.setEnabled(ready && !busy);
        b.buttonClear.setEnabled(!busy);
    }

    private String validInput() {
        String text = b.inputText.getText() == null ? "" : b.inputText.getText().toString().trim();
        int max = getResources().getInteger(R.integer.max_input_chars);
        if (text.isEmpty()) {
            b.inputLayout.setError(getString(R.string.error_empty));
            return null;
        }
        if (text.codePointCount(0, text.length()) > max) {
            b.inputLayout.setError(getString(R.string.error_too_long, max));
            return null;
        }
        hideKeyboard();
        return text;
    }

    private void showSettings() {
        DialogSettingsBinding d = DialogSettingsBinding.inflate(LayoutInflater.from(this));
        d.urlInput.setText(vm.prefs().backendUrl());
        d.chipCloud.setOnClickListener(v -> d.urlInput.setText("https://bhashavoice-api.vercel.app/"));
        d.chipUsb.setOnClickListener(v -> d.urlInput.setText("http://127.0.0.1:8080/"));
        d.chipEmulator.setOnClickListener(v -> d.urlInput.setText("http://10.0.2.2:8080/"));
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings)
                .setView(d.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .show();
        int mode = vm.prefs().nightMode();
        View[] themeButtons = {d.themeSystem, d.themeLight, d.themeDark};
        int[] modes = {AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.MODE_NIGHT_YES};
        for (int i = 0; i < themeButtons.length; i++) {
            int m = modes[i];
            if (m == mode) themeButtons[i].setBackgroundResource(R.drawable.clay_button_selected);
            themeButtons[i].setOnClickListener(v -> {
                vm.prefs().setNightMode(m);
                dialog.dismiss();
                AppCompatDelegate.setDefaultNightMode(m);   // recreates the activity in the new theme
            });
        }
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String url = Prefs.normalizeUrl(String.valueOf(d.urlInput.getText()));
            if (url == null) {
                d.urlLayout.setError(getString(R.string.error_url));
                return;
            }
            vm.setBackendUrl(url);
            dialog.dismiss();
            snack(getString(R.string.server_saved));
        });
    }

    private void hideKeyboard() {
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        imm.hideSoftInputFromWindow(b.inputText.getWindowToken(), 0);
        b.inputText.clearFocus();
    }

    private void snack(String msg) {
        Snackbar.make(b.getRoot(), msg, Snackbar.LENGTH_LONG).show();
    }

    private static float clampSpeed(float v) {
        float stepped = Math.round(v * 4f) / 4f;
        return Math.max(0.5f, Math.min(2.0f, stepped));
    }

    private static String formatSpeed(float v) {
        return new java.math.BigDecimal(String.format(Locale.US, "%.2f", v)).stripTrailingZeros().toPlainString() + "×";
    }

    @Override
    protected void onStop() {
        super.onStop();
        player.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        player.release();
    }
}
