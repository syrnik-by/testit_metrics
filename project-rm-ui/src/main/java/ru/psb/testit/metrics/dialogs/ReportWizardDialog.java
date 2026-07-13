package ru.psb.testit.metrics.dialogs;

import java.awt.*;
import java.util.List;
import javax.swing.*;
import ru.psb.testit.metrics.UserSelectionData;
import ru.psb.testit.metrics.models.SectionWithInfo;

public class ReportWizardDialog extends JDialog {
    private final UserSelectionData selectionData = new UserSelectionData();
    private CardLayout stepsLayout;
    private JPanel stepsPanel;
    private JButton backButton;
    private JButton nextButton;
    private int currentStep = 0;

    private PriorityStepPanel priorityPanel;
    private TestTypeStepPanel testTypePanel;
    private SectionStepPanel sectionPanel;

    public ReportWizardDialog(Frame owner, List<SectionWithInfo> sections) {
        super(owner, "Мастер создания отчёта", true);
        initUI(sections);
    }

    private void initUI(List<SectionWithInfo> sections) {
        setLayout(new BorderLayout());
        setSize(600, 500);
        setLocationRelativeTo(getOwner());
        setResizable(false);

        JPanel headerPanel = createHeaderPanel();
        add(headerPanel, BorderLayout.NORTH);

        stepsLayout = new CardLayout();
        stepsPanel = new JPanel(stepsLayout);

        priorityPanel = new PriorityStepPanel();
        testTypePanel = new TestTypeStepPanel();
        sectionPanel = new SectionStepPanel(sections);

        stepsPanel.add(priorityPanel, "step0");
        stepsPanel.add(testTypePanel, "step1");
        stepsPanel.add(sectionPanel, "step2");

        add(stepsPanel, BorderLayout.CENTER);

        JPanel navPanel = createNavigationPanel();
        add(navPanel, BorderLayout.SOUTH);

        updateNavigationButtons();
    }

    private JPanel createHeaderPanel() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(20, 20, 10, 20));
        header.setBackground(new Color(240, 248, 255));

        JLabel titleLabel = new JLabel("Создание отчёта по тест-кейсам");
        titleLabel.setFont(new Font("Dialog", Font.BOLD, 16));

        JLabel stepLabel = new JLabel("Шаг 1 из 3: Выбор приоритетов");
        stepLabel.setFont(new Font("Dialog", Font.PLAIN, 12));
        stepLabel.setForeground(Color.GRAY);
        stepLabel.setName("stepLabel");

        header.add(titleLabel, BorderLayout.NORTH);
        header.add(stepLabel, BorderLayout.SOUTH);

        return header;
    }

    private JPanel createNavigationPanel() {
        JPanel navPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        navPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        backButton = new JButton("← Назад");
        nextButton = new JButton("Далее →");
        JButton cancelButton = new JButton("Отмена");

        backButton.addActionListener(e -> goBack());
        nextButton.addActionListener(e -> goNext());
        cancelButton.addActionListener(e -> {
            selectionData.setConfirmed(false);
            dispose();
        });

        navPanel.add(backButton);
        navPanel.add(nextButton);
        navPanel.add(cancelButton);

        return navPanel;
    }

    private void goBack() {
        if (currentStep > 0) {
            currentStep--;
            stepsLayout.show(stepsPanel, "step" + currentStep);
            updateNavigationButtons();
            updateStepLabel();
        }
    }

    private void goNext() {
        if (!validateCurrentStep()) {
            return;
        }

        saveCurrentStepData();

        if (currentStep < 2) {
            currentStep++;
            stepsLayout.show(stepsPanel, "step" + currentStep);
            updateNavigationButtons();
            updateStepLabel();
        } else {
            selectionData.setConfirmed(true);
            dispose();
        }
    }

    private boolean validateCurrentStep() {
        switch (currentStep) {
            case 0:
                return priorityPanel.validateStep();
            case 1:
                return testTypePanel.validateStep();
            case 2:
                return sectionPanel.validateStep();
            default:
                return false;
        }
    }

    private void saveCurrentStepData() {
        switch (currentStep) {
            case 0:
                selectionData.setSelectedPriorities(priorityPanel.getSelectedPriorities());
                break;
            case 1:
                selectionData.setSelectedTestTypes(testTypePanel.getSelectedTestTypes());
                break;
            case 2:
                selectionData.setSelectedSectionIds(sectionPanel.getSelectedSectionIds());
                selectionData.setReleasesCountPerYear(
                        Integer.parseInt(sectionPanel.getLimitField().getText()));
                selectionData.setParentCountLimit(
                        Integer.parseInt(sectionPanel.getReleaseFrequencyField().getText()));
                break;
        }
    }

    private void updateNavigationButtons() {
        backButton.setEnabled(currentStep > 0);
        nextButton.setText(currentStep == 2 ? "Создать" : "Далее →");
    }

    private void updateStepLabel() {
        JPanel headerPanel = (JPanel) getContentPane().getComponent(0);
        JLabel stepLabel = (JLabel) headerPanel.getComponent(1);

        String[] titles = {"Шаг 1 из 3: Выбор приоритетов", "Шаг 2 из 3: Выбор типов тестов", "Шаг 3 из 3: Выбор секций"
        };
        stepLabel.setText(titles[currentStep]);
    }

    public UserSelectionData showWizard() {
        setVisible(true);
        return selectionData;
    }
}
