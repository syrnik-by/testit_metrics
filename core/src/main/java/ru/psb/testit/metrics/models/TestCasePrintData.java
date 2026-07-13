package ru.psb.testit.metrics.models;

import static ru.psb.testit.metrics.helpers.WorkItemUtils.getAttributeValue;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;
import ru.psb.testit.client.model.CustomAttributeModel;
import ru.psb.testit.client.model.ProjectModel;
import ru.psb.testit.metrics.ClientApi;

/**
 * Класс-модель, содержащий все данные тест-кейса для выгрузки в отчёт
 * Использует Lombok @Builder для создания объектов
 */
@Getter
@ToString
@Builder
public class TestCasePrintData {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final String tcName;
    private final String sectionName;
    private final String sectionPath;
    private final String workItemId;
    private final String link;
    private final String resultsCount;
    private final String autoStatus;
    private final String priority;
    private final String typeName;
    private final String createdDate;
    private final String lastTryDate;
    private final String isAutomated;
    private final String automationDate;
    private final String lastTryByHandDate;
    private final String lastFtPlan;
    private final String lastTryByAtDate;
    private final String lastAtPlan;
    private final String manualCount;
    private final String byHandAfter;
    private final String tags;

    public static TestCasePrintData forWorkItem(
            ProjectModel project,
            WorkItemWithResults wrapper,
            CustomAttributeModel atAttrModel,
            CustomAttributeModel typeAttrModel,
            String sectionName,
            String sectionPath) {

        var workItem = wrapper.getWorkItem();
        var time = wrapper.getLastTryDate();

        // Очищаем имя от спецсимволов
        String cleanName =
                workItem.getName().replaceAll("\"", "'").replaceAll(";", ":").replaceAll("\n", "  ");

        // Собираем объект через Lombok Builder
        return TestCasePrintData.builder()
                .tcName(cleanName)
                .sectionName(sectionName)
                .sectionPath(sectionPath)
                .workItemId(String.valueOf(workItem.getGlobalId()))
                .link(ClientApi.getUrl() + "projects/" + project.getGlobalId() + "/tests/" + workItem.getGlobalId())
                .tags(String.join("/", workItem.getTagNames()))
                .createdDate(formatDateTime(workItem.getCreatedDate()))
                .isAutomated(String.valueOf(workItem.getIsAutomated()))
                .priority(workItem.getPriority().toString())
                .autoStatus(getAttributeValue(workItem, atAttrModel))
                .typeName(getAttributeValue(workItem, typeAttrModel))
                .resultsCount(String.valueOf(wrapper.getResults().size()))
                .lastTryDate(formatDateTime(time))
                .automationDate(formatDateTime(wrapper.getAutomationDate()))
                .lastTryByHandDate(formatDateTime(wrapper.getLastTryByHandDate()))
                .lastFtPlan(wrapper.lastFtPlanName())
                .lastTryByAtDate(formatDateTime(wrapper.getLastTryByAtDate()))
                .lastAtPlan(wrapper.lastAtPlanName())
                .manualCount(String.valueOf(wrapper.getResults().stream()
                        .filter(x -> !x.getIsAutomated())
                        .count()))
                .byHandAfter(String.valueOf(wrapper.byHandAfter()))
                .build();
    }

    private static String formatDateTime(OffsetDateTime dateTime) {
        if (dateTime == null) {
            return "";
        }
        if (dateTime.isEqual(OffsetDateTime.MAX)) {
            return "отсутствует";
        }
        try {
            return dateTime.format(DATE_TIME_FORMATTER);
        } catch (Exception e) {
            return dateTime.toString();
        }
    }

    /**
     * Преобразует данные в строку CSV
     */
    public String toCsvString() {
        return String.join(
                ";",
                tcName,
                sectionName,
                sectionPath,
                workItemId,
                link,
                resultsCount,
                autoStatus,
                priority,
                typeName,
                createdDate,
                lastTryDate,
                isAutomated,
                automationDate,
                lastTryByHandDate,
                lastTryByAtDate,
                manualCount,
                byHandAfter,
                tags);
    }

    /**
     * Преобразует данные в массив строк (для Excel)
     */
    public String[] toArray() {
        return new String[] {
            tcName,
            sectionName,
            sectionPath,
            workItemId,
            link,
            resultsCount,
            autoStatus,
            priority,
            typeName,
            createdDate,
            lastTryDate,
            isAutomated,
            automationDate,
            lastTryByHandDate,
            lastFtPlan,
            lastTryByAtDate,
            lastAtPlan,
            manualCount,
            byHandAfter,
            tags
        };
    }
}
