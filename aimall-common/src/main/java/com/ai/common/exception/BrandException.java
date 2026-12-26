package com.ai.common.exception;

import com.ai.common.enums.StatusCode;

public class BrandException extends WarmException {
    public BrandException(StatusCode sc) {
        super(sc);
    }

    public BrandException(StatusCode statusCode, String detail) {
        super(statusCode, detail);
    }

    public BrandException(StatusCode sc, String detail, Throwable cause) {
        super(sc, detail, cause);
    }
}
