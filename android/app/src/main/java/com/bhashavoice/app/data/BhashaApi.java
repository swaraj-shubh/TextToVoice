package com.bhashavoice.app.data;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Streaming;
import retrofit2.http.Url;

/** The Android app talks only to the BhashaVoice backend, never to Sarvam directly. */
public interface BhashaApi {
    @GET("api/languages")
    Call<Models.LanguagesResponse> languages();

    @POST("api/translate")
    Call<Models.TranslateResponse> translate(@Body Models.TranslateRequest request);

    @POST("api/speech/generate")
    Call<Models.SpeechResponse> generateSpeech(@Body Models.SpeechRequest request);

    @Streaming
    @GET
    Call<ResponseBody> download(@Url String url);

    @GET("api/usage")
    Call<Models.Usage> usage();
}
