package ru.psb.testit.metrics;

import java.time.LocalDate;
import java.time.OffsetTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.prefs.Preferences;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.testit.client.model.ProjectModel;
import ru.psb.testit.metrics.dialogs.ReportWizardDialog;
import ru.psb.testit.metrics.enums.FieldType;
import ru.psb.testit.metrics.helpers.FormValidator;
import ru.psb.testit.metrics.models.FieldInfo;
import ru.psb.testit.metrics.models.UserPreferences;

@Slf4j
public class ProjectUI extends AbstractUI {

    public int readMax() {
        return Optional.ofNullable(triesTo.getText())
                .filter(s -> !s.isEmpty())
                .map(Integer::valueOf)
                .orElse(Integer.MAX_VALUE);
    }

    public int readMin() {
        return Optional.ofNullable(triesFrom.getText())
                .filter(s -> !s.isEmpty())
                .map(Integer::valueOf)
                .orElse(0);
    }

    public int mainButtonRow() {
        return 19;
    }

    public static final String PROJECT = "project";
    UserPreferences prefs = new UserPreferences("project_prefs");

    // default value from file from core (as example)
    private final JTextField projectData = new JTextField();

    private final JTextField tag = new JTextField();

    // Даты прохождения в тест-планах
    private final JFormattedTextField dateFrom = new JFormattedTextField();
    private final JFormattedTextField dateTo = new JFormattedTextField();

    private final JFormattedTextField triesFrom = new JFormattedTextField();
    private final JFormattedTextField triesTo = new JFormattedTextField();
    private final JFormattedTextField updateTo = new JFormattedTextField();

    private List<FieldInfo> allFields;

    public ProjectUI() {
        super("Регрессионная модель проекта");
        // Инициализируем список всех полей для валидации
        initFieldList();
        initComponents();
        updateButtonState();
        // Вызываем валидацию после инициализации
        SwingUtilities.invokeLater(this::validateAndUpdateButton);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
    }

    public static void main(String[] args) {
        log.info("UI mode");
        SwingUtilities.invokeLater(() -> {
            ProjectUI login = new ProjectUI();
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
                new FieldInfo(testItToken, "токен", FieldType.PASSWORD),
                new FieldInfo(projectData, "проект"),
                new FieldInfo(triesFrom, "попытки от"),
                new FieldInfo(dateFrom, "дата от"),
                new FieldInfo(dateTo, "дата до"),
                new FieldInfo(updateTo, "дата обновления"));
    }

    /**
     * Валидация формы и обновление состояния кнопки
     */
    private void validateAndUpdateButton() {
        FormValidator.updateButtonState(createButton, allFields, () -> {});
    }

    @Override
    public void customFieldsInit() {

        updateTo.getDocument().addDocumentListener(getDocumentListener());
        dateFrom.getDocument().addDocumentListener(getDocumentListener());
        dateTo.getDocument().addDocumentListener(getDocumentListener());
        triesFrom.getDocument().addDocumentListener(getDocumentListener());
        dateFrom.setPreferredSize(prefered);
        triesFrom.setPreferredSize(prefered);
        tag.setPreferredSize(prefered);

        triesTo.getDocument().addDocumentListener(getDocumentListener());
        tag.getDocument().addDocumentListener(getDocumentListener());

        builder.addLabel(
                "Дата первого регресса от: ", labelConstraints.xy(1, 7), dateFrom, compConstraints.xywh(1, 9, 1, 1));

        builder.addLabel("Дата последнего регресса до: ", labelConstraints.xy(3, 7), dateTo, compConstraints.xy(3, 9));

        builder.addLabel(
                "Дата создания т-к до: ", labelConstraints.xy(5, 7), updateTo, compConstraints.xywh(5, 9, 1, 1));

        builder.addLabel("Попыток от: ", labelConstraints.xy(1, 15), triesFrom, compConstraints.xywh(1, 17, 1, 1));

        builder.addLabel(
                "Попыток по (пусто - неограничено):",
                labelConstraints.xy(3, 15),
                triesTo,
                compConstraints.xywh(3, 17, 1, 1));

        tag.setName("Тэг");

        builder.addLabel(
                "Новый тэг (пусто - пропустить): ", labelConstraints.xy(5, 15), tag, compConstraints.xywh(5, 17, 1, 1));

        builder.addLabel("Проект (id или uuid):", labelConstraints.xy(5, 1));
        builder.addLabel("", labelConstraints.xy(4, 1), projectData, compConstraints.xywh(5, 2, 1, 2));

        addValidationListeners();
    }

    @SneakyThrows
    @Override
    protected void addCommonListeners() {

        createButton.addActionListener(e -> {
            try {
                defaultAuthFromUI();

                ProjectModel project = ClientApi.getProjectById(projectData.getText());
                var sections = ClientApi.getSectionsByProject(project);

                ReportWizardDialog wizard = new ReportWizardDialog(this, sections);
                UserSelectionData selection = wizard.showWizard();

                if (!selection.isConfirmed()) {
                    return;
                }

                errorHandler.executeWithProgress(
                        "Создание отчёта",
                        () -> {
                            Main.printProjectTestCaseModelInfo(
                                    projectData.getText(),
                                    tag.getText(),
                                    readMin(),
                                    readMax(),
                                    LocalDate.parse(dateFrom.getText(), DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                                            .atTime(OffsetTime.MIN),
                                    LocalDate.parse(dateTo.getText(), DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                                            .atTime(OffsetTime.MAX),
                                    LocalDate.parse(updateTo.getText(), DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                                            .atTime(OffsetTime.MAX),
                                    selection);

                            return "Отчёт создан";
                        },
                        result -> {
                            errorHandler.showSuccess("Файл с данными создан. " + "Отфильтровано по приоритетам: "
                                    + selection.getSelectedPriorities() + ", типам тестов: "
                                    + selection.getSelectedTestTypes() + ", секциям: "
                                    + selection.getSelectedSectionIds().size() + " секций");
                        });
            } catch (Exception ex) {
                errorHandler.showError("Ошибка при запуске мастера", ex);
            }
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

        String projects = prefs.getUserPreference(PROJECT, "8304");

        projectData.setText(projects);

        var localDateTo = LocalDate.now().withDayOfMonth(1);
        var localDateFrom = localDateTo.minusMonths(7);

        dateFrom.setText(
                prefs.getUserPreference("dateFrom", localDateFrom.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))));
        dateTo.setText(
                prefs.getUserPreference("dateTo", localDateTo.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))));

        updateTo.setText(
                prefs.getUserPreference("updateTo", localDateTo.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))));

        triesFrom.setText(prefs.getUserPreference("triesFrom", "0"));

        triesTo.setText(prefs.getUserPreference("triesTo", ""));

        tag.setText(prefs.getUserPreference("tag", ""));
    }

    public void updatePrefs() {
        Preferences data = prefs.getUserPrefs();
        super.updatePrefs();

        data.put("tag", tag.getText());
        data.put(PROJECT, projectData.getText());
        data.put("triesFrom", triesFrom.getText());
        data.put("triesTo", triesTo.getText());
        data.put("updateTo", updateTo.getText());
        data.put("dateTo", dateTo.getText());
        data.put("dateFrom", dateFrom.getText());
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
