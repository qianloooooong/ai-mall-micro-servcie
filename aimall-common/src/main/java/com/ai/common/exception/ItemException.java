package com.ai.common.exception;

import com.ai.common.enums.StatusCode;

public class ItemException extends WarmException {
    public ItemException(StatusCode sc) {
        super(sc);
    }

    public ItemException(StatusCode statusCode, String detail) {
        super(statusCode, detail);
    }

    public ItemException(StatusCode sc, String detail, Throwable cause) {
        super(sc, detail, cause);
    }
}
