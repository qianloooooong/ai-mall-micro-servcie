package com.ai.common.exception;

import com.ai.common.enums.StatusCode;

public class GatewayException extends ErrorException {
    public GatewayException(StatusCode sc) {
        super(sc);
    }

    public GatewayException(StatusCode statusCode, String detail) {
        super(statusCode, detail);
    }

    public GatewayException(StatusCode sc, String detail, Throwable cause) {
        super(sc, detail, cause);
    }
}
