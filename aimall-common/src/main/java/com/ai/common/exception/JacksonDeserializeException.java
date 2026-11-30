package com.ai.common.exception;

import com.ai.common.enums.StatusCode;

public class JacksonDeserializeException extends ErrorException {
    public JacksonDeserializeException(StatusCode sc) {
        super(sc);
    }

    public JacksonDeserializeException(StatusCode statusCode, String detail) {
        super(statusCode, detail);
    }

    public JacksonDeserializeException(StatusCode sc, String detail, Throwable cause) {
        super(sc, detail, cause);
    }
}
