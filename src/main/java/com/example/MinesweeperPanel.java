package com.example;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedList;
import java.util.Random;

public class MinesweeperPanel extends JPanel {

    /* Сложность */
    public enum Difficulty {
        BEGINNER("Beginner", 9, 9, 10, 36),
        INTERMEDIATE("Intermediate", 16, 16, 40, 30),
        EXPERT("Expert", 30, 16, 99, 28);
    
        final String label;
        final int cols, rows, mines, cellSize;

        Difficulty(String label, int cols, int rows, int mines, int cellSize) {
            this.label = label;
            this.cols = cols;
            this.rows = rows;
            this.mines = mines;
            this.cellSize = cellSize;
        }
        @Override public String toString() {return label; }
    }
    private enum State { READY, PLAYING, WON, LOST }
    /* Палитра */
    private static final Color COLOR_BG = new Color(236, 236, 236);
    private static final Color COLOR_CELL_UP = new Color(200, 200, 200);
    private static final Color COLOR_CELL_UP_HL = new Color(240, 240, 240);
    private static final Color COLOR_CELL_UP_SH = new Color(120, 120, 120);
    private static final Color COLOR_CELL_DOWN = new Color(222, 222, 222);
    private static final Color COLOR_GRID_LINE = new Color(180, 180, 180);
    private static final Color COLOR_MINE_BG = new Color(230, 90, 90);
    private static final Color COLOR_FLAG = new Color(215, 40, 40);
    private static final Color COLOR_POLE = new Color(40, 40, 40);

    private static final Color[] NUMBER_COLORS = {
        null,
        new Color(30, 60, 220), //1
        new Color(20, 140, 40), //2
        new Color(210, 40, 40), //3
        new Color(20, 20, 120), //4
        new Color(140, 20, 20), //5
        new Color(20, 140, 140), //6
        new Color(20, 20, 20), //7
        new Color(100, 100 ,100), //8
    };

    /* Состояние */
    private final BoardCanvas canvas;
    private final JLabel mineLabel = new JLabel("000");
    private final JLabel timeLabel = new JLabel("000");
    private final JButton faceButton = new JButton(":)");
    private final JComboBox<Difficulty> difficultyBox = new JComboBox<>(Difficulty.values());
    private final Timer clock;
    private final Random rnd = new Random();

    private Difficulty difficulty = Difficulty.BEGINNER;
    private int cols, rows, mineCount, cellSize;
    private Cell[][] grid;
    private int revealedCount;
    private int flagCount;
    private boolean firstClick;
    private State state = State.READY;
    private int elapsedSeconds;

    /* Конструкторы */
    public MinesweeperPanel() {
            setLayout(new BorderLayout());
            setBackground(COLOR_BG);

            canvas = new BoardCanvas();

            //LED- подобные счетчики
            for (JLabel lbl : new JLabel[]{mineLabel, timeLabel}) {
                lbl.setOpaque(true);
                lbl.setBackground(Color.BLACK);
                lbl.setForeground(Color.RED);
                lbl.setFont(new Font("Monospaced", Font.BOLD, 24));
                lbl.setBorder(new EmptyBorder(2, 10, 2, 10));
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
            }

            faceButton.setFont(new Font("SansSerif", Font.PLAIN, 22));
            faceButton.setFocusPainted(false);
            faceButton.setMargin(new Insets(2, 10, 2, 10));
            faceButton.addActionListener(e -> newGame());

            difficultyBox.setFocusable(false);
            difficultyBox.setFont(new Font("SansSerif", Font.PLAIN, 13));
            difficultyBox.addActionListener( e -> {
                difficulty = (Difficulty) difficultyBox.getSelectedItem();
                newGame();
            });

            JPanel row2 = new JPanel(new BorderLayout(8, 0));
            row2.setOpaque(false);
            row2.setBorder(new EmptyBorder(4, 8, 8, 8));
            row2.add(mineLabel, BorderLayout.WEST);
            row2.add(faceButton, BorderLayout.CENTER);
            row2.add(timeLabel, BorderLayout.EAST);

            JPanel row1 = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 4));
            row1.setOpaque(false);
            row1.add(new JLabel("Difficulty:"));
            row1.add(difficultyBox);

            JPanel header = new JPanel();
            header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
            header.setOpaque(false);
            header.add(row1);
            header.add(row2);

            add(header, BorderLayout.NORTH);
            add(canvas, BorderLayout.CENTER);

            clock = new Timer(1000, e -> {
                elapsedSeconds = Math.min(999, elapsedSeconds + 1);
                updateHeader();

            });

            newGame();


    }
    /* Новая игра */
    private void newGame() {
        cols = difficulty.cols;
        rows = difficulty.rows;
        mineCount = difficulty.mines;
        cellSize = difficulty.cellSize;

        grid = new Cell[rows][cols];
        for (int r= 0; r < rows; r++)
            for (int c = 0; c < cols; c++)
                grid[r][c] = new Cell();

        revealedCount = 0;
        flagCount = 0;
        firstClick = true;
        state = State.READY;
        elapsedSeconds = 0;
        clock.stop();

        canvas.setPreferredSize(new Dimension(cols * cellSize, rows * cellSize));
        canvas.revalidate();
        updateHeader();
        canvas.repaint();

        // Подгоняем окно пд новый размер поля
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w != null && w.isDisplayable()) {
            Point loc = w.getLocation();
            w.pack();
            w.setLocation(loc);

        }
    }

    /* Игроавая логика */
    private boolean inBounds(int c, int r) {
        return c >= 0 && c < cols && r >= 0 && r < rows;

    }

    /* Расставляем мины, гарантируя что первая клетка (и ее окружение) - безопасны */
    private void placeMines(int safeCol, int safeRow) {
        int placed = 0;
        while (placed < mineCount) {
            int r = rnd.nextInt(rows);
            int c = rnd.nextInt(cols);
            if (Math.abs(c - safeCol) <= 1 && Math.abs(r - safeRow) <= 1) continue;
            if (grid[r][c].mine) continue;
            grid[r][c].mine = true;
            placed++;
        }

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c].mine) continue;
                int n = 0;
                for (int dy = -1; dy <= 1; dy++)
                    for (int dx = -1; dx <= 1; dx++)
                        if ((dx != 0 || dy != 0) && inBounds(c + dx, r + dy)
                                && grid[r + dy][c + dx].mine)
                            n++;
                grid[r][c].adjacent = n;

            }
        }
    }

    private void revealCell(int col, int row) {
        if (state == State.WON || state == State.LOST) return;
        if (!inBounds(col, row)) return;

        Cell cell = grid[row][col];
        if (cell.revealed || cell.flagged) return;

        if (firstClick) {
            placeMines(col, row);
            firstClick = false;
            state = State.PLAYING;
            clock.start();
        }

        if (cell.mine) {
            cell.exploded = true;
            loseGame();
            return;

        }

        floodReveal(col, row);
        checkWin();
        updateHeader();
        canvas.repaint();

    }

    private void floodReveal(int startCol, int startRow) {
        LinkedList<int[]> stack = new LinkedList<>();
        stack.push(new int[]{startCol, startRow});

        while (!stack.isEmpty()) {
            int[] p = stack.pop();
            int c = p[0], r = p[1];
            if (!inBounds(c, r)) continue;

            Cell cell = grid[r][c];
            if (cell.revealed || cell.flagged || cell.mine) continue;

            cell.revealed = true;
            revealedCount++;

            if (cell.adjacent == 0) {
                for (int dy = -1; dy <= 1; dy++)
                    for (int dx = -1; dx <= 1; dx++)
                        if (dx != 0 || dy != 0)
                            stack.push(new int[]{c +dx, r + dy});
            }
        }
    }


    private void toggleFlag(int col, int row) {
         if (state == State.WON || state == State.LOST) return;
         if (!inBounds(col, row)) return;

         Cell cell = grid[row][col];
         if (cell.revealed) return;

         cell.flagged = !cell.flagged;
         flagCount += cell.flagged ? 1 : -1;
         updateHeader();
         canvas.repaint();
    }

    /* Открытые соседей у числа, если количество флагов совпадает (chording) */
    private void chord(int col, int row) {
        if (state != State.PLAYING) return;
        if (!inBounds(col, row)) return;

        Cell cell = grid[row][col];
        if (!cell.revealed || cell.adjacent == 0) return;

        int flagsAround = 0;
        for (int dy = -1; dy <= 1; dy++)
            for (int dx = -1; dx <= 1; dx++)
                if ((dx != 0 || dy != 0 ) && inBounds(col + dx, row + dy)
                        && grid[row + dy][col + dx].flagged)
                    flagsAround++;

        if(flagsAround != cell.adjacent) return;

        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if ((dx == 0 && dy == 0) || !inBounds(col + dx, row + dy)) continue;
                Cell n = grid[row + dy][col + dx];
                if (n.revealed || n.flagged) continue;

                if (n.mine) {
                    n.exploded = true;
                    loseGame();
                    return;
                }
                floodReveal (col + dx, row + dy);
            }
        }

        checkWin();
        updateHeader();
        canvas.repaint();
    }

    private void loseGame() {
        state = State.LOST;
        clock.stop();
        //Показываем все незафлагованные мины
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++) {
                Cell cell = grid[r][c];
                if (cell.mine&&!cell.flagged) cell.revealed = true;
            }
        updateHeader();
        canvas.repaint();
    }

    private void checkWin() {
        if (state != State.PLAYING) return;
        if ( revealedCount == rows * cols - mineCount) {
            state = State.WON;
            clock.stop();
            for (int r = 0; r < rows; r++)
                for (int c = 0; c < cols; c++) {
                    Cell cell = grid[r][c];
                    if (cell.mine && !cell.flagged)  {
                        cell.revealed = true;
                        flagCount++;
            
                    }
                }
                updateHeader();
                canvas.repaint();
        }
    }

    private void updateHeader() {
        mineLabel.setText(String.format("%03d", Math.max(0, mineCount - flagCount)));
        timeLabel.setText(String.format("%03d", elapsedSeconds));
        faceButton.setText(switch (state) {
            case WON-> "COOL";
            case LOST -> "LOOSE";
            default -> "OK";
        });
    }

    /* Данные клетки */
    private static class Cell {
        boolean mine, revealed, flagged, exploded;
        int adjacent;
    }

    /* Игровое поле (кастомная отрисовка + мышь) */
    private class BoardCanvas extends JPanel {
        BoardCanvas() {
            setBackground(COLOR_BG);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    int c = e.getX() / cellSize;
                    int r = e.getY() / cellSize;
                    if (!inBounds(c, r)) return;

                    boolean rightClick =
                            SwingUtilities.isRightMouseButton(e)
                                    || e.isPopupTrigger()
                                    || (e.isControlDown() && SwingUtilities.isLeftMouseButton(e));

                    if (rightClick) {
                        toggleFlag(c, r);
                    } else if (SwingUtilities.isLeftMouseButton(e)) {
                        Cell cell = grid[r][c];
                        if (state == State.PLAYING && cell.revealed) {
                            chord(c, r);
                        } else {
                            revealCell(c, r);
                        }
                    }
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            for (int r = 0; r < rows; r++)
                for (int c = 0; c < cols; c++)
                    drawCell(g2, c, r);

            g2.setColor(new Color(120, 120, 120));
            g2.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
        }

        private void drawCell(Graphics2D g2, int col, int row) {
            Cell cell = grid[row][col];
            int x = col * cellSize;
            int y = row * cellSize;
            int s = cellSize;

            if (cell.revealed) {
                // Утопленная клетка
                g2.setColor(COLOR_CELL_DOWN);
                g2.fillRect(x, y, s, s);
                g2.setColor(COLOR_GRID_LINE);
                g2.drawRect(x, y, s - 1, s - 1);

                if (cell.mine) {
                    if (cell.exploded) {
                        g2.setColor(COLOR_MINE_BG);
                        g2.fillRect(x, y, s, s);
                    }
                    drawMine(g2, x, y, s);
                } else if (cell.adjacent > 0) {
                    drawNumber(g2, x, y, s, cell.adjacent);
                }
            } else {
                // Выпуклая клетка
                g2.setColor(COLOR_CELL_UP);
                g2.fillRect(x, y, s, s);
                g2.setColor(COLOR_CELL_UP_HL);
                g2.drawLine(x, y, x + s - 2, y);
                g2.drawLine(x, y, x, y + s - 2);
                g2.setColor(COLOR_CELL_UP_SH);
                g2.drawLine(x, y + s - 1, x + s - 1, y + s - 1);
                g2.drawLine(x + s - 1, y, x + s - 1, y + s - 1);

                if (cell.flagged) drawFlag(g2, x, y, s);

                // Неверно поставленный флаг после проигрыша
                if (state == State.LOST && cell.flagged && !cell.mine) {
                    g2.setColor(new Color(220, 20, 20));
                    g2.setStroke(new BasicStroke(2f));
                    g2.drawLine(x + 4, y + 4, x + s - 5, y + s - 5);
                    g2.drawLine(x + s - 5, y + 4, x + 4, y + s - 5);
                }
            }
        }

        private void drawMine(Graphics2D g2, int x, int y, int s) {
            int cx = x + s / 2, cy = y + s / 2;
            int r = Math.max(3, s / 4);

            g2.setColor(Color.BLACK);
            g2.fillOval(cx - r, cy - r, 2 * r, 2 * r);

            g2.setStroke(new BasicStroke(Math.max(1.5f, s / 14f)));
            for (int i = 0; i < 4; i++) {
                double a = Math.PI / 4 * i;
                int x1 = (int) (cx - Math.cos(a) * (r + 3));
                int y1 = (int) (cy - Math.sin(a) * (r + 3));
                int x2 = (int) (cx + Math.cos(a) * (r + 3));
                int y2 = (int) (cy + Math.sin(a) * (r + 3));
                g2.drawLine(x1, y1, x2, y2);
            }
            g2.setColor(new Color(255, 255, 255, 200));
            g2.fillOval(cx - r / 2 - 1, cy - r / 2 - 1, 3, 3);
        }

        private void drawFlag(Graphics2D g2, int x, int y, int s) {
            int cx = x + s / 2;
            int top = y + s / 5;
            int bottom = y + s - s / 5;

            g2.setColor(COLOR_POLE);
            g2.setStroke(new BasicStroke(Math.max(1.5f, s / 18f)));
            g2.drawLine(cx, top, cx, bottom);
            g2.fillRect(cx - s / 4, bottom - 1, s / 2, Math.max(2, s / 12));

            g2.setColor(COLOR_FLAG);
            int[] xs = {cx, cx, cx + s / 3};
            int[] ys = {top, top + s / 3, top + s / 6};
            g2.fillPolygon(xs, ys, 3);
        }

        private void drawNumber(Graphics2D g2, int x, int y, int s, int n) {
            g2.setColor(NUMBER_COLORS[Math.min(n, 8)]);
            g2.setFont(new Font("SansSerif", Font.BOLD, (int) (s * 0.62)));
            String text = String.valueOf(n);
            FontMetrics fm = g2.getFontMetrics();
            int tx = x + (s - fm.stringWidth(text)) / 2;
            int ty = y + (s + fm.getAscent()) / 2 - 2;
            g2.drawString(text, tx, ty);
        }
    }
}