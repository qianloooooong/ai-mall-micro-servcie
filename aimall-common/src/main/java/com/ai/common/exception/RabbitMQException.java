package com.ai.common.exception;

import com.ai.common.enums.StatusCode;

public class RabbitMQException extends ErrorException {
    public RabbitMQException(StatusCode sc) {
        super(sc);
    }

    public RabbitMQException(StatusCode statusCode, String detail) {
        super(statusCode, detail);
    }

    public RabbitMQException(StatusCode sc, String detail, Throwable cause) {
        super(sc, detail, cause);
    }
}
