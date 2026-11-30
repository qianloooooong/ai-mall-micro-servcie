package com.ai.common.jackson;

import com.ai.common.enums.StatusCode;
import com.ai.common.exception.JacksonDeserializeException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;

import java.io.IOException;
import java.util.regex.Pattern;

public class StrictLongDeserializer extends JsonDeserializer<Long> {

    private static final Pattern ID_PATTERN = Pattern.compile("-?(0|[1-9]\\d{0,18})");

    @Override
    public Long deserialize(JsonParser p, DeserializationContext ctx) throws IOException {
        if (p.currentToken() == JsonToken.VALUE_NULL) {
            return null;
        }
        String raw = p.getValueAsString();
        if (raw == null) {
            return null;
        }
        raw = raw.trim();
        if (!ID_PATTERN.matcher(raw).matches()) {
            throw new JacksonDeserializeException(StatusCode.ID_FORMAT_ERROR, raw);
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new JacksonDeserializeException(StatusCode.ID_OUT_OF_RANGE, raw);
        }
    }
}