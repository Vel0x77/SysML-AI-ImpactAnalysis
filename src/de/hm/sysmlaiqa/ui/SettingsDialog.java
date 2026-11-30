package de.hm.sysmlaiqa.ui;

import de.hm.sysmlaiqa.api.EvaluationLog;
import de.hm.sysmlaiqa.api.OllamaExplanationService;
import de.hm.sysmlaiqa.api.OpenRouterExplanationService;
import de.hm.sysmlaiqa.core.SysmlAiQaPlugin;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * "Settings…": Zugang zu den LLM-Anbietern und Ablage der Protokolle.
 * - Gemini-API-Schlüssel, maskiert (SYS-REQ_US_16_02)
 * - OpenRouter-API-Schlüssel, maskiert, mit Test des Schlüssels
 * - Ollama: Adresse und Kontextfenster (num_ctx), schnell änderbar, mit Verbindungstest (SYS-REQ_US_06_02)
 * - Zeitlimit einer Anfrage (SYS-REQ_US_15_01, Standard 120 s)
 * - Ordner für Protokolle (SYS-REQ_US_13_02)
 * Alles wird in den Java Preferences gespeichert und beim nächsten Start wiederhergestellt (SYS-REQ_US_16_01).
 * Modell, Temperatur, Thinking und Grounding stehen im Hauptfenster.
 */
public class SettingsDialog extends JDialog {

    private final Preferences prefs = Preferences.userNodeForPackage(SysmlAiQaPlugin.class);
    private final Runnable onSave;
    private JPasswordField apiKeyField;
    private JPasswordField openRouterKeyField;
    private JTextField ollamaUrlField;
    private JSpinner numCtxSpinner;
    private JSpinner timeoutSpinner;
    private JTextField logDirField;

    public SettingsDialog() {
        this(null);
    }

    /** @param onSave wird nach dem Speichern ausgeführt (z. B. Modellliste und Limits neu laden), darf null sein */
    public SettingsDialog(Runnable onSave) {
        super(ExplanationDialog.catiaMainFrame(), Dialog.ModalityType.MODELESS); // über CATIA, nicht über anderen Programmen
        this.onSave = onSave;
        setTitle(SysmlAiQaPlugin.DISPLAY_NAME + " – Settings");
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));
        buildUI();
        loadSettings();
        pack();
        setSize(Math.max(620, getWidth()), getHeight());
        setLocationRelativeTo(null);
    }

    private void buildUI() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(12, 15, 5, 15));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 5, 4, 5);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;
        int row = 0;

        row = section(form, c, row, "Google Gemini");
        apiKeyField = new JPasswordField();
        apiKeyField.setToolTipText("Your personal Google Gemini API key (saved locally on this computer, never written to logs).");
        JCheckBox show = new JCheckBox("Show");
        show.addActionListener(e -> apiKeyField.setEchoChar(show.isSelected() ? (char) 0 : '•'));
        row = addRow(form, c, row, "API key:", apiKeyField, show);

        row = section(form, c, row, "OpenRouter (e.g. NVIDIA Nemotron 3 Ultra, free)");
        openRouterKeyField = new JPasswordField();
        openRouterKeyField.setToolTipText("Your OpenRouter API key from openrouter.ai/keys (saved locally on this computer, never written to logs).");
        JPanel orButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        JCheckBox showOr = new JCheckBox("Show");
        showOr.addActionListener(e -> openRouterKeyField.setEchoChar(showOr.isSelected() ? (char) 0 : '•'));
        JButton testOr = new JButton("Test");
        testOr.setToolTipText("Checks the entered key with OpenRouter.");
        testOr.addActionListener(e -> testOpenRouter(testOr));
        orButtons.add(showOr);
        orButtons.add(testOr);
        row = addRow(form, c, row, "API key:", openRouterKeyField, orButtons);

        row = section(form, c, row, "Ollama (local LLM)");
        ollamaUrlField = new JTextField();
        ollamaUrlField.setToolTipText("Address of the Ollama server, default " + OllamaExplanationService.DEFAULT_URL);
        JButton test = new JButton("Test");
        test.setToolTipText("Connects to Ollama and lists the installed models.");
        test.addActionListener(e -> testOllama(test));
        row = addRow(form, c, row, "Address:", ollamaUrlField, test);
        numCtxSpinner = new JSpinner(new SpinnerNumberModel(OllamaExplanationService.DEFAULT_NUM_CTX, 2048, 1048576, 1024));
        numCtxSpinner.setToolTipText("<html>Context window (num_ctx) sent with every request – the input limit for Ollama.<br>"
                + "The model data must fit into it, otherwise Ollama cuts it off. Larger values need more memory.</html>");
        row = addRow(form, c, row, "Context window (tokens):", numCtxSpinner, null);

        row = section(form, c, row, "Requests and logs");
        timeoutSpinner = new JSpinner(new SpinnerNumberModel(120, 10, 3600, 10));
        timeoutSpinner.setToolTipText("A request that takes longer is stopped with a timeout message (all providers).");
        row = addRow(form, c, row, "Timeout (s):", timeoutSpinner, null);
        logDirField = new JTextField();
        logDirField.setToolTipText("<html>Folder for the logs (json/ per request, answers_log.csv/.xlsx, test runs, archive).<br>"
                + "Empty = default: " + EvaluationLog.getDefaultBaseDir().getAbsolutePath() + "</html>");
        JButton browse = new JButton("Browse…");
        browse.addActionListener(e -> chooseLogDir());
        row = addRow(form, c, row, "Log folder:", logDirField, browse);
        JLabel hint = new JLabel("<html>Model, temperature, thinking and grounding are set in the main window.<br>"
                + "Empty log folder = default (" + EvaluationLog.getDefaultBaseDir().getAbsolutePath() + ").</html>");
        hint.setForeground(Color.GRAY);
        c.gridx = 0; c.gridy = row; c.gridwidth = 3;
        form.add(hint, c);
        add(form, BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton saveBtn = new JButton("Save");
        JButton cancelBtn = new JButton("Cancel");
        saveBtn.addActionListener(e -> saveSettings());
        cancelBtn.addActionListener(e -> dispose());
        buttonPanel.add(cancelBtn);
        buttonPanel.add(saveBtn);
        add(buttonPanel, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(saveBtn);
    }

    private static int section(JPanel p, GridBagConstraints c, int row, String title) {
        JLabel l = new JLabel(title);
        l.setFont(l.getFont().deriveFont(Font.BOLD));
        c.gridx = 0; c.gridy = row; c.gridwidth = 3; c.weightx = 1;
        p.add(l, c);
        c.gridwidth = 1;
        return row + 1;
    }

    private static int addRow(JPanel p, GridBagConstraints c, int row, String label, JComponent field, JComponent extra) {
        c.gridy = row;
        c.gridx = 0; c.weightx = 0; p.add(new JLabel(label), c);
        c.gridx = 1; c.weightx = 1; p.add(field, c);
        if (extra != null) {
            c.gridx = 2; c.weightx = 0; p.add(extra, c);
        }
        return row + 1;
    }

    private void chooseLogDir() {
        String cur = logDirField.getText().trim();
        JFileChooser ch = new JFileChooser(cur.isEmpty() ? EvaluationLog.getDefaultBaseDir() : new File(cur));
        ch.setDialogTitle("Choose the folder for the logs");
        ch.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (ch.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) logDirField.setText(ch.getSelectedFile().getAbsolutePath());
    }

    /** Verbindungstest mit der eingetragenen (noch nicht gespeicherten) Adresse. */
    private void testOllama(JButton btn) {
        String old = prefs.get(SysmlAiQaPlugin.OLLAMA_URL_PREF, OllamaExplanationService.DEFAULT_URL);
        prefs.put(SysmlAiQaPlugin.OLLAMA_URL_PREF, ollamaUrlField.getText().trim());
        btn.setEnabled(false);
        StringBuilder err = new StringBuilder();
        OllamaExplanationService svc = new OllamaExplanationService();
        svc.setStatusListener(m -> { if (m != null && !m.isEmpty()) err.append(m); });
        new SwingWorker<List<String>, Void>() {
            @Override
            protected List<String> doInBackground() {
                return svc.listAvailableModels();
            }

            @Override
            protected void done() {
                prefs.put(SysmlAiQaPlugin.OLLAMA_URL_PREF, old);
                btn.setEnabled(true);
                try {
                    List<String> models = get();
                    if (!models.isEmpty()) {
                        JOptionPane.showMessageDialog(SettingsDialog.this, "Connected. Installed models:\n" + String.join("\n", models),
                                getTitle(), JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(SettingsDialog.this, err.length() > 0 ? err.toString()
                                : "Connected, but no models are installed. Install one with \"ollama pull <model>\".",
                                getTitle(), err.length() > 0 ? JOptionPane.ERROR_MESSAGE : JOptionPane.WARNING_MESSAGE);
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(SettingsDialog.this, ex.getMessage(), getTitle(), JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    /** Prüft den eingetragenen (noch nicht gespeicherten) OpenRouter-Schlüssel. */
    private void testOpenRouter(JButton btn) {
        String key = new String(openRouterKeyField.getPassword()).trim();
        if (key.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter the OpenRouter API key first (openrouter.ai → Keys).", getTitle(),
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        btn.setEnabled(false);
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return OpenRouterExplanationService.testKey(key);
            }

            @Override
            protected void done() {
                btn.setEnabled(true);
                try {
                    JOptionPane.showMessageDialog(SettingsDialog.this, get(), getTitle(), JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(SettingsDialog.this, EvaluationLog.redact(String.valueOf(c.getMessage())),
                            getTitle(), JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void loadSettings() {
        apiKeyField.setText(prefs.get(SysmlAiQaPlugin.API_KEY_PREF, ""));
        openRouterKeyField.setText(prefs.get(SysmlAiQaPlugin.OPENROUTER_API_KEY_PREF, ""));
        ollamaUrlField.setText(prefs.get(SysmlAiQaPlugin.OLLAMA_URL_PREF, OllamaExplanationService.DEFAULT_URL));
        numCtxSpinner.setValue(Math.max(2048, Math.min(1048576, prefs.getInt(SysmlAiQaPlugin.OLLAMA_CTX_PREF, OllamaExplanationService.DEFAULT_NUM_CTX))));
        timeoutSpinner.setValue(Math.max(10, Math.min(3600, prefs.getInt(SysmlAiQaPlugin.TIMEOUT_PREF, 120))));
        logDirField.setText(prefs.get(SysmlAiQaPlugin.LOG_DIR_PREF, ""));
    }

    private void saveSettings() {
        String dir = logDirField.getText().trim();
        if (!dir.isEmpty()) {
            File d = new File(dir);
            if (!d.isDirectory() && !d.mkdirs()) {
                JOptionPane.showMessageDialog(this, "The log folder does not exist and could not be created:\n" + dir,
                        getTitle(), JOptionPane.ERROR_MESSAGE);
                return;
            }
        }
        String url = ollamaUrlField.getText().trim();
        if (!url.isEmpty() && !url.matches("(?i)https?://.+")) {
            JOptionPane.showMessageDialog(this, "The Ollama address must start with http:// or https://, e.g. "
                    + OllamaExplanationService.DEFAULT_URL, getTitle(), JOptionPane.ERROR_MESSAGE);
            return;
        }
        prefs.put(SysmlAiQaPlugin.API_KEY_PREF, new String(apiKeyField.getPassword()).trim());
        prefs.put(SysmlAiQaPlugin.OPENROUTER_API_KEY_PREF, new String(openRouterKeyField.getPassword()).trim());
        prefs.put(SysmlAiQaPlugin.OLLAMA_URL_PREF, url.isEmpty() ? OllamaExplanationService.DEFAULT_URL : url);
        prefs.putInt(SysmlAiQaPlugin.OLLAMA_CTX_PREF, ((Number) numCtxSpinner.getValue()).intValue());
        prefs.putInt(SysmlAiQaPlugin.TIMEOUT_PREF, ((Number) timeoutSpinner.getValue()).intValue());
        prefs.put(SysmlAiQaPlugin.LOG_DIR_PREF, dir);
        try { prefs.flush(); } catch (Exception ignored) { }
        if (onSave != null) onSave.run();
        dispose();
    }
}
