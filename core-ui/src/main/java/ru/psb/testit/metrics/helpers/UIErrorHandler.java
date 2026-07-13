package ru.psb.testit.metrics.helpers;

import java.awt.*;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.*;
import lombok.extern.slf4j.Slf4j;

/**
 * Класс для обработки ошибок и отображения прогресса в UI
 */
@Slf4j
public class UIErrorHandler {

    private final JLabel statusLabel;
    private final JProgressBar progressBar;
    private final Component parentComponent;

    // Цвета для разных статусов
    private static final Color COLOR_INFO = new Color(0, 120, 215);
    private static final Color COLOR_SUCCESS = new Color(0, 150, 0);
    private static final Color COLOR_WARNING = new Color(255, 140, 0);
    private static final Color COLOR_ERROR = new Color(200, 0, 0);

    public UIErrorHandler(Component parentComponent, JLabel statusLabel, JProgressBar progressBar) {
        this.parentComponent = parentComponent;
        this.statusLabel = statusLabel;
        this.progressBar = progressBar;

        // Начальная настройка
        if (progressBar != null) {
            progressBar.setVisible(false);
            progressBar.setStringPainted(true);
        }
    }

    /**
     * Показать информационное сообщение
     */
    public void showInfo(String message) {
        updateStatus(message, COLOR_INFO);
        log.info(message);
    }

    /**
     * Показать сообщение об успехе
     */
    public void showSuccess(String message) {
        updateStatus("✓ " + message, COLOR_SUCCESS);
        log.info(message);
    }

    /**
     * Показать пред упреждение
     */
    public void showWarning(String message) {
        updateStatus("⚠ " + message, COLOR_WARNING);
        log.warn(message);
    }

    /**
     * Показать ошибку
     */
    public void showError(String message, Throwable e) {
        String errorMsg = "✗ " + message;
        updateStatus(errorMsg, COLOR_ERROR);
        log.error(message, e);

        // Показываем диалог с ошибкой
        JOptionPane.showMessageDialog(
                parentComponent,
                message + "\n\nПроверьте правильность заполнения полей, детали в логе",
                "Ошибка",
                JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Показать ошибку с возможностью показать детали
     */
    public void showError(String message, String details, Throwable e) {
        String errorMsg = "✗ " + message;
        updateStatus(errorMsg, COLOR_ERROR);
        log.error(message + " - " + details, e);

        // Создаем сообщение с деталями
        String fullMessage = message + "\n\nДетали: " + details + (e != null ? "\n\nОшибка: " + e.getMessage() : "");

        JOptionPane.showMessageDialog(parentComponent, fullMessage, "Ошибка", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Очистить статус
     */
    public void clearStatus() {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText("Готов");
            statusLabel.setForeground(Color.GRAY);
        });
    }

    /**
     * Обновить текст статуса
     */
    private void updateStatus(String text, Color color) {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText(text);
            statusLabel.setForeground(color);
        });
    }

    /**
     * Выполнить задачу с отображением прогресса
     */
    public <T> void executeWithProgress(String taskName, ProgressTask<T> task, Consumer<T> onSuccess) {
        // Показываем прогресс
        SwingUtilities.invokeLater(() -> {
            progressBar.setVisible(true);
            progressBar.setIndeterminate(true);
            progressBar.setString(taskName + "...");
            updateStatus(taskName + "...", COLOR_INFO);
        });

        // Выполняем задачу в фоне
        SwingWorker<T, Void> worker = new SwingWorker<>() {
            @Override
            protected T doInBackground() throws Exception {
                return task.execute();
            }

            @Override
            protected void done() {
                try {
                    T result = get();
                    SwingUtilities.invokeLater(() -> {
                        progressBar.setVisible(false);
                        progressBar.setIndeterminate(false);
                        onSuccess.accept(result);
                    });
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showError(taskName + " прерван", e);
                } catch (ExecutionException e) {
                    showError("Ошибка при " + taskName, e.getCause() != null ? e.getCause() : e);
                } finally {
                    SwingUtilities.invokeLater(() -> {
                        progressBar.setVisible(false);
                        progressBar.setIndeterminate(false);
                    });
                }
            }
        };

        worker.execute();
    }

    /**
     * Функциональный интерфейс для задачи с прогрессом
     */
    @FunctionalInterface
    public interface ProgressTask<T> {
        T execute() throws Exception;
    }
}
