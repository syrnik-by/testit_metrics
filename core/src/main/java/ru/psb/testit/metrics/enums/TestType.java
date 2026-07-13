package ru.psb.testit.metrics.enums;

import java.util.Arrays;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum TestType {
    REGRESS("Регрессионный"),
    EXCLUDED("Исключен из тестовой модели"),
    FUNCTIONAL("Функциональный"),
    INTEGRATION("Интеграционный"),
    SMOKE("Smoke");

    private final String name;

    public String getDesc() {
        return getName().concat(" (Тип)");
    }

    public static TestType find(String value) {
        return Arrays.stream(TestType.values())
                .filter(x -> x.getName().equals(value))
                .findFirst()
                .orElse(FUNCTIONAL);
    }
}
