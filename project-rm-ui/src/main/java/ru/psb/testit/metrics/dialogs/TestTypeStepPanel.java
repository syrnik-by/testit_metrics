package ru.psb.testit.metrics.dialogs;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import ru.psb.testit.metrics.enums.TestType;

public class TestTypeStepPanel extends JPanel {
    private final JCheckBox regressBox = new JCheckBox(TestType.REGRESS.getName(), true);
    private final JCheckBox functionalBox = new JCheckBox(TestType.FUNCTIONAL.getName(), false);
    private final JCheckBox integrationBox = new JCheckBox(TestType.INTEGRATION.getName(), false);
    private final JCheckBox smokeBox = new JCheckBox(TestType.SMOKE.getName(), false);

    public TestTypeStepPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel messagePanel = new JPanel(new BorderLayout());
        JLabel iconLabel = new JLabel(UIManager.getIcon("OptionPane.questionIcon"));
        JLabel messageLabel = new JLabel("<html><b>Выберите типы тестов:</b></html>");
        messageLabel.setFont(messageLabel.getFont().deriveFont(12f));

        messagePanel.add(iconLabel, BorderLayout.WEST);
        messagePanel.add(messageLabel, BorderLayout.CENTER);

        JPanel typesPanel = new JPanel(new GridLayout(4, 1, 10, 10));
        typesPanel.setBorder(BorderFactory.createEmptyBorder(20, 40, 20, 40));

        typesPanel.add(regressBox);
        typesPanel.add(functionalBox);
        typesPanel.add(integrationBox);
        typesPanel.add(smokeBox);

        add(messagePanel, BorderLayout.NORTH);
        add(typesPanel, BorderLayout.CENTER);
    }

    public boolean validateStep() {
        if (isAnySelected()) {
            return true;
        }
        JOptionPane.showMessageDialog(
                this, "Пожалуйста, выберите хотя бы один тип тестов", "Внимание", JOptionPane.WARNING_MESSAGE);
        return false;
    }

    private boolean isAnySelected() {
        return regressBox.isSelected()
                || functionalBox.isSelected()
                || integrationBox.isSelected()
                || smokeBox.isSelected();
    }

    public List<TestType> getSelectedTestTypes() {
        List<TestType> selected = new ArrayList<>();
        if (regressBox.isSelected()) selected.add(TestType.REGRESS);
        if (functionalBox.isSelected()) selected.add(TestType.FUNCTIONAL);
        if (integrationBox.isSelected()) selected.add(TestType.INTEGRATION);
        if (smokeBox.isSelected()) selected.add(TestType.SMOKE);
        return selected;
    }
}
