package com.bhashavoice.dto;

/** The only error shape the app ever sees. Never carries stack traces or raw Sarvam responses. */
public record ErrorResponse(String code, String message) {
}
