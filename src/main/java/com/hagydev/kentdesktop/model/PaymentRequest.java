package com.hagydev.kentdesktop.model;

import java.math.BigDecimal;

/* Cuerpo para POST /payment */
public record PaymentRequest(Long creditId, Long collectorId, BigDecimal amount) {}
