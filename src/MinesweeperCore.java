import java.util.*;

public class MinesweeperCore {
    public enum Difficulty {
        EASY("Easy", 9, 9, 10),
        MEDIUM("Medium", 16, 16, 40),
        HARD("Hard", 16, 30, 99);

        public final String displayName;
        public final int rows;
        public final int columns;
        public final int totalMines;

        Difficulty(String displayName, int rows, int columns, int totalMines) {
            this.displayName = displayName;
            this.rows = rows;
            this.columns = columns;
            this.totalMines = totalMines;
        }
    }

    public enum ChordMode {
        AUTO("Auto (on flag)"),
        SINGLE_CLICK("1 - Single Click"),
        DOUBLE_CLICK("2 - Double Click");

        public final String displayName;

        ChordMode(String displayName) {
            this.displayName = displayName;
        }
    }

    public enum ActionOutcome {
        NONE,
        REVEALED_NUMBER,
        REVEALED_EMPTY_AREA,
        FLAG_CHANGED,
        HIT_MINE,
        WON
    }

    public static class HintResult {
        public final int row;
        public final int column;
        public final boolean shouldPlaceFlag;
        public final String explanation;

        public HintResult(int row, int column, boolean shouldPlaceFlag, String explanation) {
            this.row = row;
            this.column = column;
            this.shouldPlaceFlag = shouldPlaceFlag;
            this.explanation = explanation;
        }
    }

    static class BoardSnapshot {
        final char[][] visibleBoardCopy;
        final int remainingSafeCellsCopy;
        final int placedFlagCountCopy;

        BoardSnapshot(char[][] visibleBoardCopy, int remainingSafeCellsCopy, int placedFlagCountCopy) {
            this.visibleBoardCopy = visibleBoardCopy;
            this.remainingSafeCellsCopy = remainingSafeCellsCopy;
            this.placedFlagCountCopy = placedFlagCountCopy;
        }
    }

    private static class NumberConstraint {
        final int row;
        final int column;
        final int remainingMines;
        final Set<Integer> hiddenNeighborIndices;

        NumberConstraint(int row, int column, int remainingMines, Set<Integer> hiddenNeighborIndices) {
            this.row = row;
            this.column = column;
            this.remainingMines = remainingMines;
            this.hiddenNeighborIndices = hiddenNeighborIndices;
        }
    }

    public static final int MINE_VALUE = -1;
    public static final char CELL_HIDDEN = '*';
    public static final char CELL_EMPTY = '_';
    public static final char CELL_FLAG = '!';
    public static final char CELL_QUESTION = '?';
    public static final char CELL_MINE = 'X';
    public static final char CELL_TRIGGERED_MINE = '@';
    public static final char CELL_WRONG_FLAG = '/';
    public static final int MAX_UNDOS_PER_GAME = 10;

    public static final int[] ROW_OFFSETS = {-1, -1, -1, 0, 0, 1, 1, 1};
    public static final int[] COLUMN_OFFSETS = {-1, 0, 1, -1, 1, -1, 0, 1};

    public Difficulty currentDifficulty = Difficulty.EASY;
    public ChordMode chordMode = ChordMode.SINGLE_CLICK;

    public int[][] mineAndNumberBoard;
    public char[][] visibleBoard;
    public int rowCount;
    public int columnCount;
    public int totalMines;
    public int remainingSafeCells;
    public int placedFlagCount;
    public int remainingUndos;

    public boolean isFirstClick;
    public boolean isGameWon;
    public boolean isGameLost;
    public boolean isAwaitingMineDecision;
    public int triggeredMineRow;
    public int triggeredMineColumn;

    public final Stack<BoardSnapshot> undoHistory = new Stack<>();
    public final Random randomGenerator = new Random();

    public void startNewGame(Difficulty difficulty) {
        currentDifficulty = difficulty;
        rowCount = difficulty.rows;
        columnCount = difficulty.columns;
        totalMines = difficulty.totalMines;

        mineAndNumberBoard = new int[rowCount][columnCount];
        visibleBoard = new char[rowCount][columnCount];

        for (int row = 0; row < rowCount; row++) {
            for (int column = 0; column < columnCount; column++) {
                mineAndNumberBoard[row][column] = 0;
                visibleBoard[row][column] = CELL_HIDDEN;
            }
        }

        remainingSafeCells = rowCount * columnCount - totalMines;
        placedFlagCount = 0;
        remainingUndos = MAX_UNDOS_PER_GAME;

        isFirstClick = true;
        isGameWon = false;
        isGameLost = false;
        isAwaitingMineDecision = false;
        triggeredMineRow = -1;
        triggeredMineColumn = -1;
        undoHistory.clear();
    }

    public void placeMinesAvoidingSafeZone(int safeRow, int safeColumn) {
        int placedMines = 0;
        while (placedMines < totalMines) {
            int candidateRow = randomGenerator.nextInt(rowCount);
            int candidateColumn = randomGenerator.nextInt(columnCount);

            if (Math.abs(candidateRow - safeRow) <= 1 && Math.abs(candidateColumn - safeColumn) <= 1) {
                continue;
            }
            if (mineAndNumberBoard[candidateRow][candidateColumn] == MINE_VALUE) {
                continue;
            }

            mineAndNumberBoard[candidateRow][candidateColumn] = MINE_VALUE;
            placedMines++;

            for (int direction = 0; direction < 8; direction++) {
                int neighborRow = candidateRow + ROW_OFFSETS[direction];
                int neighborColumn = candidateColumn + COLUMN_OFFSETS[direction];
                if (isInsideBoard(neighborRow, neighborColumn)
                        && mineAndNumberBoard[neighborRow][neighborColumn] != MINE_VALUE) {
                    mineAndNumberBoard[neighborRow][neighborColumn]++;
                }
            }
        }
    }

    public ActionOutcome openCell(int row, int column) {
        if (isGameWon || isGameLost || isAwaitingMineDecision) {
            return ActionOutcome.NONE;
        }
        if (!isInsideBoard(row, column) || !isUnopenedAndUnflagged(row, column)) {
            return ActionOutcome.NONE;
        }

        undoHistory.push(new BoardSnapshot(copyVisibleBoard(), remainingSafeCells, placedFlagCount));

        if (isFirstClick) {
            placeMinesAvoidingSafeZone(row, column);
            isFirstClick = false;
        }

        int cellValue = mineAndNumberBoard[row][column];
        if (cellValue == MINE_VALUE) {
            handleMineHit(row, column);
            return ActionOutcome.HIT_MINE;
        }

        if (cellValue == 0) {
            floodFillEmptyCells(row, column);
            if (remainingSafeCells == 0) {
                finishGameWon();
                return ActionOutcome.WON;
            }
            return ActionOutcome.REVEALED_EMPTY_AREA;
        }

        visibleBoard[row][column] = (char) ('0' + cellValue);
        remainingSafeCells--;
        if (remainingSafeCells == 0) {
            finishGameWon();
            return ActionOutcome.WON;
        }
        return ActionOutcome.REVEALED_NUMBER;
    }

    public ActionOutcome toggleFlag(int row, int column) {
        if (isGameWon || isGameLost || isAwaitingMineDecision || !isInsideBoard(row, column)) {
            return ActionOutcome.NONE;
        }

        char currentCell = visibleBoard[row][column];
        if (currentCell == CELL_HIDDEN) {
            BoardSnapshot snapshotBeforeFlag = null;
            if (chordMode == ChordMode.AUTO) {
                snapshotBeforeFlag = new BoardSnapshot(copyVisibleBoard(), remainingSafeCells, placedFlagCount);
            }

            visibleBoard[row][column] = CELL_FLAG;
            placedFlagCount++;

            if (chordMode == ChordMode.AUTO && snapshotBeforeFlag != null) {
                ActionOutcome autoOutcome = tryAutoChordAroundFlag(row, column, snapshotBeforeFlag);
                if (autoOutcome != ActionOutcome.NONE) {
                    return autoOutcome;
                }
            }
            return ActionOutcome.FLAG_CHANGED;
        }

        if (currentCell == CELL_FLAG) {
            visibleBoard[row][column] = CELL_QUESTION;
            placedFlagCount--;
            return ActionOutcome.FLAG_CHANGED;
        }

        if (currentCell == CELL_QUESTION) {
            visibleBoard[row][column] = CELL_HIDDEN;
            return ActionOutcome.FLAG_CHANGED;
        }

        return ActionOutcome.NONE;
    }

    public ActionOutcome chordCell(int row, int column) {
        if (isGameWon || isGameLost || isAwaitingMineDecision || !isInsideBoard(row, column)) {
            return ActionOutcome.NONE;
        }
        if (!isRevealedNumber(row, column)) {
            return ActionOutcome.NONE;
        }

        int requiredFlagCount = mineAndNumberBoard[row][column];
        if (countAdjacentFlags(row, column) != requiredFlagCount) {
            return ActionOutcome.NONE;
        }

        List<int[]> targets = collectAdjacentUnopenedUnflaggedCells(row, column);
        if (targets.isEmpty()) {
            return ActionOutcome.NONE;
        }

        undoHistory.push(new BoardSnapshot(copyVisibleBoard(), remainingSafeCells, placedFlagCount));
        return revealTargetCells(targets);
    }

    private ActionOutcome tryAutoChordAroundFlag(int flagRow, int flagColumn, BoardSnapshot snapshotBeforeFlag) {
        List<int[]> targetsToOpen = new ArrayList<>();
        Set<Integer> seenTargetIndices = new HashSet<>();

        for (int direction = 0; direction < 8; direction++) {
            int neighborRow = flagRow + ROW_OFFSETS[direction];
            int neighborColumn = flagColumn + COLUMN_OFFSETS[direction];

            if (!isInsideBoard(neighborRow, neighborColumn) || !isRevealedNumber(neighborRow, neighborColumn)) {
                continue;
            }
            int clueValue = visibleBoard[neighborRow][neighborColumn] - '0';
            if (countAdjacentFlags(neighborRow, neighborColumn) != clueValue) {
                continue;
            }

            List<int[]> neighborTargets = collectAdjacentUnopenedUnflaggedCells(neighborRow, neighborColumn);
            for (int[] target : neighborTargets) {
                int flatIndex = target[0] * columnCount + target[1];
                if (seenTargetIndices.add(flatIndex)) {
                    targetsToOpen.add(target);
                }
            }
        }

        if (targetsToOpen.isEmpty()) {
            return ActionOutcome.NONE;
        }

        undoHistory.push(snapshotBeforeFlag);
        return revealTargetCells(targetsToOpen);
    }

    private ActionOutcome revealTargetCells(List<int[]> targets) {
        boolean openedEmptyArea = false;

        for (int[] target : targets) {
            int targetRow = target[0];
            int targetColumn = target[1];
            if (!isUnopenedAndUnflagged(targetRow, targetColumn)) {
                continue;
            }

            int cellValue = mineAndNumberBoard[targetRow][targetColumn];
            if (cellValue == MINE_VALUE) {
                handleMineHit(targetRow, targetColumn);
                return ActionOutcome.HIT_MINE;
            }

            if (cellValue == 0) {
                floodFillEmptyCells(targetRow, targetColumn);
                openedEmptyArea = true;
            } else {
                visibleBoard[targetRow][targetColumn] = (char) ('0' + cellValue);
                remainingSafeCells--;
            }
        }

        if (remainingSafeCells == 0) {
            finishGameWon();
            return ActionOutcome.WON;
        }
        return openedEmptyArea ? ActionOutcome.REVEALED_EMPTY_AREA : ActionOutcome.REVEALED_NUMBER;
    }

    private void floodFillEmptyCells(int startRow, int startColumn) {
        Stack<int[]> cellStack = new Stack<>();
        cellStack.push(new int[]{startRow, startColumn});
        visibleBoard[startRow][startColumn] = CELL_EMPTY;
        remainingSafeCells--;

        while (!cellStack.isEmpty()) {
            int[] currentCell = cellStack.pop();
            int currentRow = currentCell[0];
            int currentColumn = currentCell[1];

            for (int direction = 0; direction < 8; direction++) {
                int neighborRow = currentRow + ROW_OFFSETS[direction];
                int neighborColumn = currentColumn + COLUMN_OFFSETS[direction];

                if (!isInsideBoard(neighborRow, neighborColumn)
                        || !isUnopenedAndUnflagged(neighborRow, neighborColumn)) {
                    continue;
                }

                int neighborValue = mineAndNumberBoard[neighborRow][neighborColumn];
                if (neighborValue == 0) {
                    visibleBoard[neighborRow][neighborColumn] = CELL_EMPTY;
                    remainingSafeCells--;
                    cellStack.push(new int[]{neighborRow, neighborColumn});
                } else if (neighborValue > 0) {
                    visibleBoard[neighborRow][neighborColumn] = (char) ('0' + neighborValue);
                    remainingSafeCells--;
                }
            }
        }
    }

    private void handleMineHit(int mineRow, int mineColumn) {
        triggeredMineRow = mineRow;
        triggeredMineColumn = mineColumn;
        visibleBoard[mineRow][mineColumn] = CELL_TRIGGERED_MINE;

        if (remainingUndos > 0 && !undoHistory.isEmpty()) {
            isAwaitingMineDecision = true;
        } else {
            confirmGameOver();
        }
    }

    public void confirmGameOver() {
        isAwaitingMineDecision = false;
        isGameLost = true;

        for (int row = 0; row < rowCount; row++) {
            for (int column = 0; column < columnCount; column++) {
                if (row == triggeredMineRow && column == triggeredMineColumn) {
                    visibleBoard[row][column] = CELL_TRIGGERED_MINE;
                } else if (mineAndNumberBoard[row][column] == MINE_VALUE && visibleBoard[row][column] != CELL_FLAG) {
                    visibleBoard[row][column] = CELL_MINE;
                } else if (mineAndNumberBoard[row][column] != MINE_VALUE && visibleBoard[row][column] == CELL_FLAG) {
                    visibleBoard[row][column] = CELL_WRONG_FLAG;
                }
            }
        }
    }

    private void finishGameWon() {
        isGameWon = true;
        for (int row = 0; row < rowCount; row++) {
            for (int column = 0; column < columnCount; column++) {
                if (mineAndNumberBoard[row][column] == MINE_VALUE) {
                    visibleBoard[row][column] = CELL_FLAG;
                }
            }
        }
        placedFlagCount = totalMines;
    }

    public boolean canUndo() {
        return !isGameWon && !isGameLost && remainingUndos > 0 && !undoHistory.isEmpty();
    }

    public boolean undoLastMove() {
        if (!canUndo()) {
            return false;
        }

        BoardSnapshot previousSnapshot = undoHistory.pop();
        visibleBoard = previousSnapshot.visibleBoardCopy;
        remainingSafeCells = previousSnapshot.remainingSafeCellsCopy;
        placedFlagCount = previousSnapshot.placedFlagCountCopy;
        remainingUndos--;

        isAwaitingMineDecision = false;
        triggeredMineRow = -1;
        triggeredMineColumn = -1;
        return true;
    }

    public int getRemainingMinesDisplay() {
        return totalMines - placedFlagCount;
    }

    public HintResult findLogicalHint() {
        if (isGameWon || isGameLost || isAwaitingMineDecision) {
            return null;
        }
        if (isFirstClick) {
            return new HintResult(rowCount / 2, columnCount / 2, false,
                    "First click is always safe! Try the center cell.");
        }

        List<NumberConstraint> activeConstraints = new ArrayList<>();

        for (int row = 0; row < rowCount; row++) {
            for (int column = 0; column < columnCount; column++) {
                if (!isRevealedNumber(row, column)) {
                    continue;
                }

                int clueValue = visibleBoard[row][column] - '0';
                int adjacentFlags = countAdjacentFlags(row, column);
                List<int[]> unopenedNeighbors = collectAdjacentUnopenedUnflaggedCells(row, column);
                int remainingMines = clueValue - adjacentFlags;

                if (unopenedNeighbors.isEmpty() || remainingMines < 0 || remainingMines > unopenedNeighbors.size()) {
                    continue;
                }

                if (remainingMines == 0) {
                    int[] safeCell = unopenedNeighbors.get(0);
                    return new HintResult(safeCell[0], safeCell[1], false,
                            "Safe! (" + (row + 1) + "," + (column + 1) + ") already has " + clueValue + " flag(s).");
                }

                if (remainingMines == unopenedNeighbors.size()) {
                    int[] mineCell = unopenedNeighbors.get(0);
                    return new HintResult(mineCell[0], mineCell[1], true,
                            "Mine! (" + (row + 1) + "," + (column + 1) + ") needs " + remainingMines + " more flag(s).");
                }

                Set<Integer> hiddenIndexSet = new HashSet<>();
                for (int[] neighbor : unopenedNeighbors) {
                    hiddenIndexSet.add(neighbor[0] * columnCount + neighbor[1]);
                }
                activeConstraints.add(new NumberConstraint(row, column, remainingMines, hiddenIndexSet));
            }
        }

        for (int firstIndex = 0; firstIndex < activeConstraints.size(); firstIndex++) {
            NumberConstraint smaller = activeConstraints.get(firstIndex);
            for (int secondIndex = 0; secondIndex < activeConstraints.size(); secondIndex++) {
                if (firstIndex == secondIndex) {
                    continue;
                }
                NumberConstraint larger = activeConstraints.get(secondIndex);

                if (Math.abs(smaller.row - larger.row) > 2 || Math.abs(smaller.column - larger.column) > 2) {
                    continue;
                }
                if (smaller.hiddenNeighborIndices.size() >= larger.hiddenNeighborIndices.size()) {
                    continue;
                }
                if (!larger.hiddenNeighborIndices.containsAll(smaller.hiddenNeighborIndices)) {
                    continue;
                }

                Set<Integer> differenceIndices = new HashSet<>(larger.hiddenNeighborIndices);
                differenceIndices.removeAll(smaller.hiddenNeighborIndices);
                int minesInDifference = larger.remainingMines - smaller.remainingMines;

                if (minesInDifference == 0) {
                    int targetIndex = differenceIndices.iterator().next();
                    int targetRow = targetIndex / columnCount;
                    int targetColumn = targetIndex % columnCount;
                    return new HintResult(targetRow, targetColumn, false,
                            "Safe (subset)! Comparing (" + (smaller.row + 1) + "," + (smaller.column + 1)
                                    + ") & (" + (larger.row + 1) + "," + (larger.column + 1) + ").");
                }

                if (minesInDifference == differenceIndices.size()) {
                    int targetIndex = differenceIndices.iterator().next();
                    int targetRow = targetIndex / columnCount;
                    int targetColumn = targetIndex % columnCount;
                    return new HintResult(targetRow, targetColumn, true,
                            "Mine (subset)! Comparing (" + (smaller.row + 1) + "," + (smaller.column + 1)
                                    + ") & (" + (larger.row + 1) + "," + (larger.column + 1) + ").");
                }
            }
        }

        return null;
    }

    public char[][] copyVisibleBoard() {
        char[][] copy = new char[rowCount][columnCount];
        for (int row = 0; row < rowCount; row++) {
            for (int column = 0; column < columnCount; column++) {
                copy[row][column] = visibleBoard[row][column];
            }
        }
        return copy;
    }

    public boolean isInsideBoard(int row, int column) {
        return row >= 0 && row < rowCount && column >= 0 && column < columnCount;
    }

    public boolean isRevealedNumber(int row, int column) {
        char cell = visibleBoard[row][column];
        return cell >= '1' && cell <= '8';
    }

    public boolean isUnopenedAndUnflagged(int row, int column) {
        char cell = visibleBoard[row][column];
        return cell == CELL_HIDDEN || cell == CELL_QUESTION;
    }

    public int countAdjacentFlags(int row, int column) {
        int flagCount = 0;
        for (int direction = 0; direction < 8; direction++) {
            int neighborRow = row + ROW_OFFSETS[direction];
            int neighborColumn = column + COLUMN_OFFSETS[direction];
            if (isInsideBoard(neighborRow, neighborColumn)
                    && visibleBoard[neighborRow][neighborColumn] == CELL_FLAG) {
                flagCount++;
            }
        }
        return flagCount;
    }

    private List<int[]> collectAdjacentUnopenedUnflaggedCells(int row, int column) {
        List<int[]> neighbors = new ArrayList<>();
        for (int direction = 0; direction < 8; direction++) {
            int neighborRow = row + ROW_OFFSETS[direction];
            int neighborColumn = column + COLUMN_OFFSETS[direction];
            if (isInsideBoard(neighborRow, neighborColumn)
                    && isUnopenedAndUnflagged(neighborRow, neighborColumn)) {
                neighbors.add(new int[]{neighborRow, neighborColumn});
            }
        }
        return neighbors;
    }

    public void startCustomGame(int size, int mineCount) {
        rowCount = columnCount = size;
        totalMines = mineCount;

        mineAndNumberBoard = new int[rowCount][columnCount];
        visibleBoard = new char[rowCount][columnCount];
        for (int r = 0; r < rowCount; r++) {
            Arrays.fill(mineAndNumberBoard[r], 0);
            Arrays.fill(visibleBoard[r], CELL_HIDDEN);
        }

        remainingSafeCells = rowCount * columnCount - totalMines;
        placedFlagCount = 0;
        remainingUndos = MAX_UNDOS_PER_GAME;
        isFirstClick = true;
        isGameWon = false;
        isGameLost = false;
        isAwaitingMineDecision = false;
        triggeredMineRow = -1;
        triggeredMineColumn = -1;
        undoHistory.clear();
    }
}
