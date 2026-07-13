package ru.psb.testit.metrics.models;

import java.time.OffsetDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import ru.psb.testit.client.model.TestResultHistoryReportModel;
import ru.psb.testit.client.model.WorkItemShortModel;
import ru.psb.testit.metrics.ClientApi;

@Data
@AllArgsConstructor
public class WorkItemWithResults {
    WorkItemShortModel workItem;
    List<TestResultHistoryReportModel> results;

    public OffsetDateTime getLastTryDate() {
        return results.stream()
                .map(x -> x.getCreatedDate())
                .reduce((x, y) -> x.compareTo(y) >= 0 ? x : y)
                .orElse(OffsetDateTime.MAX);
    }

    public OffsetDateTime getLastTryByHandDate() {
        return results.stream()
                .filter(x -> !x.getIsAutomated())
                .map(x -> x.getCreatedDate())
                .reduce((x, y) -> x.compareTo(y) >= 0 ? x : y)
                .orElse(OffsetDateTime.MAX);
    }

    public OffsetDateTime getLastTryByAtDate() {
        return results.stream()
                .filter(x -> x.getIsAutomated())
                .map(x -> x.getCreatedDate())
                .reduce((x, y) -> x.compareTo(y) >= 0 ? x : y)
                .orElse(OffsetDateTime.MAX);
    }

    public OffsetDateTime getAutomationDate() {
        return results.stream()
                .filter(x -> x.getIsAutomated())
                .map(x -> x.getCreatedDate())
                .reduce((x, y) -> x.compareTo(y) <= 0 ? x : y)
                .orElse(OffsetDateTime.MAX);
    }

    public long byHandAfter() {
        var date = getAutomationDate();
        return results.stream()
                .filter(x -> !x.getIsAutomated() && x.getCreatedDate().compareTo(date) > 0)
                .count();
    }

    public String lastFtPlanName() {
        return results.stream()
                .filter(x -> !x.getIsAutomated())
                // .map(x -> x.getCreatedDate())
                .reduce((x, y) -> x.getCreatedDate().compareTo(y.getCreatedDate()) >= 0 ? x : y)
                .map(res -> testPlanLink("300", res.getTestPlanGlobalId()))
                .orElse("Нет результатов за указанный период");
    }

    public String lastAtPlanName() {
        return results.stream()
                .filter(x -> x.getIsAutomated())
                // .map(x -> x.getCreatedDate())
                .reduce((x, y) -> x.getCreatedDate().compareTo(y.getCreatedDate()) >= 0 ? x : y)
                .map(res -> testPlanLink("300", res.getTestPlanGlobalId()))
                .orElse("Нет результатов за указанный период");
    }

    public static String testPlanLink(String projectId, long globalId) {
        return ClientApi.getUrl()
                .concat("projects/")
                .concat(projectId)
                .concat("/test-plans/")
                .concat("" + globalId);
    }
}
