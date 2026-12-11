package com.hagydev.kentdesktop.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;

/*
 * Réplica de los cálculos del backend (CreditServiceImpl) para mostrar
 * una vista previa en el formulario antes de guardar. El valor definitivo
 * siempre lo calcula el servidor.
 */
public final class CreditMath {

    /* 20% de interés fijo */
    public static final BigDecimal INTEREST_FACTOR = new BigDecimal("1.20");

    private CreditMath() {}

    public static BigDecimal total(BigDecimal amount) {
        return amount.multiply(INTEREST_FACTOR).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal installment(BigDecimal total, Frequency frequency) {
        return total.divide(BigDecimal.valueOf(frequency.installments()), 2, RoundingMode.HALF_UP);
    }

    /* Semanal: 4 semanas. Diario: 20 días hábiles sin contar domingos. */
    public static LocalDate endDate(LocalDate start, Frequency frequency) {
        if (frequency == Frequency.WEEKLY) return start.plusWeeks(4);
        LocalDate date = start;
        int added = 0;
        while (added < frequency.installments()) {
            date = date.plusDays(1);
            if (date.getDayOfWeek() != DayOfWeek.SUNDAY) added++;
        }
        return date;
    }
}
