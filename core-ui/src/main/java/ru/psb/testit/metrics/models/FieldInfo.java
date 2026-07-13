package ru.psb.testit.metrics.models;

import javax.swing.*;
import ru.psb.testit.metrics.enums.FieldType;

/**
 * Внутренний класс для хранения информации о поле
 */
public class FieldInfo {
    private final JTextField field;
    private final String displayName;
    private final FieldType type;

    public FieldInfo(JTextField field, String displayName) {
        this(field, displayName, FieldType.TEXT);
    }

    public FieldInfo(JTextField field, String displayName, FieldType type) {
        this.field = field;
        this.displayName = displayName;
        this.type = type;
    }

    public JTextField getField() {
        return field;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isFieldEmpty() {
        if (type == FieldType.PASSWORD && field instanceof JPasswordField) {
            return ((JPasswordField) field).getPassword().length == 0;
        }
        return field.getText().trim().isEmpty();
    }
}
