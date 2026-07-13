package ru.psb.testit.metrics.models;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import ru.psb.testit.metrics.enums.AutomationStatuses;
import ru.psb.testit.metrics.enums.TestType;

@Data
@Builder(toBuilder = true)
@AllArgsConstructor
@NoArgsConstructor
public class TestCaseStates {
    UUID id;

    List<DateState> states = new ArrayList<>() {};

    @AllArgsConstructor
    @Data
    public static class DateState {
        OffsetDateTime date;
        AutomationStatuses automationStatus;
        TestType testType;
        String state;
        String scenarioState;
        boolean isAutomated;
    }
}
