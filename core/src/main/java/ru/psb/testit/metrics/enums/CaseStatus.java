package ru.psb.testit.metrics.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum CaseStatus {
    NeedsWork("Требует доработки"),
    NotReady("Не готов"),
    Ready("Готов");

    @Getter
    private final String key;
}
