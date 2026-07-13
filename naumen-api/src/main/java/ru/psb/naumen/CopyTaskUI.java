package ru.psb.naumen;

import java.awt.*;
import java.util.Arrays;
import java.util.List;
import java.util.prefs.Preferences;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.naumen.service.NaumenApiService;
import ru.psb.naumen.service.NaumenTaskApi;
import ru.psb.testit.metrics.*;
import ru.psb.testit.metrics.enums.FieldType;
import ru.psb.testit.metrics.helpers.FormValidator;
import ru.psb.testit.metrics.models.FieldInfo;
import ru.psb.testit.metrics.models.UserPreferences;

@Slf4j
public class CopyTaskUI extends AbstractUI {

    public int mainButtonRow() {
        return 9;
    }

    public static final String PROJECT = "project";
    UserPreferences prefs = new UserPreferences("project_prefs");

    // default value from file from core (as example)
    private final JTextField releaseName = new JTextField();
    private final JTextField targettedTaskToCopy = new JTextField();
    private final JTextField destinationProject = new JTextField();

    private final JTextField resultTask = new JTextField();

    private List<FieldInfo> allFields;

    public CopyTaskUI() {
        super("Копирование задач c подздадачами Naumen");
        // Инициализируем список всех полей для валидации
        initFieldList();
        initComponents();
        updateButtonState();
        // Вызываем валидацию после инициализации
        SwingUtilities.invokeLater(() -> {
            validateAndUpdateButton();
        });
        setLocationRelativeTo(null);
        testItToken.setOpaque(false);
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
    }

    public static void main(String[] args) {
        log.info("UI mode");
        SwingUtilities.invokeLater(() -> {
            CopyTaskUI login = new CopyTaskUI();
            login.setVisible(true);
        });
    }

    /**
     * Инициализация списка всех полей формы
     */
    private void initFieldList() {
        allFields = Arrays.asList(
                new FieldInfo(nameField, "доменное имя", FieldType.TEXT),
                new FieldInfo(passwordField, "пароль", FieldType.PASSWORD),
                new FieldInfo(targettedTaskToCopy, "исходная задача"),
                new FieldInfo(destinationProject, "Проект-назначение"));
    }

    /**
     * Валидация формы и обновление состояния кнопки
     */
    private void validateAndUpdateButton() {
        boolean allFieldsFilled = FormValidator.updateButtonState(
                createButton, allFields, () -> {} // дополнительная проверка для чекбоксов
                );
    }

    @Override
    public void addTokenField() {}

    @Override
    public void customFieldsInit() {
        resultTask.setEnabled(false);
        resultTask.setText("");
        destinationProject.getDocument().addDocumentListener(getDocumentListener());
        destinationProject.setPreferredSize(prefered);
        targettedTaskToCopy.setPreferredSize(prefered);

        targettedTaskToCopy.getDocument().addDocumentListener(getDocumentListener());
        testItToken.setPreferredSize(new Dimension(0, 0));

        builder.addLabel(
                "Проект-назначение: ", labelConstraints.xy(1, 5), destinationProject, compConstraints.xywh(3, 5, 1, 1));

        targettedTaskToCopy.setName("UUID задачи к копированию");

        builder.addLabel(
                "UUID задачи к копированию: ",
                labelConstraints.xy(1, 7),
                targettedTaskToCopy,
                compConstraints.xywh(3, 7, 1, 1));

        builder.addLabel(
                "Ссылка на Новую задачу: ", labelConstraints.xy(1, 11), resultTask, compConstraints.xywh(3, 11, 3, 1));

        builder.addLabel("Новое имя релиза:", labelConstraints.xy(5, 1));
        builder.addLabel("", labelConstraints.xy(4, 1), releaseName, compConstraints.xywh(5, 2, 1, 2));

        addListeners();
        createButton.setText("Скопировать задачу с подзадачами");

        addValidationListeners();
    }

    @Override
    public void defaultAuthFromUI() {}

    @SneakyThrows
    private void addListeners() {

        createButton.addActionListener(e -> {
            errorHandler.executeWithProgress(
                    "`Копирование задач`",
                    () -> {
                        NaumenApiService.instance().auth(nameField.getText().trim(), passwordField.getPassword());
                        String taskLink = new NaumenTaskApi()
                                .copyTask(
                                        destinationProject.getText().trim(),
                                        targettedTaskToCopy.getText().trim(),
                                        null,
                                        true,
                                        releaseName.getText());
                        resultTask.setText(taskLink);
                        resultTask.setEnabled(true);
                        return "Задачи скопированы";
                    },
                    result -> {
                        // Этот код выполнится после успешного завершения
                        errorHandler.showSuccess(
                                "Задачи созданы. Список представлен в логе, ссылка на корневую указана выше");
                    });
        });

        rememberMe.addActionListener(e -> {
            try {
                updatePrefs();
                errorHandler.showSuccess("Настройки сохранены");
            } catch (Exception ex) {
                errorHandler.showError("Ошибка при сохранении настроек", ex);
            }
        });

        forget.addActionListener(e -> {
            try {
                reset();
                errorHandler.showInfo("Значения сброшены к настройкам по умолчанию");
            } catch (Exception ex) {
                errorHandler.showError("Ошибка при сбросе настроек", ex);
            }
        });
    }

    /**
     * Добавление слушателей для автоматической валидации
     */
    private void addValidationListeners() {
        // Для всех текстовых полей
        for (FieldInfo fieldInfo : allFields) {
            fieldInfo.getField().getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    validateAndUpdateButton();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    validateAndUpdateButton();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    validateAndUpdateButton();
                }
            });
        }
    }

    public void prefillValue() {
        super.prefillValue();

        String projects = prefs.getUserPreference("release", "Release_2026.03.21");
        releaseName.setText(projects);
        destinationProject.setText(prefs.getUserPreference("projDestination", "PMprojects$21929402"));
        targettedTaskToCopy.setText(prefs.getUserPreference("taskToCopy", "GMtask$137759235"));
    }

    public void updatePrefs() {
        Preferences data = prefs.getUserPrefs();
        super.updatePrefs();

        data.put("taskToCopy", targettedTaskToCopy.getText());
        data.put("release", releaseName.getText());
        data.put("projDestination", destinationProject.getText());
    }

    @SneakyThrows
    private void reset() {
        Preferences data = prefs.getUserPrefs();
        data.clear();
        prefillValue();
    }

    @Override
    public void updateButtonState() {
        validateAndUpdateButton();
    }
}
