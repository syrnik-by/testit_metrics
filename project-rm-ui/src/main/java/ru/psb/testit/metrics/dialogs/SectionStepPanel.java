package ru.psb.testit.metrics.dialogs;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeCellRenderer;
import javax.swing.tree.TreePath;
import lombok.Data;
import ru.psb.testit.metrics.models.SectionWithInfo;

@Data
public class SectionStepPanel extends JPanel {
    private final JTree sectionTree;
    private final DefaultTreeModel treeModel;
    private List<UUID> selectedSectionIds = new ArrayList<>();
    private final JTextField releaseFrequencyField = new JTextField("12");
    private final JTextField limitField = new JTextField("2");

    public SectionStepPanel(List<SectionWithInfo> allSections) {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        treeModel = new DefaultTreeModel(buildTree(allSections));
        sectionTree = new JTree(treeModel);
        sectionTree.setRootVisible(true);
        sectionTree.setShowsRootHandles(true);

        sectionTree.setCellRenderer(new CheckBoxTreeCellRenderer());
        sectionTree.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                int row = sectionTree.getRowForLocation(e.getX(), e.getY());
                if (row != -1) {
                    TreePath path = sectionTree.getPathForRow(row);
                    if (path != null) {
                        DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
                        if (node.getUserObject() instanceof SectionNode) {
                            SectionNode sectionNode = (SectionNode) node.getUserObject();
                            sectionNode.setSelected(!sectionNode.isSelected());
                            updateChildNodes(node, sectionNode.isSelected());
                            updateParentNodes(node);
                            treeModel.nodeChanged(node);
                            sectionTree.repaint();
                        }
                    }
                }
            }
        });

        JScrollPane scrollPane = new JScrollPane(sectionTree);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Секции проекта"));

        JPanel buttonPanel = getButtonPanel((DefaultMutableTreeNode) treeModel.getRoot());

        add(buttonPanel, BorderLayout.NORTH);

        add(scrollPane, BorderLayout.CENTER);
    }

    private JPanel getButtonPanel(DefaultMutableTreeNode root) {
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton selectAll = new JButton("Выбрать все");
        JButton deselectAll = new JButton("Снять все");

        selectAll.addActionListener(e -> {
            setAllNodesSelected(root, true);
            sectionTree.repaint();
        });

        deselectAll.addActionListener(e -> {
            setAllNodesSelected(root, false);
            sectionTree.repaint();
        });

        buttonPanel.add(selectAll);
        buttonPanel.add(deselectAll);

        limitField.setPreferredSize(new Dimension(25, 20));
        releaseFrequencyField.setPreferredSize(new Dimension(25, 20));

        buttonPanel.add(new Label("Релизов за год"));
        buttonPanel.add(releaseFrequencyField);
        buttonPanel.add(new Label("Порог по вложенности секций"));
        buttonPanel.add(limitField);

        return buttonPanel;
    }

    private DefaultMutableTreeNode buildTree(List<SectionWithInfo> allSections) {
        Map<UUID, List<SectionWithInfo>> sectionsByParent = allSections.stream()
                .filter(s -> s.getParentId() != null)
                .collect(Collectors.groupingBy(SectionWithInfo::getParentId));

        List<SectionWithInfo> rootSections =
                allSections.stream().filter(s -> s.getParentId() == null).collect(Collectors.toList());

        DefaultMutableTreeNode parent = new DefaultMutableTreeNode(new SectionNode(rootSections.get(0)));

        for (SectionWithInfo section : rootSections) {
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(new SectionNode(section));

            if (rootSections.get(0) == section) {
                buildTreeRecursive(parent, sectionsByParent, section.getId());
            } else {
                parent.add(node);
                buildTreeRecursive(node, sectionsByParent, section.getId());
            }
        }

        return parent;
    }

    private void buildTreeRecursive(
            DefaultMutableTreeNode parent, Map<UUID, List<SectionWithInfo>> sectionsByParent, UUID parentId) {
        List<SectionWithInfo> children = sectionsByParent.getOrDefault(parentId, new ArrayList<>());
        for (SectionWithInfo child : children) {
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(new SectionNode(child));
            parent.add(node);
            buildTreeRecursive(node, sectionsByParent, child.getId());
        }
    }

    private void updateChildNodes(DefaultMutableTreeNode node, boolean selected) {
        for (int i = 0; i < node.getChildCount(); i++) {
            DefaultMutableTreeNode child = (DefaultMutableTreeNode) node.getChildAt(i);
            SectionNode sectionNode = (SectionNode) child.getUserObject();
            sectionNode.setSelected(selected);
            treeModel.nodeChanged(child);
            updateChildNodes(child, selected);
        }
    }

    private void updateParentNodes(DefaultMutableTreeNode node) {
        DefaultMutableTreeNode parent = (DefaultMutableTreeNode) node.getParent();
        if (parent != null && parent.getUserObject() instanceof SectionNode) {
            boolean allSelected = true;
            boolean anySelected = false;

            for (int i = 0; i < parent.getChildCount(); i++) {
                DefaultMutableTreeNode child = (DefaultMutableTreeNode) parent.getChildAt(i);
                SectionNode childNode = (SectionNode) child.getUserObject();
                if (!childNode.isSelected()) {
                    allSelected = false;
                }
                if (childNode.isSelected()) {
                    anySelected = true;
                }
            }

            SectionNode parentNode = (SectionNode) parent.getUserObject();
            if (allSelected) {
                parentNode.setSelected(true);
            } else if (!anySelected) {
                parentNode.setSelected(false);
            } else {
                parentNode.setSelected(false);
            }

            treeModel.nodeChanged(parent);
            updateParentNodes(parent);
        }
    }

    private void setAllNodesSelected(DefaultMutableTreeNode node, boolean selected) {
        if (node.getUserObject() instanceof SectionNode) {
            SectionNode sectionNode = (SectionNode) node.getUserObject();
            sectionNode.setSelected(selected);
            treeModel.nodeChanged(node);
        }

        for (int i = 0; i < node.getChildCount(); i++) {
            setAllNodesSelected((DefaultMutableTreeNode) node.getChildAt(i), selected);
        }
    }

    public boolean validateStep() {
        updateSelectedSectionIds((DefaultMutableTreeNode) treeModel.getRoot());
        if (!selectedSectionIds.isEmpty()) {
            return true;
        }
        JOptionPane.showMessageDialog(
                this, "Пожалуйста, выберите хотя бы одну секцию", "Внимание", JOptionPane.WARNING_MESSAGE);
        return false;
    }

    private void updateSelectedSectionIds(DefaultMutableTreeNode node) {
        if (node.getUserObject() instanceof SectionNode) {
            SectionNode sectionNode = (SectionNode) node.getUserObject();
            if (sectionNode.isSelected()) {
                selectedSectionIds.add(sectionNode.getSection().getId());
            }
        }

        for (int i = 0; i < node.getChildCount(); i++) {
            updateSelectedSectionIds((DefaultMutableTreeNode) node.getChildAt(i));
        }
    }

    @Data
    private static class SectionNode {
        private final SectionWithInfo section;
        private boolean selected;

        public SectionNode(SectionWithInfo section) {
            this.section = section;
            this.selected = false;
        }

        @Override
        public String toString() {
            return section.getName();
        }
    }

    private static class CheckBoxTreeCellRenderer extends JCheckBox implements TreeCellRenderer {
        public CheckBoxTreeCellRenderer() {
            setOpaque(false);
        }

        @Override
        public Component getTreeCellRendererComponent(
                JTree tree, Object value, boolean selected, boolean expanded, boolean leaf, int row, boolean hasFocus) {

            if (value instanceof DefaultMutableTreeNode) {
                DefaultMutableTreeNode node = (DefaultMutableTreeNode) value;
                if (node.getUserObject() instanceof SectionNode) {
                    SectionNode sectionNode = (SectionNode) node.getUserObject();
                    setText(sectionNode.toString());
                    setSelected(sectionNode.isSelected());
                } else {
                    setText(node.toString());
                    setSelected(false);
                }
            } else {
                setText(value.toString());
                setSelected(false);
            }

            setFont(tree.getFont());
            setBackground(selected ? UIManager.getColor("Tree.selectionBackground") : tree.getBackground());
            setForeground(selected ? UIManager.getColor("Tree.selectionBackground") : tree.getForeground());

            return this;
        }
    }
}
