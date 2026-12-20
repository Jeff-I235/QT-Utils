package com.qtutils.client.features.chat.history;

import java.util.Locale;

/**
 * Turns a {@link ChatLogRecord} into one line of text and back. The line is a small JSON object:
 * {@code {"t":123,"k":"v","x":"plain text","j":"styled json"}}. The styled JSON is kept as an
 * escaped string, so this class needs no JSON library. A line that cannot be read gives
 * {@code null} rather than an error, so one damaged line never hides the rest of a file.
 */
public final class ChatLogCodec {

    private ChatLogCodec() {
    }

    /**
     * Writes a record as one line, without a line break at the end.
     *
     * @param record the record
     * @return the line
     */
    public static String encode(ChatLogRecord record) {
        StringBuilder line = new StringBuilder(64 + record.text().length() + record.json().length());
        line.append("{\"t\":").append(record.time());
        line.append(",\"k\":\"").append(record.kind().code()).append('"');
        line.append(",\"x\":");
        appendString(line, record.text());
        if (!record.json().isEmpty()) {
            line.append(",\"j\":");
            appendString(line, record.json());
        }
        line.append('}');
        return line.toString();
    }

    /**
     * Reads one line written by {@link #encode}.
     *
     * @param line the line
     * @return the record, or {@code null} if the line is damaged
     */
    public static ChatLogRecord decode(String line) {
        if (line == null) return null;
        Reader reader = new Reader(line);
        try {
            reader.skipSpaces();
            reader.expect('{');
            long time = -1;
            ChatLogRecord.Kind kind = null;
            String text = "";
            String json = "";
            boolean first = true;
            while (true) {
                reader.skipSpaces();
                if (reader.peek() == '}') break;
                if (!first) {
                    reader.expect(',');
                    reader.skipSpaces();
                }
                first = false;
                String key = reader.readString();
                reader.skipSpaces();
                reader.expect(':');
                reader.skipSpaces();
                switch (key) {
                    case "t" -> time = reader.readNumber();
                    case "k" -> {
                        String code = reader.readString();
                        if (code.length() == 1) kind = ChatLogRecord.Kind.fromCode(code.charAt(0));
                    }
                    case "x" -> text = reader.readString();
                    case "j" -> json = reader.readString();
                    default -> reader.skipValue();
                }
            }
            if (time < 0 || kind == null) return null;
            return new ChatLogRecord(time, kind, text, json);
        } catch (IllegalStateException e) {
            return null;
        }
    }

    /**
     * Appends a quoted, escaped string.
     *
     * @param out  where to write
     * @param text the text
     */
    private static void appendString(StringBuilder out, String text) {
        out.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }

    /**
     * A reader over one line. Any surprise throws {@link IllegalStateException}, which
     * {@link #decode} turns into {@code null}.
     */
    private static final class Reader {

        private final String text;
        private int pos;

        Reader(String text) {
            this.text = text;
        }

        char peek() {
            if (pos >= text.length()) throw new IllegalStateException("end of line");
            return text.charAt(pos);
        }

        void skipSpaces() {
            while (pos < text.length() && text.charAt(pos) == ' ') pos++;
        }

        void expect(char c) {
            if (peek() != c) throw new IllegalStateException("expected " + c);
            pos++;
        }

        long readNumber() {
            int start = pos;
            while (pos < text.length() && Character.isDigit(text.charAt(pos))) pos++;
            if (start == pos) throw new IllegalStateException("number expected");
            try {
                return Long.parseLong(text.substring(start, pos));
            } catch (NumberFormatException e) {
                throw new IllegalStateException("bad number", e);
            }
        }

        String readString() {
            expect('"');
            StringBuilder out = new StringBuilder();
            while (true) {
                char c = peek();
                pos++;
                if (c == '"') return out.toString();
                if (c != '\\') {
                    out.append(c);
                    continue;
                }
                char escaped = peek();
                pos++;
                switch (escaped) {
                    case '"' -> out.append('"');
                    case '\\' -> out.append('\\');
                    case '/' -> out.append('/');
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case 'b' -> out.append('\b');
                    case 'f' -> out.append('\f');
                    case 'u' -> {
                        if (pos + 4 > text.length()) throw new IllegalStateException("short escape");
                        try {
                            out.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                        } catch (NumberFormatException e) {
                            throw new IllegalStateException("bad escape", e);
                        }
                        pos += 4;
                    }
                    default -> throw new IllegalStateException("bad escape");
                }
            }
        }

        void skipValue() {
            if (peek() == '"') {
                readString();
            } else {
                while (pos < text.length() && text.charAt(pos) != ',' && text.charAt(pos) != '}') pos++;
            }
        }
    }
}
