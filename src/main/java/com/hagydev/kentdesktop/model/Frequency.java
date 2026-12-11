package com.hagydev.kentdesktop.model;

/* Frecuencia de pago de un crédito (FrequencyPayment en el backend) */
public enum Frequency {
    DAILY("Diario", 20),
    WEEKLY("Semanal", 4);

    private final String label;
    private final int installments;

    Frequency(String label, int installments) {
        this.label = label;
        this.installments = installments;
    }

    public String label() { return label; }

    /* Número de cuotas con que el backend divide el total */
    public int installments() { return installments; }

    @Override
    public String toString() { return label; }
}
