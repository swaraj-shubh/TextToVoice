package com.bhashavoice.app.data;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Copies generated audio into Downloads/BhashaVoice via MediaStore (no storage permission needed on Android 10+). */
public final class AudioSaver {
    private AudioSaver() { }

    public static String fileName(String languageCode, Date when) {
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(when);
        return "BhashaVoice_" + languageCode + "_" + stamp + ".wav";
    }

    /** Blocking; call off the main thread. Returns the saved file name. */
    public static String saveToDownloads(Context context, File audio, String languageCode) throws IOException {
        String name = fileName(languageCode, new Date());
        ContentResolver resolver = context.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        values.put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav");
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BhashaVoice");
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);

        Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (uri == null) throw new IOException("Could not create file in Downloads");
        try (OutputStream out = resolver.openOutputStream(uri)) {
            if (out == null) throw new IOException("Could not open file in Downloads");
            Files.copy(audio.toPath(), out);
        } catch (IOException e) {
            resolver.delete(uri, null, null);
            throw e;
        }
        values.clear();
        values.put(MediaStore.MediaColumns.IS_PENDING, 0);
        resolver.update(uri, values, null, null);
        return name;
    }
}
