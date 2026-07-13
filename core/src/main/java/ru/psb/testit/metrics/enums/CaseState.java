package ru.psb.testit.metrics.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum CaseState {
    AUTOMATED("Автоматизированный", true),
    MANUAL("Ручной", false);

    private final String name;
    private final boolean value;

    public static CaseState get(boolean isAutomated) {
        return isAutomated ? AUTOMATED : MANUAL;
    }
}
