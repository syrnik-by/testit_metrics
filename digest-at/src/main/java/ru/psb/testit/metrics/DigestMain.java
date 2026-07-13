package ru.psb.testit.metrics;

import static java.util.stream.Collectors.toList;
import static ru.psb.testit.metrics.helpers.WorkItemUtils.*;

import java.io.File;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import ru.psb.testit.client.model.ProjectModel;
import ru.psb.testit.metrics.enums.AutomationStatuses;
import ru.psb.testit.metrics.enums.TestType;
import ru.psb.testit.metrics.helpers.Utils;
import ru.psb.testit.metrics.helpers.WorkItemUtils;
import ru.psb.testit.metrics.models.WorkItemWithHistory;

public class DigestMain {

    public static void main(String[] args) {

        String dayFrom = "28.02.2025";
        String dayTo = "31.05.2025";
        String projectUuid = "4630f5bf-d4d9-47cb-96da-8f8e201aa4ba";
        ArrayList<String> customAttr = new ArrayList<>(Arrays.asList("Название автотеста"));
        ProjectModel project = ClientApi.getProjectById(projectUuid);
        File csv = printRecentChangedWorkItemsStatuses(project, dayFrom, dayTo, customAttr);
    }

    public static File printRecentChangedWorkItemsStatuses(
            ProjectModel project, String dayFrom, String dayTo, List<String> customAttrNames) {
        var printLines = getRecentChangedStatuses(
                LocalDate.parse(dayFrom, DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                        .atTime(OffsetTime.MAX),
                LocalDate.parse(dayTo, DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                        .atTime(OffsetTime.MAX),
                project,
                customAttrNames);
        customAttrNames.add("Изменения статусов");
        return WorkItemUtils.printWorkItemLinesToCSV(
                project, printLines, customAttrNames, "build".concat(File.separator) + "changedTestCasesStatuses");
    }

    private static List<String> getRecentChangedStatuses(
            OffsetDateTime dayFrom, OffsetDateTime dayTo, ProjectModel project, List<String> customAttrNames) {
        var automationAttrModel = Utils.getAutomationAttributeModel(project.getId());
        var typeAttrModel = ClientApi.getCustomAttributeModel("Тип", project.getId());
        var allCases = ClientApi.getTestCases(project.getId());
        var stateAttrModel = ClientApi.getCustomAttributeModel("Статус сценария", project.getId());

        var customAttributes = customAttrNames.stream()
                .map(attrName -> ClientApi.getCustomAttributeModel(attrName, project.getId()))
                .collect(toList());

        var sections = ClientApi.getSectionsByProject(project);

        var filteredWorkItems = allCases.parallelStream()
                .filter(wi -> wi.getModifiedDate().isAfter(dayFrom)
                        && wi.getModifiedDate().isBefore(dayTo))
                .filter(wi -> getAttributeValue(wi, typeAttrModel).equals(TestType.REGRESS.getName())
                        || getAttributeValue(wi, automationAttrModel).equals(AutomationStatuses.AUTOMATED.getName())
                        || wi.getIsAutomated()
                        || getAttributeValue(wi, automationAttrModel).equals(AutomationStatuses.NEED.getName()))
                .map(wi -> new WorkItemWithHistory(wi, ClientApi.getWorkItemHistoryOnDays(wi.getId(), dayFrom, dayTo)))
                .filter(x -> x.getChangeModel().stream()
                        .anyMatch(c ->
                                !c.getWorkItemChangedFields().getAttributes().isEmpty()
                                        || c.getWorkItemChangedFields().getIsAutomated() != null))
                .collect(toList());

        var filteredWorkItemHistory = filteredWorkItems.stream()
                .parallel()
                .filter(x -> haveChangesFor(
                        x.getChangeModel(),
                        up -> up.getWorkItemChangedFields()
                                                .getAttributes()
                                                .get(stateAttrModel.getId().toString())
                                        != null
                                || up.getWorkItemChangedFields()
                                                .getAttributes()
                                                .get(typeAttrModel.getId().toString())
                                        != null
                                || up.getWorkItemChangedFields()
                                                .getAttributes()
                                                .get(automationAttrModel.getId().toString())
                                        != null,
                        dayFrom))
                .collect(Collectors.toList());

        return filteredWorkItemHistory.stream()
                .map(wi -> caseResultLinkLine(
                        wi.getWorkItem(),
                        typeAttrModel,
                        automationAttrModel,
                        sections,
                        List.of(
                                customAttributes.stream()
                                        .map(custAttr -> getAttributeValue(wi.getWorkItem(), custAttr))
                                        .collect(Collectors.joining(";")),
                                wi.getAttributesChangesLine(
                                        List.of(stateAttrModel, automationAttrModel, typeAttrModel)))))
                .collect(toList());
    }
}
