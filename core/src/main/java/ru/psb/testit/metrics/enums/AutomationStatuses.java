package ru.psb.testit.metrics.enums;

import java.util.Arrays;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum AutomationStatuses {
    NO_NEED("Не требует автоматизации"),
    BLOCKED("Автоматизация заблокирована"),
    NEED("Требует автоматизации"),
    PASSED_TO("Передан на автоматизацию"),
    ON_AUTO("На автоматизации"),

    TO_UPDATE("Требует актуализации"),
    AUTOMATED("Автоматизирован"),
    OTHER("Другие статусы");

    private final String name;

    public static AutomationStatuses find(String value) {
        return Arrays.stream(AutomationStatuses.values())
                .filter(x -> x.getName().equals(value))
                .findFirst()
                .orElse(OTHER);
    }
}
