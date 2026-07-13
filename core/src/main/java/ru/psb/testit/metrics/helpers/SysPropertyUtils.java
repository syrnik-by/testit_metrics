package ru.psb.testit.metrics.helpers;

import java.util.NoSuchElementException;
import java.util.Optional;

public class SysPropertyUtils {
    public static String getProperty(String property, String defaultValue) {
        return Optional.ofNullable(System.getProperty(property))
                .orElse(Optional.ofNullable(System.getenv(property)).orElse(defaultValue));
    }

    public static String getProperty(String property) {
        return Optional.ofNullable(System.getProperty(property)).orElseGet(() -> Optional.ofNullable(
                        System.getenv(property))
                .orElseThrow(() -> new NoSuchElementException("Не нашлась переменная в окружении :".concat(property))));
    }

    public static Boolean getBoolean(String property, String defaultValue) {
        return Boolean.valueOf(Optional.ofNullable(System.getProperty(property))
                .orElse(Optional.ofNullable(System.getenv(property)).orElse(defaultValue)));
    }

    public static Integer getInteger(String property, String defaultValue) {
        return Integer.valueOf(Optional.ofNullable(System.getProperty(property))
                .orElse(Optional.ofNullable(System.getenv(property)).orElse(defaultValue)));
    }
}
