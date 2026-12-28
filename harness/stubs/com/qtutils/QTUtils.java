package com.qtutils;

//Stands in for the mod's own class, which needs the game. Keeps quiet
public final class QTUtils {

    public static final class Log {
        public void info(String text, Object... values) {
        }

        public void warn(String text, Object... values) {
        }
    }

    public static final Log LOGGER = new Log();
}
