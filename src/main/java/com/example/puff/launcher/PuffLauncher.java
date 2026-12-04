package com.example.puff.launcher;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.util.List;

/**
 * Puff Launcher: profile manager, Modrinth mod browser, and performance mod installer.
 * Launching Minecraft itself is not implemented yet; see the Play button message.
 */
public class PuffLauncher extends JFrame {
    static final Color BG = new Color(0x12, 0x12, 0x12);
    static final Color PANEL = new Color(0x1e, 0x1e, 0x1e);
    static final Color PURPLE = new Color(0x9b, 0x59, 0xb6);
    static final Color TEXT = Color.WHITE;
    static final String GAME_VERSION = "1.21.11";

    private final ProfileStore store = new ProfileStore();
    private final DefaultListModel<Profile> model = new DefaultListModel<>();
    private final JList<Profile> list = new JList<>(model);
    private final JLabel status = new JLabel("Ready");

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new PuffLauncher().setVisible(true));
    }

    public PuffLauncher() {
        super("Puff Launcher");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(780, 480);
        setLocationRelativeTo(null);
        getContentPane().setBackground(BG);
        setLayout(new BorderLayout(12, 12));

        // Create a starter profile on first run.
        if (store.all().isEmpty()) store.add(new Profile("Default", GAME_VERSION, "fabric"));
        store.all().forEach(model::addElement);

        list.setBackground(PANEL);
        list.setForeground(TEXT);
        list.setSelectionBackground(PURPLE);
        list.setSelectionForeground(TEXT);
        list.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        list.setFixedCellHeight(34);
        list.setSelectedIndex(0);
        JScrollPane scroll = new JScrollPane(list);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setPreferredSize(new Dimension(280, 0));

        JLabel title = new JLabel("  PUFF LAUNCHER");
        title.setForeground(PURPLE);
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        title.setBorder(BorderFactory.createEmptyBorder(12, 12, 0, 12));

        JPanel buttons = new JPanel(new GridLayout(0, 1, 8, 8));
        buttons.setOpaque(false);
        buttons.add(button("New Profile", e -> newProfile()));
        buttons.add(button("Delete Profile", e -> deleteProfile()));
        buttons.add(button("Search & Install Mod", e -> searchMod()));
        buttons.add(button("Install Sodium + Lithium", e -> installPerformancePair()));
        buttons.add(button("Open Mods Folder", e -> openModsFolder()));
        buttons.add(button("Play", e -> showPlayNotice()));

        JPanel right = new JPanel(new BorderLayout());
        right.setOpaque(false);
        right.setBorder(BorderFactory.createEmptyBorder(12, 0, 12, 12));
        right.add(buttons, BorderLayout.NORTH);

        status.setForeground(TEXT);
        status.setBorder(BorderFactory.createEmptyBorder(0, 12, 8, 12));

        add(title, BorderLayout.NORTH);
        add(scroll, BorderLayout.WEST);
        add(right, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
    }

    private static JButton button(String text, java.awt.event.ActionListener action) {
        JButton b = new JButton(text);
        b.setBackground(PANEL);
        b.setForeground(TEXT);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createLineBorder(PURPLE));
        b.addActionListener(action);
        return b;
    }

    private Profile selected() {
        return list.getSelectedValue();
    }

    private void refreshList() {
        model.clear();
        store.all().forEach(model::addElement);
        if (!model.isEmpty()) list.setSelectedIndex(0);
    }

    private void newProfile() {
        String name = JOptionPane.showInputDialog(this, "Profile name:", "New Profile", JOptionPane.PLAIN_MESSAGE);
        if (name == null || name.isBlank()) return;
        name = name.trim();
        if (name.contains("/") || name.contains("\\")) {
            JOptionPane.showMessageDialog(this, "Name can't contain / or \\.");
            return;
        }
        store.add(new Profile(name, GAME_VERSION, "fabric"));
        refreshList();
        list.setSelectedValue(store.all().get(store.all().size() - 1), true);
        setStatus("Created profile " + name + ".");
    }

    private void deleteProfile() {
        Profile p = selected();
        if (p == null) return;
        int choice = JOptionPane.showConfirmDialog(this,
                "Remove profile " + p.name + " from the list? Its mod files stay on disk.",
                "Delete Profile", JOptionPane.YES_NO_OPTION);
        if (choice != JOptionPane.YES_OPTION) return;
        store.remove(p);
        refreshList();
        setStatus("Removed profile " + p.name + ".");
    }

    private void searchMod() {
        Profile p = selected();
        if (p == null) return;
        String query = JOptionPane.showInputDialog(this, "Search Modrinth for Fabric mods:",
                "Search Mods", JOptionPane.PLAIN_MESSAGE);
        if (query == null || query.isBlank()) return;

        setStatus("Searching Modrinth...");
        new Thread(() -> {
            try {
                List<ModrinthClient.Hit> hits = ModrinthClient.search(query.trim(), p.gameVersion);
                SwingUtilities.invokeLater(() -> chooseAndInstall(p, hits));
            } catch (IOException | InterruptedException e) {
                SwingUtilities.invokeLater(() -> setStatus("Search failed: " + e.getMessage()));
            }
        }, "modrinth-search").start();
    }

    private void chooseAndInstall(Profile p, List<ModrinthClient.Hit> hits) {
        if (hits.isEmpty()) {
            setStatus("No Fabric mods found for " + p.gameVersion + ".");
            return;
        }
        String[] titles = hits.stream().map(ModrinthClient.Hit::title).toArray(String[]::new);
        String choice = (String) JOptionPane.showInputDialog(this, "Install into " + p.name + ":",
                "Results", JOptionPane.PLAIN_MESSAGE, null, titles, titles[0]);
        if (choice == null) {
            setStatus("Cancelled.");
            return;
        }
        String slug = hits.stream().filter(h -> h.title().equals(choice))
                .findFirst().orElseThrow().slug();
        installSlugs(p, slug);
    }

    private void installPerformancePair() {
        Profile p = selected();
        if (p == null) return;
        installSlugs(p, "sodium", "lithium");
    }

    /** Runs downloads on a background thread and reports each result in the status bar. */
    private void installSlugs(Profile p, String... slugs) {
        setStatus("Installing " + String.join(", ", slugs) + "...");
        new Thread(() -> {
            StringBuilder done = new StringBuilder();
            try {
                for (String slug : slugs) {
                    String file = ModrinthClient.install(slug, p.gameVersion, ProfileStore.profileDir(p).resolve("mods"));
                    if (done.length() > 0) done.append(", ");
                    done.append(file);
                }
                String msg = "Installed " + done + " into " + p.name + ". Restart Minecraft to load them.";
                SwingUtilities.invokeLater(() -> setStatus(msg));
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> setStatus("Install failed: " + e.getMessage()));
            }
        }, "modrinth-install").start();
    }

    private void openModsFolder() {
        Profile p = selected();
        if (p == null) return;
        try {
            java.nio.file.Path dir = ProfileStore.profileDir(p).resolve("mods");
            java.nio.file.Files.createDirectories(dir);
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(dir.toFile());
            setStatus("Opened " + dir);
        } catch (IOException e) {
            setStatus("Could not open folder: " + e.getMessage());
        }
    }

    private void showPlayNotice() {
        Profile p = selected();
        if (p == null) return;
        JOptionPane.showMessageDialog(this,
                "Launching Minecraft isn't built yet.\n\n"
                        + "Until then, start " + p.gameVersion + " with Fabric Loader in your usual launcher, "
                        + "and point its mods folder at:\n" + ProfileStore.profileDir(p).resolve("mods"),
                "Play", JOptionPane.INFORMATION_MESSAGE);
    }

    private void setStatus(String text) {
        status.setText(text);
    }
}
