package com.hagydev.kentdesktop.model;

/* Roles de usuario definidos en el backend */
public enum UserRole {
    SUPER_ADMIN("Super admin", "badge-danger"),
    ADMIN("Administrador", "badge-info"),
    COLLECTOR("Cobrador", "badge-warning");

    private final String label;
    private final String styleClass;

    UserRole(String label, String styleClass) {
        this.label = label;
        this.styleClass = styleClass;
    }

    public String label() { return label; }

    public String styleClass() { return styleClass; }

    @Override
    public String toString() { return label; }
}
