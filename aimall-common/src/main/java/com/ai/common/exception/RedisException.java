package com.ai.common.exception;

import com.ai.common.enums.StatusCode;

public class RedisException extends ErrorException {
    public RedisException(StatusCode sc) {
        super(sc);
    }

    public RedisException(StatusCode statusCode, String detail) {
        super(statusCode, detail);
    }

    public RedisException(StatusCode sc, String detail, Throwable cause) {
        super(sc, detail, cause);
    }
}
