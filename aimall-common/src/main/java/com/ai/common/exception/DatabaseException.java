package com.ai.common.exception;

import com.ai.common.enums.StatusCode;

public class DatabaseException extends ErrorException {
    public DatabaseException(StatusCode sc) {
        super(sc);
    }

    public DatabaseException(StatusCode statusCode, String detail) {
        super(statusCode, detail);
    }

    public DatabaseException(StatusCode sc, String detail, Throwable cause) {
        super(sc, detail, cause);
    }
}
