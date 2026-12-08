package com.ai.common.exception;

import com.ai.common.enums.StatusCode;

public class PayException extends ErrorException {
    public PayException(StatusCode sc) {
        super(sc);
    }

    public PayException(StatusCode statusCode, String detail) {
        super(statusCode, detail);
    }

    public PayException(StatusCode sc, String detail, Throwable cause) {
        super(sc, detail, cause);
    }
}
