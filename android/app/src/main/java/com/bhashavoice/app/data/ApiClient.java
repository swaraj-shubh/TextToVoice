package com.bhashavoice.app.data;

import com.google.gson.Gson;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Builds the Retrofit client for the configured backend URL and runs calls synchronously (callers are off the main thread). */
public final class ApiClient {
    private static final Gson GSON = new Gson();

    private final BhashaApi api;

    public ApiClient(String baseUrl) {
        OkHttpClient http = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(90, TimeUnit.SECONDS) // translation + speech can take a while
                .build();
        api = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(http)
                .addConverterFactory(GsonConverterFactory.create(GSON))
                .build()
                .create(BhashaApi.class);
    }

    public BhashaApi api() {
        return api;
    }

    /** Executes a call, returning the body or throwing an {@link ApiException} with a user-friendly message. */
    public static <T> T execute(Call<T> call) throws ApiException {
        Response<T> res;
        try {
            res = call.execute();
        } catch (IOException e) {
            throw ApiException.network(e);
        }
        if (res.isSuccessful() && res.body() != null) return res.body();
        throw ApiException.fromResponse(res.code(), parseError(res.errorBody()));
    }

    private static Models.ApiError parseError(ResponseBody body) {
        if (body == null) return null;
        try (body) {
            return GSON.fromJson(body.charStream(), Models.ApiError.class);
        } catch (Exception e) {
            return null; // non-JSON error page (e.g. a proxy) — fall back to status-based message
        }
    }
}
