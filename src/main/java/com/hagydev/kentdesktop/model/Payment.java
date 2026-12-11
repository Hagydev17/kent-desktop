package com.hagydev.kentdesktop.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/* Pago tal como lo devuelve GET /payment */
public record Payment(
        Long id,
        Long creditId,
        Long collectorId,
        BigDecimal amount,
        LocalDate paymentDate,
        LocalDateTime createdAt
) {}
