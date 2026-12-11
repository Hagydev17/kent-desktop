package com.hagydev.kentdesktop.ui;

import javafx.scene.control.ComboBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Objects;

/*
 * Opción de un ComboBox que referencia otro registro por id (cliente, crédito, cobrador).
 * Si la lista no se pudo cargar (por ejemplo, el rol no puede consultar /user),
 * el ComboBox pasa a modo editable y se puede escribir el id a mano.
 */
public record IdOption(Long id, String label) {

    @Override
    public String toString() {
        return label;
    }

    /* Instala el converter necesario para el modo editable */
    public static void install(ComboBox<IdOption> combo) {
        combo.setConverter(new StringConverter<>() {
            @Override
            public String toString(IdOption option) {
                return option == null ? "" : option.label();
            }

            @Override
            public IdOption fromString(String text) {
                if (text == null || text.isBlank()) return null;
                String clean = text.trim();
                for (IdOption option : combo.getItems()) {
                    if (option.label().equals(clean)) return option;
                }
                try {
                    long id = Long.parseLong(clean.replace("#", "").trim());
                    return new IdOption(id, "#" + id);
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        });
    }

    /* Carga las opciones, o cambia a captura manual de id si no hay lista disponible */
    public static void populate(ComboBox<IdOption> combo, List<IdOption> options, String manualPrompt) {
        if (options == null) {
            combo.getItems().clear();
            combo.setEditable(true);
            combo.setPromptText(manualPrompt);
        } else {
            combo.setEditable(false);
            combo.getItems().setAll(options);
        }
    }

    /* Id seleccionado (o escrito, en modo editable); null si no hay uno válido */
    public static Long selectedId(ComboBox<IdOption> combo) {
        IdOption option = combo.isEditable()
                ? combo.getConverter().fromString(combo.getEditor().getText())
                : combo.getValue();
        return option == null ? null : option.id();
    }

    /* Selecciona por id; si no está en la lista agrega una opción "#id" */
    public static void select(ComboBox<IdOption> combo, Long id) {
        if (id == null) {
            combo.setValue(null);
            if (combo.isEditable()) combo.getEditor().clear();
            return;
        }
        IdOption match = combo.getItems().stream()
                .filter(option -> Objects.equals(option.id(), id))
                .findFirst()
                .orElse(null);
        if (match == null) {
            match = new IdOption(id, "#" + id);
            if (!combo.isEditable()) combo.getItems().add(match);
        }
        combo.setValue(match);
        if (combo.isEditable()) combo.getEditor().setText(match.label());
    }
}
