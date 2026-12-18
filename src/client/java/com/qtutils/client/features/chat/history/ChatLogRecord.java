package com.qtutils.client.features.chat.history;

/**
 * One saved chat entry. No game code, so it can be tested outside Minecraft.
 *
 * @param time the epoch milliseconds when the entry was saved
 * @param kind what the entry is
 * @param text the plain text of the message, without any formatting
 * @param json the styled message as JSON, empty when only the plain text is known
 */
public record ChatLogRecord(long time, Kind kind, String text, String json) {

    /**
     * What a saved entry is.
     */
    public enum Kind {
        //A message that reached the chat window
        VISIBLE('v'),
        //A message another mod removed before it was shown
        HIDDEN('h'),
        //A line the player typed, a message or a command
        SENT('s');

        private final char code;

        Kind(char code) {
            this.code = code;
        }

        /**
         * Returns the one-letter code saved in the log.
         *
         * @return the code
         */
        public char code() {
            return code;
        }

        /**
         * Finds the kind for a saved code.
         *
         * @param code the code
         * @return the kind, or {@code null} if the code is unknown
         */
        public static Kind fromCode(char code) {
            for (Kind kind : values()) {
                if (kind.code == code) return kind;
            }
            return null;
        }
    }
}
