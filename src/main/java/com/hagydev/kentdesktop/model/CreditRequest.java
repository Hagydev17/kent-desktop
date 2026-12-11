package com.hagydev.kentdesktop.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/* Cuerpo para POST /credit */
public record CreditRequest(Long clientId, BigDecimal amount, Frequency frequency, LocalDate startDate) {}
