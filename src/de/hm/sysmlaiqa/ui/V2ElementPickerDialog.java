package de.hm.sysmlaiqa.ui;

import de.hm.sysmlaiqa.data_extraction.SysmlV2Extractor;

import javax.swing.*;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Auswahl von Paketen oder Elementen eines SysML-v2-Modells für den Export – Gegenstück zu ElementPickerDialog (v1).
 * Zeigt den Besitzbaum ab der Modellwurzel (nur benannte Elemente); Mehrfachauswahl mit Strg/Umschalt.
 */
public class V2ElementPickerDialog extends JDialog {

    private final JTree tree;
    private List<Object> result;

    private V2ElementPickerDialog(Window owner, Object rootEl, Collection<Object> preselected) {
        super(owner, "Choose packages or elements to send (SysML v2)", ModalityType.APPLICATION_MODAL);
        setSize(520, 620);
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout(6, 6));

        DefaultMutableTreeNode root = new DefaultMutableTreeNode(rootEl);
        addChildren(root);
        DefaultTreeModel model = new DefaultTreeModel(root);
        tree = new JTree(model);
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.DISCONTIGUOUS_TREE_SELECTION);
        tree.setCellRenderer(new DefaultTreeCellRenderer() {
            @Override
            public Component getTreeCellRendererComponent(JTree t, Object value, boolean sel, boolean exp, boolean leaf, int row, boolean focus) {
                super.getTreeCellRendererComponent(t, value, sel, exp, leaf, row, focus);
                Object u = ((DefaultMutableTreeNode) value).getUserObject();
                if (u != null) setText(label(u));
                return this;
            }
        });
        // Kinder erst beim Aufklappen laden (große Modelle)
        tree.addTreeWillExpandListener(new TreeWillExpandListener() {
            @Override
            public void treeWillExpand(TreeExpansionEvent e) {
                DefaultMutableTreeNode n = (DefaultMutableTreeNode) e.getPath().getLastPathComponent();
                for (int i = 0; i < n.getChildCount(); i++) {
                    DefaultMutableTreeNode c = (DefaultMutableTreeNode) n.getChildAt(i);
                    if (c.getChildCount() == 0) addChildren(c);
                }
                model.nodeStructureChanged(n);
            }

            @Override
            public void treeWillCollapse(TreeExpansionEvent e) { }
        });
        for (int i = 0; i < root.getChildCount(); i++) addChildren((DefaultMutableTreeNode) root.getChildAt(i));
        model.reload();
        preselect(root, preselected);

        JLabel hint = new JLabel("<html>Select one or more packages or elements (Ctrl+click for several).<br>"
                + "Each one is sent with everything it contains, inside its owning packages.</html>");
        hint.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        add(hint, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(tree);
        sp.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10), sp.getBorder()));
        add(sp, BorderLayout.CENTER);

        JButton ok = new JButton("Use selection");
        ok.addActionListener(e -> {
            List<Object> sel = selected();
            if (sel.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Select at least one package or element.", getTitle(), JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            result = sel;
            dispose();
        });
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(ok);
        buttons.add(cancel);
        add(buttons, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(ok);
    }

    /**
     * Öffnet die Auswahl.
     * @param root Wurzel des SysML-v2-Modells (SysmlV2Extractor.modelRoot)
     * @return gewählte Elemente oder null bei Abbruch
     */
    public static List<Object> choose(Window owner, Object root, Collection<Object> preselected) {
        V2ElementPickerDialog d = new V2ElementPickerDialog(owner, root, preselected);
        d.setVisible(true);
        return d.result;
    }

    private static void addChildren(DefaultMutableTreeNode node) {
        Object u = node.getUserObject();
        if (u == null) return;
        List<Object> sorted;
        try {
            sorted = SysmlV2Extractor.ownedNamed(u);
        } catch (Throwable t) {
            return;
        }
        sorted.sort((a, b) -> {
            int pa = SysmlV2Extractor.isPackage(a) ? 0 : 1, pb = SysmlV2Extractor.isPackage(b) ? 0 : 1;
            return pa != pb ? pa - pb : label(a).compareToIgnoreCase(label(b));
        });
        for (Object c : sorted) node.add(new DefaultMutableTreeNode(c));
    }

    static String label(Object e) {
        String n = SysmlV2Extractor.name(e);
        return (n.isEmpty() ? "(unnamed)" : n) + "  [" + SysmlV2Extractor.type(e) + "]";
    }

    private List<Object> selected() {
        List<Object> l = new ArrayList<>();
        TreePath[] paths = tree.getSelectionPaths();
        if (paths == null) return l;
        for (TreePath p : paths) {
            Object u = ((DefaultMutableTreeNode) p.getLastPathComponent()).getUserObject();
            if (u != null) l.add(u);
        }
        return l;
    }

    private void preselect(DefaultMutableTreeNode root, Collection<Object> pre) {
        if (pre == null || pre.isEmpty()) return;
        Set<Object> want = Collections.newSetFromMap(new IdentityHashMap<>());
        want.addAll(pre);
        List<TreePath> paths = new ArrayList<>();
        for (Object e : want) {
            List<Object> chain = new ArrayList<>();
            for (Object o = e; o != null && o != root.getUserObject(); o = SysmlV2Extractor.owner(o)) chain.add(0, o);
            DefaultMutableTreeNode cur = root;
            boolean ok = true;
            for (Object step : chain) {
                if (cur.getChildCount() == 0) addChildren(cur);
                DefaultMutableTreeNode next = null;
                for (int i = 0; i < cur.getChildCount(); i++) {
                    DefaultMutableTreeNode c = (DefaultMutableTreeNode) cur.getChildAt(i);
                    if (c.getUserObject() == step) { next = c; break; }
                }
                if (next == null) { ok = false; break; }
                cur = next;
            }
            if (ok && cur != root) paths.add(new TreePath(cur.getPath()));
        }
        ((DefaultTreeModel) tree.getModel()).reload();
        for (TreePath p : paths) tree.expandPath(p.getParentPath());
        tree.setSelectionPaths(paths.toArray(new TreePath[0]));
        if (!paths.isEmpty()) tree.scrollPathToVisible(paths.get(0));
    }
}
