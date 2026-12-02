package com.bhashavoice.app.ui;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.widget.SeekBar;

import com.bhashavoice.app.R;
import com.bhashavoice.app.databinding.ViewAudioPlayerBinding;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.function.Consumer;

/** Drives the audio player card: play/pause, seek, elapsed/total time, replay. */
public final class AudioPlayerController {
    private final ViewAudioPlayerBinding ui;
    private final Consumer<String> onError;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private File loaded;
    private boolean userSeeking;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (player != null && player.isPlaying()) {
                if (!userSeeking) ui.seekBar.setProgress(player.getCurrentPosition());
                ui.timeElapsed.setText(format(player.getCurrentPosition()));
                handler.postDelayed(this, 200);
            }
        }
    };

    public AudioPlayerController(ViewAudioPlayerBinding ui, Consumer<String> onError) {
        this.ui = ui;
        this.onError = onError;
        ui.buttonPlayPause.setOnClickListener(v -> {
            Motion.press(v);
            togglePlay();
        });
        ui.buttonReplay.setOnClickListener(v -> {
            v.animate().rotationBy(-360f).setDuration(450).setInterpolator(Motion.EASE).start();
            replay();
        });
        ui.seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (fromUser) ui.timeElapsed.setText(format(progress));
            }
            @Override public void onStartTrackingTouch(SeekBar s) { userSeeking = true; }
            @Override public void onStopTrackingTouch(SeekBar s) {
                userSeeking = false;
                if (player != null) player.seekTo(s.getProgress());
            }
        });
        setEnabled(false);
    }

    /** Prepares a new audio file. Does nothing if this file is already loaded (e.g. after rotation). */
    public void load(File file, boolean autoPlay) {
        if (file.equals(loaded)) return;
        release();
        loaded = file;
        player = new MediaPlayer();
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        player.setOnPreparedListener(mp -> {
            ui.seekBar.setMax(mp.getDuration());
            ui.seekBar.setProgress(0);
            ui.timeElapsed.setText(format(0));
            ui.timeTotal.setText(format(mp.getDuration()));
            setEnabled(true);
            if (autoPlay) play();
        });
        player.setOnCompletionListener(mp -> {
            updateIcon(false);
            ui.seekBar.setProgress(ui.seekBar.getMax());
            ui.timeElapsed.setText(format(mp.getDuration()));
        });
        player.setOnErrorListener((mp, what, extra) -> {
            onError.accept("This audio could not be played.");
            release();
            return true;
        });
        try {
            player.setDataSource(file.getAbsolutePath());
            player.prepareAsync();
        } catch (IOException | IllegalStateException e) {
            onError.accept("This audio could not be played.");
            release();
        }
    }

    public void pause() {
        if (player != null && player.isPlaying()) {
            player.pause();
            updateIcon(false);
        }
    }

    public void release() {
        handler.removeCallbacks(tick);
        if (player != null) {
            player.release();
            player = null;
        }
        loaded = null;
        setEnabled(false);
        updateIcon(false);
        ui.seekBar.setProgress(0);
        ui.timeElapsed.setText(format(0));
        ui.timeTotal.setText(format(0));
    }

    private void togglePlay() {
        if (player == null) return;
        if (player.isPlaying()) pause(); else play();
    }

    private void replay() {
        if (player == null) return;
        player.seekTo(0);
        play();
    }

    private void play() {
        if (player.getCurrentPosition() >= player.getDuration() - 50) player.seekTo(0);
        player.start();
        updateIcon(true);
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    private void updateIcon(boolean playing) {
        ui.buttonPlayPause.setImageResource(playing ? R.drawable.ic_pause_large : R.drawable.ic_play_large);
        ui.buttonPlayPause.setContentDescription(ui.getRoot().getContext()
                .getString(playing ? R.string.pause : R.string.play));
    }

    private void setEnabled(boolean enabled) {
        ui.buttonPlayPause.setEnabled(enabled);
        ui.buttonReplay.setEnabled(enabled);
        ui.buttonDownload.setEnabled(enabled);
        ui.seekBar.setEnabled(enabled);
    }

    static String format(int ms) {
        int s = (Math.max(0, ms) + 999) / 1000; // round up so sub-second clips read 0:01, not 0:00
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }
}
