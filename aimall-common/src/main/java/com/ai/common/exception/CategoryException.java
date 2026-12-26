package com.ai.common.exception;

import com.ai.common.enums.StatusCode;

public class CategoryException extends WarmException {
    public CategoryException(StatusCode sc) {
        super(sc);
    }

    public CategoryException(StatusCode statusCode, String detail) {
        super(statusCode, detail);
    }

    public CategoryException(StatusCode sc, String detail, Throwable cause) {
        super(sc, detail, cause);
    }
}
