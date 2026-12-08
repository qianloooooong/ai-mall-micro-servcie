package com.ai.common.exception;

import com.ai.common.enums.StatusCode;

public class AddressException extends WarmException {
    public AddressException(StatusCode sc) {
        super(sc);
    }

    public AddressException(StatusCode statusCode, String detail) {
        super(statusCode, detail);
    }

    public AddressException(StatusCode sc, String detail, Throwable cause) {
        super(sc, detail, cause);
    }
}
