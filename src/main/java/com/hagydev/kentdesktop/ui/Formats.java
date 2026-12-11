package com.hagydev.kentdesktop.ui;

import javafx.scene.control.DatePicker;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/*
 * Formatos de moneda y fecha. Se usan patrones fijos (no dependientes del
 * locale del sistema) para que la app se vea igual en cualquier equipo.
 */
public final class Formats {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Formats() {}

    public static String money(BigDecimal value) {
        if (value == null) return "—";
        /* DecimalFormat no es thread-safe: se crea uno por llamada */
        return new DecimalFormat("$#,##0.00", DecimalFormatSymbols.getInstance(Locale.US)).format(value);
    }

    public static String date(LocalDate value) {
        return value == null ? "—" : DATE.format(value);
    }

    public static String dateTime(LocalDateTime value) {
        return value == null ? "—" : DATE_TIME.format(value);
    }

    /* Acepta "1500", "1,500.50" o "$1,500". Devuelve null si no es un monto válido mayor a cero. */
    public static BigDecimal parseAmount(String text) {
        if (text == null) return null;
        String clean = text.replace("$", "").replace(",", "").trim();
        if (clean.isEmpty()) return null;
        try {
            BigDecimal value = new BigDecimal(clean);
            if (value.signum() <= 0 || value.scale() > 2) return null;
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }

    /* Monto para precargar en un TextField, sin símbolo ni separadores de miles */
    public static String plainAmount(BigDecimal value) {
        return value == null ? "" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /* DatePicker con formato dd/MM/yyyy */
    public static void configure(DatePicker picker) {
        picker.setPromptText("dd/mm/aaaa");
        picker.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate value) {
                return value == null ? "" : DATE.format(value);
            }

            @Override
            public LocalDate fromString(String text) {
                if (text == null || text.isBlank()) return null;
                try {
                    return LocalDate.parse(text.trim(), DATE);
                } catch (DateTimeParseException e) {
                    return null;
                }
            }
        });
    }
}
