package com.example.cliniq.service;

import com.example.cliniq.domain.DiagnosisRequestDto;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.springframework.stereotype.Service;

@Service
public class DiagnosisRequestQueue {

    private final Queue<DiagnosisRequestDto> requests = new ConcurrentLinkedQueue<>();

    public void submit(DiagnosisRequestDto request) {
        requests.add(Objects.requireNonNull(request, "request"));
    }

    public DiagnosisRequestDto poll() {
        return requests.poll();
    }
}
