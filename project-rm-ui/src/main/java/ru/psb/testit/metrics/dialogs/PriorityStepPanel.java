package ru.psb.testit.metrics.dialogs;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

public class PriorityStepPanel extends JPanel {

    private final JCheckBox veryLowBox = new JCheckBox("Самый низкий", false);
    private final JCheckBox lowBox = new JCheckBox("Низкий", false);
    private final JCheckBox avgBox = new JCheckBox("Средний", false);
    private final JCheckBox highBox = new JCheckBox("Высокий", false);
    private final JCheckBox veryHighBox = new JCheckBox("Самый высокий", false);

    public PriorityStepPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel messagePanel = new JPanel(new BorderLayout());
        JLabel iconLabel = new JLabel(UIManager.getIcon("OptionPane.questionIcon"));
        JLabel messageLabel = new JLabel("<html><b>Выберите приоритеты:</b></html>");
        messageLabel.setFont(messageLabel.getFont().deriveFont(12f));

        messagePanel.add(iconLabel, BorderLayout.WEST);
        messagePanel.add(messageLabel, BorderLayout.CENTER);

        JPanel prioritiesPanel = new JPanel(new GridLayout(5, 1, 10, 10));
        prioritiesPanel.setBorder(BorderFactory.createEmptyBorder(20, 40, 20, 40));

        prioritiesPanel.add(veryLowBox);
        prioritiesPanel.add(lowBox);
        prioritiesPanel.add(avgBox);
        prioritiesPanel.add(highBox);
        prioritiesPanel.add(veryHighBox);

        add(messagePanel, BorderLayout.NORTH);
        add(prioritiesPanel, BorderLayout.CENTER);
    }

    public boolean validateStep() {
        if (isAnySelected()) {
            return true;
        }
        JOptionPane.showMessageDialog(
                this, "Пожалуйста, выберите хотя бы один приоритет", "Внимание", JOptionPane.WARNING_MESSAGE);
        return false;
    }

    private boolean isAnySelected() {
        return veryLowBox.isSelected()
                || lowBox.isSelected()
                || avgBox.isSelected()
                || highBox.isSelected()
                || veryHighBox.isSelected();
    }

    public List<String> getSelectedPriorities() {
        List<String> selected = new ArrayList<>();
        if (veryLowBox.isSelected()) selected.add(veryLowBox.getText());
        if (lowBox.isSelected()) selected.add(lowBox.getText());
        if (avgBox.isSelected()) selected.add(avgBox.getText());
        if (highBox.isSelected()) selected.add(highBox.getText());
        if (veryHighBox.isSelected()) selected.add(veryHighBox.getText());
        return selected;
    }
}
