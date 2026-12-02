package com.bhashavoice.app.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.bhashavoice.app.data.ApiClient;
import com.bhashavoice.app.data.ApiException;
import com.bhashavoice.app.data.AudioSaver;
import com.bhashavoice.app.data.Models;
import com.bhashavoice.app.data.Prefs;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.ResponseBody;

/** Owns all network/disk work (on a background executor) and the screen state that survives rotation. */
public class MainViewModel extends AndroidViewModel {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Prefs prefs;
    private ApiClient client;

    private final MutableLiveData<List<Models.Language>> languages = new MutableLiveData<>();
    private final MutableLiveData<String> languagesError = new MutableLiveData<>();
    private final MutableLiveData<Models.Language> source = new MutableLiveData<>();
    private final MutableLiveData<Models.Language> target = new MutableLiveData<>();
    private final MutableLiveData<UiState> state = new MutableLiveData<>(UiState.empty());
    private final MutableLiveData<Models.Usage> usage = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();

    public MainViewModel(@NonNull Application app) {
        super(app);
        prefs = new Prefs(app);
        client = new ApiClient(prefs.backendUrl());
        loadLanguages();
    }

    public LiveData<List<Models.Language>> languages() { return languages; }
    public LiveData<String> languagesError() { return languagesError; }
    public LiveData<Models.Language> source() { return source; }
    public LiveData<Models.Language> target() { return target; }
    public LiveData<UiState> state() { return state; }
    public LiveData<Models.Usage> usage() { return usage; }
    public LiveData<Event<String>> messages() { return messages; }
    public Prefs prefs() { return prefs; }

    public void loadLanguages() {
        languagesError.setValue(null);
        io.execute(() -> {
            try {
                Models.LanguagesResponse res = ApiClient.execute(client.api().languages());
                List<Models.Language> list = res.targetLanguages;
                languages.postValue(list);
                source.postValue(find(list, prefs.sourceLanguage(), 0));
                target.postValue(find(list, prefs.targetLanguage(), Math.min(1, list.size() - 1)));
            } catch (ApiException e) {
                languagesError.postValue(e.getMessage());
            }
        });
    }

    public void setSource(Models.Language l) { source.setValue(l); }
    public void setTarget(Models.Language l) { target.setValue(l); }

    public void swapLanguages() {
        Models.Language s = source.getValue();
        source.setValue(target.getValue());
        target.setValue(s);
    }

    public void setBackendUrl(String url) {
        prefs.setBackendUrl(url);
        client = new ApiClient(url);
        loadLanguages();
    }

    public void clearResult() {
        state.setValue(UiState.empty());
    }

    /** Translate (if languages differ) and synthesize speech, then download the WAV to the cache. */
    public void generate(String text, String voice, float speed) {
        Models.Language src = source.getValue(), tgt = target.getValue();
        if (src == null || tgt == null || isBusy()) return;
        prefs.saveChoices(src.code, tgt.code, speed);
        state.setValue(UiState.loading(src.code.equals(tgt.code) ? "Generating voice…" : "Translating and generating voice…"));
        Models.SpeechRequest req = new Models.SpeechRequest(text, src.code, tgt.code, voice, (double) speed);
        io.execute(() -> {
            try {
                Models.SpeechResponse res = ApiClient.execute(client.api().generateSpeech(req));
                File audio = download(res.audioUrl);
                state.postValue(UiState.result(res.translatedText, tgt.name, tgt.code, audio));
            } catch (ApiException e) {
                state.postValue(UiState.error(e.getMessage()));
            } catch (IOException e) {
                state.postValue(UiState.error("Could not store the audio on this device."));
            }
            refreshUsageQuietly();
        });
    }

    /** Cheaper path: translation only, no speech. */
    public void translateOnly(String text) {
        Models.Language src = source.getValue(), tgt = target.getValue();
        if (src == null || tgt == null || isBusy()) return;
        if (src.code.equals(tgt.code)) {
            messages.setValue(new Event<>("Pick two different languages to translate."));
            return;
        }
        state.setValue(UiState.loading("Translating…"));
        Models.TranslateRequest req = new Models.TranslateRequest(text, src.code, tgt.code);
        io.execute(() -> {
            try {
                Models.TranslateResponse res = ApiClient.execute(client.api().translate(req));
                state.postValue(UiState.result(res.translatedText, tgt.name, tgt.code, null));
            } catch (ApiException e) {
                state.postValue(UiState.error(e.getMessage()));
            }
            refreshUsageQuietly();
        });
    }

    public void loadUsage(Runnable onError) {
        io.execute(() -> {
            try {
                usage.postValue(ApiClient.execute(client.api().usage()));
            } catch (ApiException e) {
                messages.postValue(new Event<>(e.getMessage()));
                if (onError != null) onError.run();
            }
        });
    }

    public void saveAudio() {
        UiState s = state.getValue();
        if (s == null || s.audioFile == null) return;
        io.execute(() -> {
            try {
                String name = AudioSaver.saveToDownloads(getApplication(), s.audioFile, s.resultLanguageCode);
                messages.postValue(new Event<>("Saved to Downloads/BhashaVoice/" + name));
            } catch (IOException e) {
                messages.postValue(new Event<>("Could not save the audio. Please check free storage."));
            }
        });
    }

    private boolean isBusy() {
        UiState s = state.getValue();
        return s != null && s.loading;
    }

    private File download(String url) throws ApiException, IOException {
        File dir = new File(getApplication().getCacheDir(), "audio");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("no cache dir");
        File[] old = dir.listFiles();
        if (old != null) for (File f : old) //noinspection ResultOfMethodCallIgnored
            f.delete();
        File out = new File(dir, "speech_" + System.currentTimeMillis() + ".wav");
        try (ResponseBody body = ApiClient.execute(client.api().download(url));
             InputStream in = body.byteStream()) {
            Files.copy(in, out.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        return out;
    }

    private void refreshUsageQuietly() {
        try {
            usage.postValue(ApiClient.execute(client.api().usage()));
        } catch (ApiException ignored) {
            // usage is informational; the main error (if any) is already shown
        }
    }

    private static Models.Language find(List<Models.Language> list, String code, int fallback) {
        for (Models.Language l : list) if (l.code.equals(code)) return l;
        return list.isEmpty() ? null : list.get(fallback);
    }

    @Override
    protected void onCleared() {
        io.shutdownNow();
    }
}
