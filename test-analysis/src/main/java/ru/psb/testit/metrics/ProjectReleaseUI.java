package ru.psb.testit.metrics;

import com.jgoodies.forms.builder.ButtonBarBuilder2;
import com.jgoodies.forms.factories.Borders;
import com.jgoodies.forms.layout.CellConstraints;
import java.util.prefs.Preferences;
import javax.swing.*;
import javax.swing.event.ChangeListener;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.naumen.service.NaumenApiService;
import ru.psb.testit.metrics.models.UserPreferences;

@Slf4j
public class ProjectReleaseUI extends AbstractUI {

    @Override
    public int getInitialDynHeight() {
        return 5;
    }

    public int mainButtonRow() {
        return 21;
    }

    public static final String PROJECT = "project";
    UserPreferences prefs = new UserPreferences("test_analysis");
    // default value from file from core (as example)
    private final JTextField projectData = new JTextField("8304", 6);

    private final JTextField planId = new JTextField();

    private final JTextField releaseVersion = new JTextField();

    // Даты прохождения в тест-планах
    private final JTextField naumenProjectCode = new JTextField();

    private final JButton matchTasksAndReportCSVs = new JButton("Сверка задач из ТМС и Naumen");

    private final JButton createPlanReport = new JButton("Отчет по секциям");

    private final JRadioButton plan = new JRadioButton("Тест-план");
    private final JRadioButton rm = new JRadioButton("Все Тест-кейсы");

    private final JRadioButton sectName = new JRadioButton("Имя секции");
    private final JRadioButton reference = new JRadioButton("Поле reference в т-к");

    private final ButtonGroup refChoice = new ButtonGroup();
    private final ButtonGroup sourceChoice = new ButtonGroup();

    private final JCheckBox cftBox = new JCheckBox("Complex FT", true);
    private final JCheckBox usBox = new JCheckBox("UserStory", true);
    private final JCheckBox sftBox = new JCheckBox("Simple FT", false);

    private final JCheckBox addTag = new JCheckBox("Метка \"Замечание_ТА\" в NPR");
    private final JCheckBox addComment = new JCheckBox("Коммент по Т-К", false);

    public ProjectReleaseUI() {
        super("Тест-анализ. Проверка релиза");
        initComponents();
        setLocationRelativeTo(null);
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
    }

    public static void main(String[] args) {
        log.info("UI mode");
        SwingUtilities.invokeLater(() -> {
            ProjectReleaseUI page = new ProjectReleaseUI();
            // page.customFieldsInit();
            page.setVisible(true);
        });
    }

    @Override
    public void customFieldsInit() {

        releaseVersion.getDocument().addDocumentListener(getDocumentListener());

        builder.setBorder(Borders.DIALOG_BORDER);
        CellConstraints labelConstraints = new CellConstraints();
        CellConstraints compConstraints = new CellConstraints();
        builder.addLabel(
                "Версия релиза (имя тест-плана должно совпадать или указан план ID)/Секция: ",
                labelConstraints.xy(5, 5),
                releaseVersion,
                compConstraints.xywh(5, 7, 1, 1));

        planId.setPreferredSize(prefered);
        planId.getDocument().addDocumentListener(getDocumentListener());

        builder.addLabel(
                "Код проекта в Наумен: ", labelConstraints.xy(1, 7), naumenProjectCode, compConstraints.xy(3, 7));

        JScrollPane scrollPane = new JScrollPane(projectData);
        builder.addLabel("Проект (id или uuid):", labelConstraints.xy(5, 1));

        builder.addLabel("", labelConstraints.xy(4, 1), scrollPane, compConstraints.xywh(5, 2, 1, 2));

        ButtonBarBuilder2 customButtonBarBuilder = new ButtonBarBuilder2();

        // customButtonBarBuilder.addGridded(matchTasksAndReportCSVs);
        // buttonBarBuilder.setOpaque(true);
        // buttonBarBuilder.addGriddedButtons(new JButton[] {createButton, rememberMe, forget});

        // buttonBarBuilder.addUnrelatedGap();
        buttonBarBuilder.addGridded(matchTasksAndReportCSVs);

        // buttonBarBuilder.addGriddedButtons(new JButton[] {createButton, rememberMe, forget,
        // matchTasksAndReportCSVs});

        customButtonBarBuilder.addButton(new JLabel(" ".repeat(10).concat("Источник:")));
        customButtonBarBuilder.addButton(plan);
        customButtonBarBuilder.addButton(rm);

        // customButtonBarBuilder.addGridded(reference);
        // customButtonBarBuilder.addGridded(sectName);
        JPanel buttonBar = customButtonBarBuilder.getPanel();
        // builder.add(createPlanReport, compConstraints.xy(1, 19));

        sourceChoice.add(plan);

        refChoice.add(reference);
        sectName.setSelected(true);
        refChoice.add(sectName);

        customButtonBarBuilder.addButton(new JLabel(" ".repeat(15).concat("Связь с ALM:")));
        customButtonBarBuilder.addButton(reference);
        customButtonBarBuilder.addButton(sectName);
        builder.addLabel("План ID: ", labelConstraints.xy(1, 13), planId, compConstraints.xywh(2, 13, 2, 1));

        builder.add(buttonBar, compConstraints.xyw(4, 13, 2));

        plan.setSelected(true);
        sourceChoice.add(rm);
        matchTasksAndReportCSVs.setEnabled(false);

        ButtonBarBuilder2 checkBoxes = new ButtonBarBuilder2();
        // checkBoxes.addGlue();

        checkBoxes.addButton(cftBox);
        checkBoxes.addButton(usBox);
        checkBoxes.addButton(sftBox);
        // checkBoxes.setLeftToRight(true);
        // checkBoxes.addButton(addTag);

        var cbPanel = checkBoxes.getPanel();
        builder.add(addTag, compConstraints.xy(1, 19));
        builder.add(addComment, compConstraints.xy(3, 19));

        builder.add(cbPanel, compConstraints.xyw(5, 19, 1));

        rememberMe.setText("Запомнить поля кроме пароля");
        createButton.setText("Отчет по секциям из тест-плана");
        plan.addChangeListener(getChangeListener());
        rm.addChangeListener(getChangeListener());
        addListeners();
    }

    @SneakyThrows
    private void addListeners() {

        createButton.addActionListener(e -> {
            try {
                defaultAuthFromUI();
                new TestPlanReporter(Integer.parseInt(planId.getText()), projectData.getText()).printCsvAggReport();

                if (releaseVersion.getText().trim().isEmpty()) {
                    log.warn(
                            "Поле релиз не заполнено, отчет по маппингу тест-плана и тестовой модели не будет сформирован");
                }
                JOptionPane.showMessageDialog(
                        ProjectReleaseUI.this, "Файл с данными создан", "Итоги", JOptionPane.INFORMATION_MESSAGE);

            } catch (Exception exception) {
                log.error("Ошибка запуска", exception);
                JOptionPane.showInternalMessageDialog(
                        this,
                        "Что-то пошло не так, проверьте правильность введенных данных",
                        "Ошибка",
                        JOptionPane.INFORMATION_MESSAGE);
            }
        });

        createPlanReport.addActionListener(e -> {
            try {
                defaultAuthFromUI();
                new TestPlanReporter(Integer.parseInt(planId.getText()), projectData.getText()).printCsvSuiteReport();

                JOptionPane.showMessageDialog(
                        ProjectReleaseUI.this, "Файл с данными создан", "Итоги", JOptionPane.INFORMATION_MESSAGE);

            } catch (Exception exception) {
                log.error("Ошибка запуска", exception);
                JOptionPane.showInternalMessageDialog(
                        this,
                        "Что-то пошло не так, проверьте правильность введенных данных",
                        "Ошибка",
                        JOptionPane.INFORMATION_MESSAGE);
            }
        });

        matchTasksAndReportCSVs.addActionListener(e -> {
            try {
                defaultAuthFromUI();
                NaumenApiService.instance().auth(nameField.getText(), passwordField.getPassword());
                TestAnalysis.checkReleaseByTestAnalysis(
                        projectData.getText().trim(),
                        releaseVersion.getText().trim(),
                        naumenProjectCode.getText().trim(),
                        sourceChoice.isSelected(rm.getModel()),
                        refChoice.isSelected(sectName.getModel()),
                        new CheckBoxStates(cftBox.isSelected(), usBox.isSelected(), sftBox.isSelected()),
                        addTag.isSelected(),
                        addComment.isSelected(),
                        getPlanIds());

                JOptionPane.showMessageDialog(
                        ProjectReleaseUI.this, "Файлы с данными созданы", "Итоги", JOptionPane.INFORMATION_MESSAGE);

            } catch (Exception exception) {
                log.error("Ошибка запуска", exception);
                JOptionPane.showInternalMessageDialog(
                        this,
                        "Что-то пошло не так, проверьте правильность введенных данных",
                        "Ошибка",
                        JOptionPane.INFORMATION_MESSAGE);
            }
        });

        rememberMe.addActionListener(e -> {
            updatePrefs();
        });

        forget.addActionListener(e -> {
            reset();
        });
    }

    private String getPlanIds() {
        if (planId.getText().isEmpty()) {
            return "";
        }
        return planId.getText();
    }

    public void prefillValue() {
        super.prefillValue();

        String projects = prefs.getUserPreference(PROJECT, "8304");
        projectData.setText(projects);
        naumenProjectCode.setText(prefs.getUserPreference("projectCode", "PSBCORP"));
        releaseVersion.setText(prefs.getUserPreference("release", ""));
        planId.setText(prefs.getUserPreference("plan", ""));
    }

    public void updatePrefs() {
        super.updatePrefs();
        Preferences data = prefs.getUserPrefs();
        data.put(PROJECT, projectData.getText());
        data.put("release", releaseVersion.getText());
        data.put("projectCode", naumenProjectCode.getText());
        data.put("plan", planId.getText());
    }

    @SneakyThrows
    private void reset() {
        Preferences data = prefs.getUserPrefs();
        data.clear();
        prefillValue();
    }

    private ChangeListener getChangeListener() {
        return e -> updateButtonState();
    }

    @Override
    public void updateButtonState() {
        createButton.setEnabled(activeButtons() && planId.getText().matches("[0-9;]+"));
        createPlanReport.setEnabled(activeButtons() && planId.getText().matches("[0-9;]+"));
        addComment.setEnabled(plan.isSelected());
        if (!plan.isSelected()) {
            addComment.setSelected(false);
        }

        matchTasksAndReportCSVs.setEnabled(activeButtons()
                && !releaseVersion.getText().isEmpty()
                && !naumenProjectCode.getText().isEmpty()
                && (plan.isSelected() && (!planId.getText().isEmpty())
                        || !releaseVersion.getText().isEmpty()
                        || !plan.isSelected()));
    }

    private boolean activeButtons() {
        return super.loginState() && !projectData.getText().isEmpty();
    }
}
