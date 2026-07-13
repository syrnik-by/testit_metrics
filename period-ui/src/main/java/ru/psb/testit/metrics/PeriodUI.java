package ru.psb.testit.metrics;

import static ru.psb.testit.metrics.ClientApi.auth;
import static ru.psb.testit.metrics.TMSPeriodMetricsReverse.readConfig;
import static ru.psb.testit.metrics.TMSPeriodMetricsReverse.testItMetricsDashboardPeriodCSV;
import static ru.psb.testit.metrics.data.ProjectData.createYaml;

import com.jgoodies.forms.builder.PanelBuilder;
import com.jgoodies.forms.factories.Borders;
import com.jgoodies.forms.layout.CellConstraints;
import com.jgoodies.forms.layout.FormLayout;
import java.awt.*;
import java.awt.event.InputMethodEvent;
import java.awt.event.InputMethodListener;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;
import javax.swing.*;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.testit.metrics.models.UserPreferences;

@Slf4j
public class PeriodUI extends AbstractUI {

    @Override
    public int getInitialDynHeight() {
        return 5;
    }

    UserPreferences prefs = new UserPreferences("period_prefs");

    private static final long serialVersionUID = 1L;
    private final JTextField nameField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();

    private final JPasswordField testItToken = new JPasswordField();

    private final JTextField dateFrom = new JTextField();
    private final JTextField dateTo = new JTextField();

    private final JTextField scenarioState = new JTextField();
    private final JTextField caseState = new JTextField();
    private final JTextField automationStatusState = new JTextField();

    // default value from file from core (as example)
    private final JTextArea projectData = new JTextArea(20, 15);
    PanelBuilder builder = new PanelBuilder(getFormLayout(initialDynHeight));
    private final JTextField periodMonth = new JTextField();
    private final JTextField periodDays = new JTextField();
    GridBagConstraints gbc = new GridBagConstraints();

    {
        gbc.gridwidth = 4;
        gbc.gridheight = 100;
        gbc.fill = GridBagConstraints.VERTICAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
    }

    CellConstraints labelConstraints = new CellConstraints();
    CellConstraints compConstraints = new CellConstraints();

    private final JButton createButton = new JButton("Создать отчет в формате CSV");
    private final JButton rememberMe = new JButton("Запомнить поля кроме доменного пароля (Java PreferenceAPI)");
    private final JButton forget = new JButton("Сбросить до значений по умолчанию");

    private final ArrayList<JTextField> keys = new ArrayList<>();
    private final ArrayList<JTextField> values = new ArrayList<>();

    public PeriodUI() {
        super("Периодические метрики АТ по проектам из TestIT");
        initComponents();
        setLocationRelativeTo(null);
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
    }

    public static void main(String[] args) {
        log.info("UI mode");
        SwingUtilities.invokeLater(() -> {
            PeriodUI login = new PeriodUI();
            login.setVisible(true);
        });
    }

    public void initComponents() {

        builder.setBorder(Borders.DIALOG_BORDER);

        dateFrom.setName("Дата с");
        dateFrom.getDocument().addDocumentListener(getDocumentListener());
        builder.addLabel(
                "Начало поиска (dd.MM.yyyy): ", labelConstraints.xy(1, 7), dateFrom, compConstraints.xywh(3, 7, 1, 1));

        dateTo.setName("Дата по");
        dateTo.getDocument().addDocumentListener(getDocumentListener());
        builder.addLabel(
                "Конец поиска (dd.MM.yyyy): ", labelConstraints.xy(1, 9), dateTo, compConstraints.xywh(3, 9, 1, 1));
        FormLayout layout = new FormLayout(
                "pref, $lcgap, 50dlu, $rgap, default", // columns
                "pref, $lg, pref, $lg, pref"); // rows

        PanelBuilder periodPanelBuilder = new PanelBuilder(layout);

        JPanel perJPanel = periodPanelBuilder.getPanel();
        perJPanel.setLayout(new GridBagLayout());

        perJPanel.add(periodMonth);
        perJPanel.add(periodDays);
        builder.addLabel(
                "Период отчетности (месяцы, дни): ",
                labelConstraints.xy(1, 11),
                perJPanel,
                compConstraints.xyw(3, 11, 1));
        JScrollPane scrollPane = new JScrollPane(projectData);
        builder.addLabel("Проекты (id или uuid) :", labelConstraints.xy(5, 1));
        builder.addLabel("", labelConstraints.xy(4, 1), scrollPane, compConstraints.xywh(5, 2, 1, 11));

        builder.addLabel("Кастомные условия (отдельное значеник в выгрузке)", labelConstraints.xy(1, 15));

        builder.addLabel("Статус", labelConstraints.xy(1, 17), caseState, compConstraints.xywh(3, 17, 1, 1));
        builder.addLabel(
                "Статус сценария", labelConstraints.xy(1, 19), scenarioState, compConstraints.xywh(3, 19, 1, 1));
        builder.addLabel(
                "Статус автоматизации",
                labelConstraints.xy(1, 21),
                automationStatusState,
                compConstraints.xywh(3, 21, 1, 1));
        addListeners();
    }

    @Override
    public void customFieldsInit() {}

    private static FormLayout getFormLayout(int height) {

        return new FormLayout(
                "left:pref, 2dlu, pref, 2dlu, pref:g",
                "pref, 3dlu, pref, 3dlu, pref, 3dlu, pref, 3dlu, pref, 3dlu, pref, 3dlu, pref, 3dlu"
                        .concat(", pref, 3dlu".repeat(height))
                        .concat(", pref"));
    }

    @SneakyThrows
    private void addListeners() {

        createButton.addActionListener(e -> {
            try {

                auth(testItToken.getText());
                // TODO через предикат!
                var filter = TMSPeriodMetricsReverse.getFilter();
                filter.put("Статус сценария", scenarioState.getText());
                filter.put("Статус", caseState.getText());
                filter.put("Статус автоматизации", automationStatusState.getText());

                testItMetricsDashboardPeriodCSV(
                        dateFrom.getText(),
                        dateTo.getText(),
                        Period.of(0, Integer.parseInt(periodMonth.getText()), Integer.parseInt(periodDays.getText())),
                        dataPath());

                JOptionPane.showMessageDialog(
                        PeriodUI.this, "Файл с данными создан", "Итоги", JOptionPane.INFORMATION_MESSAGE);

            } catch (Exception exception) {
                log.error("Ошибка запуска");
                JOptionPane.showInternalMessageDialog(
                        PeriodUI.this,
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

    @SneakyThrows
    private String dataPath() {
        Path tempFile = createYaml(
                Arrays.stream(projectData.getText().split("\n")).collect(Collectors.toList()), nameField.getText());
        tempFile.toFile().deleteOnExit();
        return tempFile.toAbsolutePath().toString();
    }

    public void prefillValue() {
        super.prefillValue();

        String projects = prefs.getUserPreference("projects", readConfig());

        projectData.setText(projects);

        String periodM = prefs.getUserPreference("periodM", "1");
        String periodD = prefs.getUserPreference("periodD", "0");

        periodDays.setText(periodD);
        periodMonth.setText(periodM);

        var localDateTo = LocalDate.now().withDayOfMonth(1);
        var localDateFrom = localDateTo.minusMonths(7);

        dateFrom.setText(
                prefs.getUserPreference("dateFrom", localDateFrom.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))));
        dateTo.setText(
                prefs.getUserPreference("dateTo", localDateTo.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))));

        scenarioState.setText(prefs.getUserPreference("scenState", ""));
        caseState.setText(prefs.getUserPreference("state", ""));
        automationStatusState.setText(prefs.getUserPreference("autoState", ""));
    }

    public void updatePrefs() {
        Preferences data = prefs.getUserPrefs();
        super.updatePrefs();
        data.put("periodM", periodMonth.getText());
        data.put("periodD", periodDays.getText());
        data.put("projects", projectData.getText());
        data.put("token", testItToken.getText());
        data.put("dateFrom", dateFrom.getText());
        data.put("dateTo", dateTo.getText());

        data.put("scenState", scenarioState.getText());
        data.put("state", caseState.getText());
        data.put("autoState", automationStatusState.getText());
    }

    @SneakyThrows
    private void reset() {
        Preferences data = prefs.getUserPrefs();
        data.clear();
        prefillValue();
    }

    @Override
    public void updateButtonState() {
        createButton.setEnabled(loginState()
                && !dateTo.getText().isEmpty()
                && !dateFrom.getText().isEmpty()
                && !projectData.getText().isEmpty()
                && !periodDays.getText().isEmpty()
                && !periodMonth.getText().isEmpty());
    }

    public InputMethodListener dynamicListener() {

        return new InputMethodListener() {
            @Override
            public void inputMethodTextChanged(InputMethodEvent event) {
                initComponents();
            }

            @Override
            public void caretPositionChanged(InputMethodEvent event) {}
        };
    }
}
