package ru.psb.testit.metrics.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ResultStatus {
    Failed("Провален"),
    InProgress("В процессе"),
    Passed("Успешен"),
    NoResults("Ожидает"),
    Blocked("Заблокирован"),
    Skipped("Пропущен");

    private final String name;
}
