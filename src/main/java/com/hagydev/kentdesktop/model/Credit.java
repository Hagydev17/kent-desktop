package com.hagydev.kentdesktop.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/* Crédito tal como lo devuelve GET /credit. "payment" es el monto de cada cuota. */
public record Credit(
        Long id,
        Long clientId,
        BigDecimal amount,
        BigDecimal totalAmount,
        BigDecimal payment,
        Frequency frequency,
        LocalDate startDate,
        LocalDate endDate,
        CreditStatus status,
        LocalDateTime createdAt
) {

    public boolean isActive() {
        return status == CreditStatus.ACTIVE;
    }
}
