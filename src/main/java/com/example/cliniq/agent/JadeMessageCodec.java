package com.example.cliniq.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class JadeMessageCodec {

    private final ObjectMapper objectMapper;

    public JadeMessageCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize ACL payload.", exception);
        }
    }

    public <T> T read(String content, Class<T> type) {
        try {
            return objectMapper.readValue(content, type);
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to deserialize ACL payload into " + type.getSimpleName(), exception);
        }
    }
}
