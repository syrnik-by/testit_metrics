package ru.psb.testit.metrics.helpers;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.Border;
import ru.psb.testit.metrics.models.FieldInfo;

/**
 * Утилитный класс для валидации формы и визуальной обратной связи
 */
public class FormValidator {

    private static final Border ERROR_BORDER = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Color.RED, 1), BorderFactory.createEmptyBorder(1, 1, 1, 1));

    private static final Border DEFAULT_BORDER = UIManager.getBorder("TextField.border");

    /**
     * Проверяет заполненность базовых полей аутентификации
     */
    public static boolean areAuthFieldsFilled(
            JTextField nameField, JPasswordField passwordField, JPasswordField tokenField) {
        return !nameField.getText().trim().isEmpty()
                && passwordField.getPassword().length != 0
                && tokenField.getPassword().length != 0;
    }

    /**
     * Проверяет заполненность полей проекта
     */
    public static boolean areProjectFieldsFilled(List<JTextField> requiredFields) {
        return requiredFields.stream().allMatch(field -> !field.getText().trim().isEmpty());
    }

    /**
     * Получает список названий незаполненных полей
     */
    public static List<String> getMissingFields(List<FieldInfo> fields) {
        List<String> missing = new ArrayList<>();
        for (FieldInfo field : fields) {
            if (field.isFieldEmpty()) {
                missing.add(field.getDisplayName());
            }
        }
        return missing;
    }

    /**
     * Подсвечивает незаполненные поля
     */
    public static void highlightEmptyFields(List<FieldInfo> fields) {
        // Сначала сбрасываем подсветку у всех
        resetAllHighlights(fields);

        // Подсвечиваем только пустые
        for (FieldInfo field : fields) {
            if (field.isFieldEmpty()) {
                field.getField().setBorder(ERROR_BORDER);
                field.getField().setToolTipText("Обязательное поле: " + field.getDisplayName());
            }
        }
    }

    /**
     * Сбрасывает подсветку у всех полей
     */
    public static void resetAllHighlights(List<FieldInfo> fields) {
        for (FieldInfo field : fields) {
            field.getField().setBorder(DEFAULT_BORDER);
            field.getField().setToolTipText(null);
        }
    }

    /**
     * Обновляет статус кнопки и подсветку полей
     */
    public static boolean updateButtonState(JButton button, List<FieldInfo> allFields, Runnable additionalCheck) {
        boolean allFilled = allFields.stream().allMatch(field -> !field.isFieldEmpty());

        boolean enabled = allFilled;
        button.setEnabled(enabled);

        if (!allFilled) {
            highlightEmptyFields(allFields);
        } else {
            resetAllHighlights(allFields);
        }

        return enabled;
    }
}
