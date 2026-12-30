package com.evfleet.core.infrastructure.cache;

import java.lang.reflect.Type;
import tools.jackson.databind.ObjectMapper;

/**
 * Doi gia tri cache sang JSON va nguoc lai.
 *
 * <p>Dung chung {@code ObjectMapper} voi tang HTTP, nen chuoi sinh ra la snake_case va doc duoc boi
 * ban Python, va nguoc lai.
 */
public final class JsonCodec {

    private final ObjectMapper mapper;

    public JsonCodec(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public String encode(Object value) {
        return mapper.writeValueAsString(value);
    }

    public <T> T decode(String json, Type type) {
        return mapper.readValue(json, mapper.getTypeFactory().constructType(type));
    }
}
