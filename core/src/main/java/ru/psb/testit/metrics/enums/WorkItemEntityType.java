package ru.psb.testit.metrics.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum WorkItemEntityType {
    SHARED("SharedSteps"),
    CASE("TestCases"),
    CHECK_LIST("CheckLists");

    private final String name;

    public String getDesc() {
        return getName();
    }
}
