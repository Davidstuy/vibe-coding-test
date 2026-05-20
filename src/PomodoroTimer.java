import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.time.Duration;
import java.time.Instant;

public class PomodoroTimer extends JFrame {

    private enum State { WORK, SHORT_BREAK, LONG_BREAK }

    private static final Color BG = new Color(0x1a1a2e);
    private static final Color ACCENT = new Color(0xe94560);
    private static final Color GREEN = new Color(0x00b894);
    private static final Color TEXT = new Color(0xeeeeee);
    private static final Color BTN_BG = new Color(0x16213e);
    private static final String FONT_NAME = "Microsoft YaHei";

    private final java.util.Timer ticker = new java.util.Timer(true);
    private State state = State.WORK;
    private Duration remaining;
    private Instant startedAt;
    private boolean paused;
    private int completed;

    private final JLabel timeLabel = new JLabel("25:00", SwingConstants.CENTER);
    private final JLabel stateLabel = new JLabel("专注", SwingConstants.CENTER);
    private final JButton btnPrimary = new JButton("开始");
    private final JButton btnReset = new JButton("重置");
    private final JLabel countLabel = new JLabel("0", SwingConstants.CENTER);
    private final JProgressBar progress = new JProgressBar();

    // durations in minutes
    private static final int WORK_MIN = 25;
    private static final int SHORT_BREAK_MIN = 5;
    private static final int LONG_BREAK_MIN = 15;
    private static final int POMODOROS_PER_LONG_BREAK = 4;

    public PomodoroTimer() {
        setTitle("番茄钟");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);
        initUI();
        pack();
        setLocationRelativeTo(null);
    }

    private void initUI() {
        JPanel root = new JPanel(new BorderLayout(20, 16));
        root.setBackground(BG);
        root.setBorder(BorderFactory.createEmptyBorder(28, 36, 24, 36));

        // -- header --
        JLabel title = new JLabel("番茄钟", SwingConstants.CENTER);
        title.setFont(new Font(FONT_NAME, Font.BOLD, 22));
        title.setForeground(ACCENT);

        // -- timer --
        timeLabel.setFont(new Font(FONT_NAME, Font.BOLD, 56));
        timeLabel.setForeground(TEXT);

        // -- progress --
        progress.setMaximum(WORK_MIN * 60);
        progress.setValue(0);
        progress.setPreferredSize(new Dimension(260, 6));
        progress.setBackground(new Color(0x0f3460));
        progress.setForeground(GREEN);
        progress.setBorder(null);

        JPanel progressWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        progressWrap.setBackground(BG);
        progressWrap.add(progress);

        // -- state & counter --
        stateLabel.setFont(new Font(FONT_NAME, Font.PLAIN, 14));
        stateLabel.setForeground(GREEN);

        JPanel statsLine = new JPanel(new FlowLayout(FlowLayout.CENTER, 18, 0));
        statsLine.setBackground(BG);
        countLabel.setFont(new Font(FONT_NAME, Font.BOLD, 14));
        countLabel.setForeground(TEXT);
        JLabel completedIcon = new JLabel("完成:", SwingConstants.RIGHT);
        completedIcon.setFont(new Font(FONT_NAME, Font.PLAIN, 13));
        completedIcon.setForeground(new Color(0xaaaaaa));
        statsLine.add(stateLabel);
        statsLine.add(completedIcon);
        statsLine.add(countLabel);

        // -- buttons --
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        btnRow.setBackground(BG);
        styleBtn(btnPrimary, ACCENT);
        styleBtn(btnReset, BTN_BG);
        btnRow.add(btnPrimary);
        btnRow.add(btnReset);

        btnPrimary.addActionListener(this::onPrimary);
        btnReset.addActionListener(e -> reset());

        // -- assemble --
        JPanel center = new JPanel(new GridBagLayout());
        center.setBackground(BG);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.insets = new Insets(6, 0, 6, 0);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.CENTER;

        gbc.gridy = 0;
        center.add(title, gbc);
        gbc.gridy = 1;
        center.add(Box.createVerticalStrut(4), gbc);
        gbc.gridy = 2;
        center.add(timeLabel, gbc);
        gbc.gridy = 3;
        center.add(progressWrap, gbc);
        gbc.gridy = 4;
        center.add(statsLine, gbc);
        gbc.gridy = 5;
        center.add(Box.createVerticalStrut(10), gbc);
        gbc.gridy = 6;
        center.add(btnRow, gbc);

        root.add(center, BorderLayout.CENTER);
        add(root);

        reset();
        startTicker();
    }

    private void styleBtn(JButton b, Color bg) {
        b.setFont(new Font(FONT_NAME, Font.PLAIN, 13));
        b.setBackground(bg);
        b.setForeground(TEXT);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setContentAreaFilled(true);
        b.setOpaque(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(new Dimension(100, 32));
    }

    private void startTicker() {
        ticker.scheduleAtFixedRate(new java.util.TimerTask() {
            public void run() {
                if (!paused && remaining != null && remaining.toSeconds() > 0) {
                    Duration elapsed = Duration.between(startedAt, Instant.now());
                    long newSec = getTotalSeconds() - elapsed.toSeconds();
                    if (newSec <= 0) {
                        onTimerEnd();
                        return;
                    }
                    remaining = Duration.ofSeconds(newSec);
                }
                SwingUtilities.invokeLater(() -> updateDisplay());
            }
        }, 0, 200);
    }

    private void onTimerEnd() {
        remaining = Duration.ZERO;
        paused = true;
        SwingUtilities.invokeLater(() -> {
            updateDisplay();
            if (state == State.WORK) {
                completed++;
                countLabel.setText(String.valueOf(completed));
            }
            flashWindow();
        });
        // auto-advance after a short pause
        try { Thread.sleep(1500); } catch (InterruptedException ignored) {}
        advanceState();
        paused = false;
        SwingUtilities.invokeLater(this::updateDisplay);
    }

    private void onPrimary(ActionEvent e) {
        if (remaining != null && remaining.toSeconds() == 0) {
            reset();
        } else if (paused) {
            resumeTimer();
        } else {
            pauseTimer();
        }
    }

    private void pauseTimer() {
        paused = true;
        btnPrimary.setText("继续");
        btnPrimary.setBackground(ACCENT);
    }

    private void resumeTimer() {
        paused = false;
        startedAt = Instant.now().minus(Duration.ofSeconds(getTotalSeconds() - remaining.toSeconds()));
        btnPrimary.setText("暂停");
        btnPrimary.setBackground(new Color(0xd35400));
    }

    private void reset() {
        paused = true;
        remaining = Duration.ofMinutes(WORK_MIN);
        state = State.WORK;
        updateStateDisplay();
        progress.setMaximum(WORK_MIN * 60);
        progress.setValue(0);
        timeLabel.setText(formatDuration(remaining));
        btnPrimary.setText("开始");
        btnPrimary.setBackground(ACCENT);
    }

    private void advanceState() {
        switch (state) {
            case WORK -> {
                if (completed > 0 && completed % POMODOROS_PER_LONG_BREAK == 0) {
                    state = State.LONG_BREAK;
                    remaining = Duration.ofMinutes(LONG_BREAK_MIN);
                    progress.setMaximum(LONG_BREAK_MIN * 60);
                } else {
                    state = State.SHORT_BREAK;
                    remaining = Duration.ofMinutes(SHORT_BREAK_MIN);
                    progress.setMaximum(SHORT_BREAK_MIN * 60);
                }
            }
            case SHORT_BREAK, LONG_BREAK -> {
                state = State.WORK;
                remaining = Duration.ofMinutes(WORK_MIN);
                progress.setMaximum(WORK_MIN * 60);
            }
        }
        startedAt = Instant.now();
        progress.setValue(0);
        updateStateDisplay();
    }

    private void updateStateDisplay() {
        switch (state) {
            case WORK -> {
                stateLabel.setText("专注中");
                stateLabel.setForeground(ACCENT);
                progress.setForeground(ACCENT);
            }
            case SHORT_BREAK -> {
                stateLabel.setText("短休息");
                stateLabel.setForeground(GREEN);
                progress.setForeground(GREEN);
            }
            case LONG_BREAK -> {
                stateLabel.setText("长休息");
                stateLabel.setForeground(new Color(0x74b9ff));
                progress.setForeground(new Color(0x74b9ff));
            }
        }
    }

    private void updateDisplay() {
        long sec = remaining != null ? remaining.toSeconds() : 0;
        timeLabel.setText(formatDuration(remaining));
        if (sec <= 10 && sec > 0 && !paused && state == State.WORK) {
            timeLabel.setForeground(new Color(0xff6b6b));
        } else {
            timeLabel.setForeground(TEXT);
        }
        int elapsed = (int) (getTotalSeconds() - sec);
        progress.setValue(Math.min(elapsed, progress.getMaximum()));
    }

    private long getTotalSeconds() {
        return switch (state) {
            case WORK -> WORK_MIN * 60L;
            case SHORT_BREAK -> SHORT_BREAK_MIN * 60L;
            case LONG_BREAK -> LONG_BREAK_MIN * 60L;
        };
    }

    private static String formatDuration(Duration d) {
        if (d == null) return "25:00";
        long sec = d.toSeconds();
        return String.format("%d:%02d", sec / 60, sec % 60);
    }

    private void flashWindow() {
        toFront();
        new Thread(() -> {
            try {
                for (int i = 0; i < 4; i++) {
                    Thread.sleep(400);
                }
            } catch (InterruptedException ignored) {}
        }).start();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new PomodoroTimer().setVisible(true));
    }
}
