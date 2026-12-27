package com.powertoolclassic.client.mui;

import java.util.Collections;
import java.util.List;

import net.minecraft.util.ChatAllowedCharacters;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class TextLines {

    private final int maxLines, maxLineLength;
    private final List<String> lines = new ObjectArrayList<>();
    private int caretLine, caretColumn, anchorLine, anchorColumn;

    public TextLines(int maxLines, int maxLineLength) {
        this.maxLines = Math.max(1, maxLines);
        this.maxLineLength = Math.max(1, maxLineLength);
        lines.add("");
    }

    public void setText(List<String> text) {
        lines.clear();
        for (String line : text) {
            if (lines.size() < maxLines)
                lines.add(clip(ChatAllowedCharacters.filerAllowedCharacters(line), maxLineLength));
        }
        if (lines.isEmpty()) lines.add("");
        caretLine = lines.size() - 1;
        caretColumn = lines.get(caretLine)
            .length();
        setAnchor();
    }

    public List<String> getLines() {
        return Collections.unmodifiableList(lines);
    }

    public int size() {
        return lines.size();
    }

    public String get(int line) {
        return lines.get(line);
    }

    public int getMaxLines() {
        return maxLines;
    }

    public int getCaretLine() {
        return caretLine;
    }

    public int getCaretColumn() {
        return caretColumn;
    }

    public int getSelectionStartLine() {
        return isCaretFirst() ? caretLine : anchorLine;
    }

    public int getSelectionStartColumn() {
        return isCaretFirst() ? caretColumn : anchorColumn;
    }

    public int getSelectionEndLine() {
        return isCaretFirst() ? anchorLine : caretLine;
    }

    public int getSelectionEndColumn() {
        return isCaretFirst() ? anchorColumn : caretColumn;
    }

    public boolean hasSelection() {
        return caretLine != anchorLine || caretColumn != anchorColumn;
    }

    public void selectAll() {
        anchorLine = 0;
        anchorColumn = 0;
        caretLine = lines.size() - 1;
        caretColumn = lines.get(caretLine)
            .length();
    }

    public boolean typed(String text) {
        final StringBuilder allowed = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            final char c = text.charAt(i);
            if (ChatAllowedCharacters.isAllowedCharacter(c)) allowed.append(c);
        }
        if (allowed.length() == 0) return false;
        insert(allowed.toString());
        return true;
    }

    // Takes the place of the selection.
    public void insert(String raw) {
        final String normalized = raw.replace("\r\n", "\n")
            .replace('\r', '\n');
        final List<String> pieces = new ObjectArrayList<>(normalized.split("\n", -1));
        for (int i = 0; i < pieces.size(); i++) {
            pieces.set(i, ChatAllowedCharacters.filerAllowedCharacters(pieces.get(i)));
        }
        final int startLine = getSelectionStartLine(), endLine = getSelectionEndLine();
        final String before = lines.get(startLine)
            .substring(0, getSelectionStartColumn());
        final String after = lines.get(endLine)
            .substring(getSelectionEndColumn());
        for (int i = endLine; i > startLine; i--) lines.remove(i);
        caretLine = startLine;
        final int extraLines = maxLines - lines.size();
        while (pieces.size() - 1 > extraLines) pieces.remove(pieces.size() - 1);
        if (pieces.size() == 1) {
            // As with backspace, two ends too long for one line stay on two.
            final boolean joined = before.length() + after.length() <= maxLineLength;
            final int taken = before.length() + (joined ? after.length() : 0);
            final String first = before + clip(pieces.get(0), maxLineLength - taken);
            lines.set(caretLine, joined ? first + after : first);
            if (!joined) lines.add(caretLine + 1, after);
            caretColumn = first.length();
        } else {
            lines.set(caretLine, clip(before + pieces.get(0), maxLineLength));
            for (int i = 1; i < pieces.size() - 1; i++) {
                lines.add(caretLine + i, clip(pieces.get(i), maxLineLength));
            }
            final String last = clip(pieces.get(pieces.size() - 1), maxLineLength - after.length());
            caretLine += pieces.size() - 1;
            lines.add(caretLine, last + after);
            caretColumn = last.length();
        }
        setAnchor();
    }

    public boolean backspace() {
        if (deleteSelection()) return true;
        final String line = lines.get(caretLine);
        if (caretColumn > 0) {
            lines.set(caretLine, line.substring(0, caretColumn - 1) + line.substring(caretColumn));
            caretColumn--;
        } else if (caretLine > 0) {
            final String previous = lines.get(caretLine - 1);
            if (previous.length() + line.length() > maxLineLength) return false;
            lines.set(caretLine - 1, previous + line);
            lines.remove(caretLine);
            caretLine--;
            caretColumn = previous.length();
        } else {
            return false;
        }
        setAnchor();
        return true;
    }

    public boolean deleteForward() {
        if (deleteSelection()) return true;
        final String line = lines.get(caretLine);
        if (caretColumn < line.length()) {
            lines.set(caretLine, line.substring(0, caretColumn) + line.substring(caretColumn + 1));
        } else if (caretLine < lines.size() - 1) {
            final String next = lines.get(caretLine + 1);
            if (line.length() + next.length() > maxLineLength) return false;
            lines.set(caretLine, line + next);
            lines.remove(caretLine + 1);
        } else {
            return false;
        }
        return true;
    }

    public boolean deleteSelection() {
        if (!hasSelection()) return false;
        insert("");
        return true;
    }

    public String selectedText() {
        final int startLine = getSelectionStartLine(), startColumn = getSelectionStartColumn();
        final int endLine = getSelectionEndLine(), endColumn = getSelectionEndColumn();
        if (startLine == endLine) return lines.get(startLine)
            .substring(startColumn, endColumn);
        final StringBuilder builder = new StringBuilder(
            lines.get(startLine)
                .substring(startColumn));
        for (int i = startLine + 1; i < endLine; i++) builder.append('\n')
            .append(lines.get(i));
        return builder.append('\n')
            .append(
                lines.get(endLine)
                    .substring(0, endColumn))
            .toString();
    }

    public void moveHorizontally(int direction, boolean extendSelection) {
        if (!extendSelection && hasSelection()) {
            final boolean toStart = direction < 0;
            moveCaret(
                toStart ? getSelectionStartLine() : getSelectionEndLine(),
                toStart ? getSelectionStartColumn() : getSelectionEndColumn(),
                false);
            return;
        }
        int line = caretLine, column = caretColumn + direction;
        if (column < 0 && line > 0) {
            line--;
            column = Integer.MAX_VALUE;
        } else if (column > lines.get(line)
            .length() && line < lines.size() - 1) {
                line++;
                column = 0;
            }
        moveCaret(line, column, extendSelection);
    }

    public void moveCaret(int line, int column, boolean extendSelection) {
        caretLine = Math.max(0, Math.min(lines.size() - 1, line));
        caretColumn = Math.max(
            0,
            Math.min(
                lines.get(caretLine)
                    .length(),
                column));
        if (!extendSelection) setAnchor();
    }

    public void setAnchor() {
        anchorLine = caretLine;
        anchorColumn = caretColumn;
    }

    private boolean isCaretFirst() {
        return caretLine < anchorLine || caretLine == anchorLine && caretColumn < anchorColumn;
    }

    private static String clip(String text, int length) {
        return text.length() <= length ? text : text.substring(0, Math.max(0, length));
    }
}
