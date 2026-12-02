package com.bhashavoice.app.data;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

/** An error that is safe and friendly to show to the user. */
public class ApiException extends Exception {
    private final String code;

    public ApiException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }

    static ApiException network(IOException e) {
        if (e instanceof SocketTimeoutException) {
            return new ApiException("TIMEOUT", "The server took too long to respond. Please try again.");
        }
        if (e instanceof UnknownHostException || e instanceof ConnectException) {
            return new ApiException("BACKEND_UNAVAILABLE",
                    "Can't reach the BhashaVoice server. Check your connection and the server address in Settings.");
        }
        return new ApiException("NETWORK", "Network error. Please check your internet connection.");
    }

    static ApiException fromResponse(int status, Models.ApiError err) {
        // Backend messages are already user-safe; use them when present.
        if (err != null && err.message != null && !err.message.isBlank()) {
            return new ApiException(err.code == null ? "HTTP_" + status : err.code, err.message);
        }
        String msg;
        switch (status) {
            case 404: msg = "This item was not found on the server."; break;
            case 429: msg = "Too many requests. Please wait a moment."; break;
            case 502: case 503: case 504: msg = "The voice service is unavailable right now. Please try again later."; break;
            default: msg = "Something went wrong (error " + status + "). Please try again.";
        }
        return new ApiException("HTTP_" + status, msg);
    }
}
