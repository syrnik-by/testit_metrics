package ru.psb.testit.metrics.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum MetricsMode {
    PROJECT("В разрезе проектов"),
    PLAN("В разрезе тест-планов"),
    PROJECT_EXT("В разрезе проектов с доп высчетом");
    private final String name;

    public String getDesc() {
        return getName();
    }
}
