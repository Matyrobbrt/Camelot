package net.neoforged.camelot.module.scripting.engine.impl;

public class IndentingWriter {
    private final StringBuilder sb = new StringBuilder();
    private int indentLevel = 0;
    private final int spacesPerIndent;
    private boolean atLineStart = true;

    public IndentingWriter(int spacesPerIndent) {
        if (spacesPerIndent < 0) {
            throw new IllegalArgumentException("spacesPerIndent must be >= 0");
        }
        this.spacesPerIndent = spacesPerIndent;
    }

    public IndentingWriter() {
        this(4);
    }

    public IndentingWriter indent() {
        indentLevel++;
        return this;
    }

    public IndentingWriter outdent() {
        if (indentLevel > 0) {
            indentLevel--;
        }
        return this;
    }

    private void writeIndentIfNeeded() {
        if (atLineStart) {
            int totalSpaces = indentLevel * spacesPerIndent;
            sb.append(" ".repeat(Math.max(0, totalSpaces)));
            atLineStart = false;
        }
    }

    public IndentingWriter append(String text) {
        if (text == null) return this;

        int len = text.length();
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (atLineStart) {
                writeIndentIfNeeded();
            }
            sb.append(c);
            if (c == '\n') {
                atLineStart = true;
            }
        }
        return this;
    }

    public IndentingWriter appendln(String text) {
        append(text + '\n');
        return this;
    }

    @Override
    public String toString() {
        return sb.toString();
    }
}

