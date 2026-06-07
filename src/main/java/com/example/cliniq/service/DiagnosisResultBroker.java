package com.example.cliniq.service;

import com.example.cliniq.domain.DiagnosisResultDto;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public final class DiagnosisResultBroker {

    private static final ConcurrentHashMap<String, CompletableFuture<DiagnosisResultDto>> WAITING = new ConcurrentHashMap<>();

    private DiagnosisResultBroker() {
    }

    public static String startConversation() {
        String conversationId = UUID.randomUUID().toString();
        WAITING.put(conversationId, new CompletableFuture<>());
        return conversationId;
    }

    public static void complete(String conversationId, DiagnosisResultDto result) {
        CompletableFuture<DiagnosisResultDto> future = WAITING.remove(conversationId);
        if (future != null) {
            future.complete(result);
        }
    }

    public static void fail(String conversationId, Throwable error) {
        CompletableFuture<DiagnosisResultDto> future = WAITING.remove(conversationId);
        if (future != null) {
            future.completeExceptionally(error);
        }
    }

    public static DiagnosisResultDto await(String conversationId, Duration timeout) {
        CompletableFuture<DiagnosisResultDto> future = WAITING.get(conversationId);
        if (future == null) {
            throw new IllegalStateException("No diagnosis session was started for conversation " + conversationId);
        }

        try {
            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to obtain diagnosis result for conversation " + conversationId, exception);
        } finally {
            WAITING.remove(conversationId);
        }
    }
}
