package com.ai.common.exception;

import com.ai.common.enums.StatusCode;

public class CartException extends WarmException {
    public CartException(StatusCode sc) {
        super(sc);
    }

    public CartException(StatusCode statusCode, String detail) {
        super(statusCode, detail);
    }

    public CartException(StatusCode sc, String detail, Throwable cause) {
        super(sc, detail, cause);
    }
}
