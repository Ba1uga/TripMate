package com.tripmate.common;

/** Stable envelope shared by the HTTP API, including errors. */
public record ApiResponse<T>(int code, String message, T data) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(0, "ok", data);
    }

    public static ApiResponse<Void> error(String code, String message) {
        return new ApiResponse<>(1, code + ": " + message, null);
    }
}
