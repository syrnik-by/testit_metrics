package ru.psb.testit.metrics;

import static ru.psb.testit.metrics.ClientApi.auth;

import com.jgoodies.forms.builder.ButtonBarBuilder;
import com.jgoodies.forms.builder.PanelBuilder;
import com.jgoodies.forms.factories.Borders;
import com.jgoodies.forms.layout.CellConstraints;
import com.jgoodies.forms.layout.FormLayout;
import java.awt.*;
import java.util.prefs.Preferences;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.testit.metrics.helpers.UIErrorHandler;
import ru.psb.testit.metrics.models.UserPreferences;

@Slf4j
public abstract class AbstractUI extends JFrame {
    public Dimension prefered = new Dimension(140, 20);

    @Getter
    public int initialDynHeight = 3;

    UserPreferences prefAuth = new UserPreferences("auth");

    private static final long serialVersionUID = 1L;
    public final JTextField nameField = new JTextField();
    public final JPasswordField passwordField = new JPasswordField();

    public final JPasswordField testItToken = new JPasswordField();
    public PanelBuilder builder = new PanelBuilder(getFormLayout(getInitialDynHeight()));

    public GridBagConstraints gbc = new GridBagConstraints();

    public int mainButtonRow() {
        return 13;
    }

    {
        gbc.gridwidth = 4;
        gbc.gridheight = 100;
        gbc.fill = GridBagConstraints.VERTICAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
    }

    public CellConstraints labelConstraints = new CellConstraints();
    public CellConstraints compConstraints = new CellConstraints();
    public ButtonBarBuilder buttonBarBuilder = new ButtonBarBuilder();
    public final JButton createButton = new JButton("Создать отчет");
    public final JButton rememberMe = new JButton("Запомнить поля кроме пароля");
    public final JButton forget = new JButton("Сбросить значения");

    protected JPanel statusPanel = new JPanel(new BorderLayout());
    protected JLabel statusLabel = new JLabel("Готов");
    protected JProgressBar progressBar = new JProgressBar();
    protected UIErrorHandler errorHandler;

    {
        // Настройка статус-панели
        statusPanel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        statusPanel.setBackground(new Color(245, 245, 245));

        // Настройка лейбла
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.PLAIN, 11));
        statusLabel.setForeground(Color.GRAY);

        // Настройка прогресс-бара
        progressBar.setPreferredSize(new Dimension(150, 14));
        progressBar.setVisible(false);

        // Добавляем компоненты
        statusPanel.add(statusLabel, BorderLayout.WEST);
        statusPanel.add(progressBar, BorderLayout.EAST);
    }

    public AbstractUI(String name) {
        super(name);
        this.errorHandler = new UIErrorHandler(this, statusLabel, progressBar);
    }

    public void initComponents() {
        nameField.setName("userName");
        nameField.getDocument().addDocumentListener(getDocumentListener());
        nameField.setPreferredSize(prefered);
        passwordField.setName("password");
        passwordField.getDocument().addDocumentListener(getDocumentListener());
        passwordField.setPreferredSize(prefered);
        rememberMe.setName("rememberMe");
        testItToken.getDocument().addDocumentListener(getDocumentListener());

        builder.setBorder(Borders.DIALOG_BORDER);
        builder.addLabel("&Доменное имя: ", labelConstraints.xy(1, 1), nameField, compConstraints.xywh(3, 1, 1, 1));
        builder.addLabel("Пароль: ", labelConstraints.xy(1, 3), passwordField, compConstraints.xywh(3, 3, 1, 1));
        addTokenField();

        JPanel buttonBar = buttonBarBuilder.getPanel();
        builder.add(buttonBar, compConstraints.xyw(1, mainButtonRow(), 5));

        // buttonBarBuilder.addGlue();
        buttonBarBuilder.addGriddedButtons(new JButton[] {createButton, rememberMe, forget});

        customFieldsInit();

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.add(builder.getPanel(), BorderLayout.CENTER);
        mainPanel.add(statusPanel, BorderLayout.SOUTH);

        Container contentPane = getContentPane();
        contentPane.add(mainPanel);

        addCommonListeners();
        prefillValue();
        pack();
    }

    public void addTokenField() {
        builder.addLabel("&Токен testIt: ", labelConstraints.xy(1, 5), testItToken, compConstraints.xywh(3, 5, 1, 1));
    }

    public abstract void customFieldsInit();

    private static FormLayout getFormLayout(int height) {

        return new FormLayout(
                "left:pref, 5dlu, pref, 5dlu, pref:g",
                "pref, 6dlu, pref, 7dlu, pref, 3dlu, pref, 3dlu, pref, 3dlu, pref, 3dlu, pref, 3dlu"
                        .concat(", pref, 3dlu".repeat(height))
                        .concat(", pref"));
    }

    @SneakyThrows
    protected void addCommonListeners() {

        createButton.addActionListener(e -> {
            try {
                defaultAuthFromUI();

            } catch (Exception exception) {
                log.error("Ошибка запуска");
                JOptionPane.showInternalMessageDialog(
                        AbstractUI.this,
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

    public void defaultAuthFromUI() {
        auth(testItToken.getText());
    }

    public void prefillValue() {

        String login = prefAuth.getUserPreference(
                "username",
                System.getProperty("user.name")
                        .substring(0, System.getProperty("user.name").indexOf("@")));
        nameField.setText(login);
        String token = prefAuth.getUserPreference("token", System.getenv("TMS_PRIVATE_TOKEN"));
        testItToken.setText(token);
    }

    public void updatePrefs() {
        Preferences data = prefAuth.getUserPrefs();
        data.put("username", nameField.getText());
        data.put("token", testItToken.getText());
    }

    @SneakyThrows
    private void reset() {
        Preferences data = prefAuth.getUserPrefs();
        data.clear();
        prefillValue();
    }

    public DocumentListener getDocumentListener() {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateButtonState();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateButtonState();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateButtonState();
            }
        };
    }

    public void updateButtonState() {
        createButton.setEnabled(loginState());
    }

    public boolean loginState() {
        return !nameField.getText().isEmpty()
                && passwordField.getPassword().length != 0
                && testItToken.getPassword().length != 0;
    }
}
