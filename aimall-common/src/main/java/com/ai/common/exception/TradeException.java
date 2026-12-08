package com.ai.common.exception;

import com.ai.common.enums.StatusCode;

public class TradeException extends WarmException {
    public TradeException(StatusCode sc) {
        super(sc);
    }

    public TradeException(StatusCode statusCode, String detail) {
        super(statusCode, detail);
    }

    public TradeException(StatusCode sc, String detail, Throwable cause) {
        super(sc, detail, cause);
    }
}
