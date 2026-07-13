package ru.psb.testit.metrics;

import static java.util.stream.Collectors.toList;
import static ru.psb.testit.metrics.helpers.WorkItemUtils.*;

import java.io.File;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import ru.psb.testit.client.model.ProjectModel;
import ru.psb.testit.metrics.enums.AutomationStatuses;
import ru.psb.testit.metrics.helpers.Utils;
import ru.psb.testit.metrics.models.WorkItemWithHistory;

public class Main {

    public static File printRecentChangedWorkItems(ProjectModel project, String dayFrom) {

        var printLines = getRecentChangedCaseInfo(
                project.getId().toString(),
                LocalDate.parse(dayFrom, DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                        .atTime(OffsetTime.MAX),
                project);
        return printWorkItemLinesToCSV(
                project,
                printLines,
                List.of("Число измененных шагов"),
                "build".concat(File.separator) + "changedTestCasesSteps");
    }

    public static File printRecentChangedWorkItems(ProjectModel project, String dayFrom, String dayTo) {

        var printLines = getRecentChangedCaseInfo(
                project.getId().toString(),
                LocalDate.parse(dayFrom, DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                        .atTime(OffsetTime.MAX),
                project);
        return printWorkItemLinesToCSV(
                project,
                printLines,
                List.of("Число измененных шагов"),
                "build".concat(File.separator) + "changedTestCasesSteps");
    }

    private static void sendViaMail(ProjectModel project, int days, String receiver, File csv) {
        String text = "Добрый день! \n" + "В тест-кейсы по вашему проекту в ТМС: "
                + project.getName() + " за последнее время (" + days
                + " дней) были внесены изменения. Просьба ознакомиться с вложением"
                + "\n\n C уважением";
    }

    private static List<String> getRecentChangedCaseInfo(
            String projectUuid, OffsetDateTime fromDate, ProjectModel project) {
        return getRecentChangedCaseInfo(projectUuid, fromDate, OffsetDateTime.now(), project);
    }

    private static List<String> getRecentChangedCaseInfo(
            String projectUuid, OffsetDateTime fromDate, OffsetDateTime dateTo, ProjectModel project) {
        var automationAttrModel = Utils.getAutomationAttributeModel(UUID.fromString(projectUuid));
        var typeAttrModel = ClientApi.getCustomAttributeModel("Тип", project.getId());
        var allCases = ClientApi.getTestCases(project.getId());

        var sections = ClientApi.getSectionsByProject(project);

        var filteredWorkItems = allCases.parallelStream()
                .filter(wi -> wi.getModifiedDate().isAfter(fromDate))
                .filter(wi -> getAttributeValue(wi, automationAttrModel).equals(AutomationStatuses.NEED.getName())
                        || wi.getIsAutomated())
                .filter(wi -> ClientApi.getAutoTestsForWorkItem(wi.getId()).stream()
                        .noneMatch(at -> at.getModifiedDate()
                                                .compareTo(wi.getModifiedDate().plusDays(5))
                                        > 0
                                || at.getCreatedDate().isAfter(fromDate)))
                .collect(toList());

        var filteredWorkItemsWithHistory = filteredWorkItems.parallelStream()
                .map(wi ->
                        new WorkItemWithHistory(wi, ClientApi.getWorkItemHistoryOnDays(wi.getId(), fromDate, dateTo)))
                .filter(x -> x.getChangeModel().stream()
                        .anyMatch(c -> c.getWorkItemChangedFields().getSteps() != null))
                .filter(x -> isStepsUpdated(x.getChangeModel(), fromDate))
                .collect(Collectors.toList());

        return filteredWorkItemsWithHistory.stream()
                .map(wih -> caseResultLinkLine(
                        wih.getWorkItem(),
                        typeAttrModel,
                        automationAttrModel,
                        sections,
                        List.of(String.valueOf(wih.countDistinctStepChanges()))))
                .collect(toList());
    }
}
