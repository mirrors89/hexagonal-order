package com.example.support.response

data class ApiResponse<T>(
    val success: Boolean,
    val data: T? = null,
    val error: ErrorResponse? = null,
    val traceId: String? = null,
) {
    companion object {
        fun <T> success(data: T, traceId: String? = null): ApiResponse<T> =
            ApiResponse(success = true, data = data, traceId = traceId)

        fun <T> error(error: ErrorResponse, traceId: String? = null): ApiResponse<T> =
            ApiResponse(success = false, error = error, traceId = traceId)
    }
}

data class ErrorResponse(
    val code: String,
    val message: String,
)
