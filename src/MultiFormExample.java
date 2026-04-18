import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

/**
 * Multi-form Swing app with top toolbar navigation.
 * Forms: Users CRUD | Custom SQL Runner
 *
 * Navigation pattern: CardLayout — each form is a "card" in a shared
 * container. Toolbar buttons call cardLayout.show(...) to flip between them.
 *
 * Dependencies (H2 in-memory DB for demo — swap for your real DB):
 *   Maven:  <dependency><groupId>com.h2database</groupId>
 *               <artifactId>h2</artifactId><version>2.2.224</version></dependency>
 *   Gradle: implementation 'com.h2database:h2:2.2.224'
 */
public class MultiFormApp extends JFrame {

    // ── DB config ──────────────────────────────────────────────────────────────
    private static final String DB_URL  = "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1";
    private static final String DB_USER = "sa";
    private static final String DB_PASS = "";

    // ── Card names — used to identify each form in the CardLayout ──────────────
    private static final String CARD_USERS = "USERS";
    private static final String CARD_SQL   = "SQL";

    // ── CardLayout + its container ─────────────────────────────────────────────
    private final CardLayout cardLayout   = new CardLayout();
    private final JPanel     cardPanel    = new JPanel(cardLayout);

    // ── Toolbar nav buttons ────────────────────────────────────────────────────
    private final JButton navUsersBtn = new JButton("👤  Users");
    private final JButton navSqlBtn   = new JButton("⌨  SQL Runner");

    // ── Status bar (shared across all forms) ───────────────────────────────────
    private final JLabel statusLabel = new JLabel("Ready");

    // ══════════════════════════════════════════════════════════════════════════
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MultiFormApp().setVisible(true));
    }

    public MultiFormApp() {
        super("Multi-Form CRUD App");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(800, 580);
        setLocationRelativeTo(null);

        initDatabase();
        buildUI();
        wireNavListeners();   // ← toolbar navigation listeners
    }

    // ── 1. DB setup ────────────────────────────────────────────────────────────
    private void initDatabase() {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS users (
                        id    INT AUTO_INCREMENT PRIMARY KEY,
                        name  VARCHAR(100) NOT NULL,
                        email VARCHAR(150) NOT NULL
                    )""");
            stmt.execute("MERGE INTO users (id,name,email) KEY(id) VALUES (1,'Alice','alice@example.com')");
            stmt.execute("MERGE INTO users (id,name,email) KEY(id) VALUES (2,'Bob','bob@example.com')");
        } catch (SQLException ex) {
            showError("DB init failed: " + ex.getMessage());
        }
    }

    // ── 2. Top-level UI ────────────────────────────────────────────────────────
    private void buildUI() {
        // Toolbar
        JToolBar toolbar = new JToolBar();
        toolbar.setFloatable(false);
        toolbar.setBackground(new Color(45, 45, 48));
        styleNavButton(navUsersBtn, true);   // starts active
        styleNavButton(navSqlBtn,   false);
        toolbar.add(navUsersBtn);
        toolbar.addSeparator(new Dimension(4, 0));
        toolbar.add(navSqlBtn);

        // Register each form as a named card
        cardPanel.add(new UsersPanel(), CARD_USERS);
        cardPanel.add(new SqlPanel(),   CARD_SQL);

        // Status bar
        statusLabel.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.ITALIC));

        setLayout(new BorderLayout());
        add(toolbar,     BorderLayout.NORTH);
        add(cardPanel,   BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        // Show first card
        cardLayout.show(cardPanel, CARD_USERS);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 3. NAVIGATION LISTENERS  ← switches between forms
    // ══════════════════════════════════════════════════════════════════════════
    private void wireNavListeners() {

        navUsersBtn.addActionListener(e -> {
            cardLayout.show(cardPanel, CARD_USERS);   // flip to Users card
            styleNavButton(navUsersBtn, true);
            styleNavButton(navSqlBtn,   false);
            setStatus("Users form");
        });

        navSqlBtn.addActionListener(e -> {
            cardLayout.show(cardPanel, CARD_SQL);     // flip to SQL Runner card
            styleNavButton(navSqlBtn,   true);
            styleNavButton(navUsersBtn, false);
            setStatus("SQL Runner");
        });
    }

    // ── Toolbar button styling ─────────────────────────────────────────────────
    private void styleNavButton(JButton btn, boolean active) {
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setFont(btn.getFont().deriveFont(Font.BOLD, 13f));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setForeground(Color.WHITE);
        btn.setBackground(active ? new Color(0, 122, 204) : new Color(45, 45, 48));
    }

    // ── Shared helpers ─────────────────────────────────────────────────────────
    Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
    }

    void setStatus(String msg)    { statusLabel.setText(msg); }
    void showError(String msg)    { JOptionPane.showMessageDialog(this, msg, "Error",      JOptionPane.ERROR_MESSAGE); }
    void showWarning(String msg)  { JOptionPane.showMessageDialog(this, msg, "Validation", JOptionPane.WARNING_MESSAGE); }

    // ══════════════════════════════════════════════════════════════════════════
    // FORM 1 — Users CRUD
    // Each form is a JPanel subclass; it holds its own fields, table, and
    // listeners so the code stays self-contained and easy to extend.
    // ══════════════════════════════════════════════════════════════════════════
    class UsersPanel extends JPanel {

        private final JTextField idField    = new JTextField(5);
        private final JTextField nameField  = new JTextField(15);
        private final JTextField emailField = new JTextField(20);

        private final JButton insertBtn = new JButton("Insert");
        private final JButton searchBtn = new JButton("Search");
        private final JButton updateBtn = new JButton("Update");
        private final JButton deleteBtn = new JButton("Delete");
        private final JButton clearBtn  = new JButton("Clear");
        private final JButton loadBtn   = new JButton("Load All");

        private final DefaultTableModel tableModel = new DefaultTableModel(
                new String[]{"ID", "Name", "Email"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        private final JTable table = new JTable(tableModel);

        UsersPanel() {
            setLayout(new BorderLayout(0, 6));
            setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
            buildUI();
            wireListeners();
            loadAll();
        }

        private void buildUI() {
            // Form
            JPanel form = new JPanel(new GridBagLayout());
            form.setBorder(BorderFactory.createTitledBorder("User Record"));
            GridBagConstraints g = new GridBagConstraints();
            g.insets = new Insets(4, 6, 4, 6);
            g.anchor = GridBagConstraints.WEST;
            addRow(form, g, 0, "ID (for search / update / delete):", idField);
            addRow(form, g, 1, "Name:",  nameField);
            addRow(form, g, 2, "Email:", emailField);

            // Buttons
            JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 4));
            for (JButton b : new JButton[]{insertBtn, searchBtn, updateBtn, deleteBtn, clearBtn, loadBtn})
                btns.add(b);

            JPanel top = new JPanel(new BorderLayout());
            top.add(form, BorderLayout.CENTER);
            top.add(btns, BorderLayout.SOUTH);

            // Table
            table.setRowHeight(24);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            JScrollPane scroll = new JScrollPane(table);
            scroll.setBorder(BorderFactory.createTitledBorder("Results"));

            add(top,    BorderLayout.NORTH);
            add(scroll, BorderLayout.CENTER);
        }

        // ── CRUD listeners ─────────────────────────────────────────────────────
        private void wireListeners() {

            // INSERT
            insertBtn.addActionListener(e -> {
                String name  = nameField.getText().trim();
                String email = emailField.getText().trim();
                if (name.isEmpty() || email.isEmpty()) {
                    showWarning("Name and Email are required.");
                    return;
                }
                try (Connection conn = getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                             "INSERT INTO users (name, email) VALUES (?, ?)")) {
                    ps.setString(1, name);
                    ps.setString(2, email);
                    ps.executeUpdate();
                    setStatus("User inserted.");
                    clearFields();
                    loadAll();
                } catch (SQLException ex) { showError(ex.getMessage()); }
            });

            // SEARCH
            searchBtn.addActionListener(e -> {
                String idText = idField.getText().trim();
                if (idText.isEmpty()) { loadAll(); return; }
                if (!validId(idText))  return;
                try (Connection conn = getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                             "SELECT id, name, email FROM users WHERE id = ?")) {
                    ps.setInt(1, Integer.parseInt(idText));
                    ResultSet rs = ps.executeQuery();
                    tableModel.setRowCount(0);
                    int n = 0;
                    while (rs.next()) {
                        tableModel.addRow(new Object[]{rs.getInt("id"), rs.getString("name"), rs.getString("email")});
                        n++;
                    }
                    setStatus(n > 0 ? "Found " + n + " record(s)." : "No record for ID " + idText);
                } catch (SQLException ex) { showError(ex.getMessage()); }
            });

            // UPDATE
            updateBtn.addActionListener(e -> {
                String idText = idField.getText().trim();
                String name   = nameField.getText().trim();
                String email  = emailField.getText().trim();
                if (idText.isEmpty())              { showWarning("Enter an ID to update."); return; }
                if (!validId(idText))               return;
                if (name.isEmpty() || email.isEmpty()) { showWarning("Name and Email required."); return; }
                if (confirm("Update record ID " + idText + "?") != JOptionPane.YES_OPTION) return;
                try (Connection conn = getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                             "UPDATE users SET name=?, email=? WHERE id=?")) {
                    ps.setString(1, name);
                    ps.setString(2, email);
                    ps.setInt(3, Integer.parseInt(idText));
                    int rows = ps.executeUpdate();
                    setStatus(rows > 0 ? "Updated ID " + idText : "No record found.");
                    if (rows > 0) { clearFields(); loadAll(); }
                } catch (SQLException ex) { showError(ex.getMessage()); }
            });

            // DELETE
            deleteBtn.addActionListener(e -> {
                String idText = idField.getText().trim();
                if (idText.isEmpty())  { showWarning("Enter an ID to delete."); return; }
                if (!validId(idText))   return;
                if (confirm("Delete record ID " + idText + "?") != JOptionPane.YES_OPTION) return;
                try (Connection conn = getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                             "DELETE FROM users WHERE id=?")) {
                    ps.setInt(1, Integer.parseInt(idText));
                    int rows = ps.executeUpdate();
                    setStatus(rows > 0 ? "Deleted ID " + idText : "No record found.");
                    if (rows > 0) { clearFields(); loadAll(); }
                } catch (SQLException ex) { showError(ex.getMessage()); }
            });

            // CLEAR
            clearBtn.addActionListener(e -> { clearFields(); setStatus("Cleared."); });

            // LOAD ALL
            loadBtn.addActionListener(e -> { clearFields(); loadAll(); });

            // Row click → populate form
            table.getSelectionModel().addListSelectionListener(e -> {
                if (e.getValueIsAdjusting()) return;
                int row = table.getSelectedRow();
                if (row < 0) return;
                idField.setText(tableModel.getValueAt(row, 0).toString());
                nameField.setText(tableModel.getValueAt(row, 1).toString());
                emailField.setText(tableModel.getValueAt(row, 2).toString());
            });
        }

        private void loadAll() {
            try (Connection conn = getConnection();
                 Statement stmt = conn.createStatement();
                 ResultSet rs   = stmt.executeQuery("SELECT id, name, email FROM users ORDER BY id")) {
                tableModel.setRowCount(0);
                int n = 0;
                while (rs.next()) {
                    tableModel.addRow(new Object[]{rs.getInt("id"), rs.getString("name"), rs.getString("email")});
                    n++;
                }
                setStatus("Loaded " + n + " user(s).");
            } catch (SQLException ex) { showError(ex.getMessage()); }
        }

        private void clearFields() {
            idField.setText(""); nameField.setText(""); emailField.setText("");
            table.clearSelection();
        }

        private boolean validId(String t) {
            try { if (Integer.parseInt(t) > 0) return true; } catch (NumberFormatException ignored) {}
            showWarning("ID must be a positive integer.");
            return false;
        }

        private int confirm(String msg) {
            return JOptionPane.showConfirmDialog(MultiFormApp.this, msg, "Confirm", JOptionPane.YES_NO_OPTION);
        }

        private void addRow(JPanel p, GridBagConstraints g, int row, String label, JComponent field) {
            g.gridx = 0; g.gridy = row; g.weightx = 0; g.fill = GridBagConstraints.NONE;
            p.add(new JLabel(label), g);
            g.gridx = 1; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL;
            p.add(field, g);
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // FORM 2 — Custom SQL Runner
    // ══════════════════════════════════════════════════════════════════════════
    class SqlPanel extends JPanel {

        private final JTextArea  queryArea   = new JTextArea(6, 60);
        private final JButton    runBtn      = new JButton("▶  Run Query");
        private final JButton    clearBtn    = new JButton("Clear");
        private final JLabel     rowCountLabel = new JLabel(" ");
        private final DefaultTableModel tableModel = new DefaultTableModel();
        private final JTable     resultTable = new JTable(tableModel);

        SqlPanel() {
            setLayout(new BorderLayout(0, 8));
            setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
            buildUI();
            wireListeners();
        }

        private void buildUI() {
            // Query input
            queryArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
            queryArea.setLineWrap(true);
            queryArea.setText("SELECT * FROM users;");
            JScrollPane queryScroll = new JScrollPane(queryArea);
            queryScroll.setBorder(BorderFactory.createTitledBorder("SQL Query"));

            // Buttons row
            JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            btnRow.add(runBtn);
            btnRow.add(clearBtn);
            btnRow.add(rowCountLabel);

            JPanel top = new JPanel(new BorderLayout(0, 4));
            top.add(queryScroll, BorderLayout.CENTER);
            top.add(btnRow,      BorderLayout.SOUTH);

            // Results table
            resultTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
            resultTable.setRowHeight(24);
            JScrollPane resultScroll = new JScrollPane(resultTable);
            resultScroll.setBorder(BorderFactory.createTitledBorder("Results"));

            add(top,          BorderLayout.NORTH);
            add(resultScroll, BorderLayout.CENTER);
        }

        // ── SQL Runner listeners ───────────────────────────────────────────────
        private void wireListeners() {

            // RUN QUERY
            runBtn.addActionListener(e -> {
                String sql = queryArea.getText().trim();
                if (sql.isEmpty()) { showWarning("Enter a SQL query."); return; }

                // Determine statement type: SELECT vs DML (INSERT/UPDATE/DELETE/DDL)
                boolean isSelect = sql.toUpperCase().startsWith("SELECT") ||
                        sql.toUpperCase().startsWith("WITH");

                try (Connection conn = getConnection()) {

                    if (isSelect) {
                        // ── SELECT: display rows in table ──────────────────────
                        try (PreparedStatement ps = conn.prepareStatement(sql);
                             ResultSet rs = ps.executeQuery()) {

                            tableModel.setRowCount(0);
                            tableModel.setColumnCount(0);

                            // Build columns from ResultSet metadata
                            ResultSetMetaData meta = rs.getMetaData();
                            int colCount = meta.getColumnCount();
                            for (int i = 1; i <= colCount; i++)
                                tableModel.addColumn(meta.getColumnName(i));

                            // Populate rows
                            int rowCount = 0;
                            while (rs.next()) {
                                Object[] row = new Object[colCount];
                                for (int i = 1; i <= colCount; i++)
                                    row[i - 1] = rs.getObject(i);
                                tableModel.addRow(row);
                                rowCount++;
                            }

                            rowCountLabel.setText(rowCount + " row(s) returned");
                            setStatus("Query executed — " + rowCount + " row(s).");
                        }

                    } else {
                        // ── DML / DDL: execute update ──────────────────────────
                        try (PreparedStatement ps = conn.prepareStatement(sql)) {
                            int affected = ps.executeUpdate();
                            tableModel.setRowCount(0);
                            tableModel.setColumnCount(0);
                            tableModel.addColumn("Result");
                            tableModel.addRow(new Object[]{affected + " row(s) affected"});
                            rowCountLabel.setText(affected + " row(s) affected");
                            setStatus("Statement executed — " + affected + " row(s) affected.");
                        }
                    }

                } catch (SQLException ex) {
                    // Show SQL error in the results table for easy reading
                    tableModel.setRowCount(0);
                    tableModel.setColumnCount(0);
                    tableModel.addColumn("Error");
                    tableModel.addRow(new Object[]{ex.getMessage()});
                    rowCountLabel.setText("Error");
                    setStatus("SQL error — see results table.");
                }
            });

            // Ctrl+Enter also runs the query (keyboard shortcut)
            queryArea.getInputMap().put(
                    KeyStroke.getKeyStroke("control ENTER"), "runQuery");
            queryArea.getActionMap().put(
                    "runQuery", new AbstractAction() {
                        @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                            runBtn.doClick();
                        }
                    });

            // CLEAR
            clearBtn.addActionListener(e -> {
                queryArea.setText("");
                tableModel.setRowCount(0);
                tableModel.setColumnCount(0);
                rowCountLabel.setText(" ");
                setStatus("Cleared.");
            });
        }
    }
}
