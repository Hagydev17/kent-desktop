package com.hagydev.kentdesktop.model;

/* Estado de un crédito (Status en el backend) */
public enum CreditStatus {
    ACTIVE("Activo", "badge-info"),
    COMPLETED("Completado", "badge-success"),
    OVERDUE("Vencido", "badge-danger");

    private final String label;
    private final String styleClass;

    CreditStatus(String label, String styleClass) {
        this.label = label;
        this.styleClass = styleClass;
    }

    public String label() { return label; }

    /* Clase CSS del badge con que se pinta en las tablas */
    public String styleClass() { return styleClass; }

    @Override
    public String toString() { return label; }
}
