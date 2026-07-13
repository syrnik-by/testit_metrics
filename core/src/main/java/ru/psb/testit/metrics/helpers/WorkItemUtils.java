package ru.psb.testit.metrics.helpers;

import static java.util.stream.Collectors.toList;
import static ru.psb.testit.metrics.ClientApi.*;
import static ru.psb.testit.metrics.enums.AutomationStatuses.find;

import com.google.common.collect.Lists;
import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import ru.psb.testit.client.model.*;
import ru.psb.testit.metrics.enums.CaseStatus;
import ru.psb.testit.metrics.enums.TestType;
import ru.psb.testit.metrics.models.*;

// TODO refact to concrete functional Util Classes
@Slf4j
@UtilityClass
public class WorkItemUtils {

    public static List<WorkItemShortModel> filterWorkItemsByAttributeValue(
            List<WorkItemShortModel> workitems, CustomAttributeModel attrModel, String attrValue) {
        return workitems.stream()
                .filter(x -> !x.getIsDeleted())
                .filter(x -> haveAttribute(x, attrModel, attrValue))
                .collect(toList());
    }

    public static boolean haveAttribute(
            WorkItemShortModel x, CustomAttributeModel customAttrModel, String attributeValue) {
        return haveAttribute(x.getAttributes(), customAttrModel, attributeValue);
    }

    public static boolean haveAttribute(
            Map<String, Object> attributes, CustomAttributeModel customAttrModel, String attributeValue) {
        try {
            return Optional.ofNullable(Optional.ofNullable(attributes)
                            .orElse(Map.of())
                            .get(customAttrModel.getId().toString()))
                    .orElse("")
                    .toString()
                    .trim()
                    .equals(getCustomAttributeValueId(customAttrModel, attributeValue)
                            .trim());
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Либо значения из enum (Если есть в customAttrModel, либо из значения поля в аттрибутах)
     */
    public static String getAttributeValue(WorkItemShortModel workItemModel, CustomAttributeModel customAttrModel) {
        return getAttributeValue(workItemModel.getAttributes(), customAttrModel);
    }

    public static String getAttributeValue(Map<String, Object> attributes, CustomAttributeModel customAttrModel) {
        return Optional.ofNullable(customAttrModel)
                .map(x -> x.getOptions())
                .map(opts -> opts.stream()
                        .filter(attr -> attr.getId()
                                .toString()
                                .equals(attributes.get(customAttrModel.getId().toString())))
                        .findFirst()
                        .map(customAttrOption -> customAttrOption.getValue()))
                .map(attr2 -> attr2.orElse(Optional.ofNullable(
                                attributes.get(customAttrModel.getId().toString()))
                        .orElse("")
                        .toString()))
                .orElse("Не удалось получить Аттрибут");
    }

    /**
     * Возвращает ID заданного значения поля из TEST_IT, например для поля "Тип" он вернет ID для
     * значения "Smoke" или "Исключен из тестовой модели"
     *
     * @param attributeModel       - поле из TEST_IT, например "Тип"
     * @param customAttributeValue - значения поля из TEST_IT, например "Smoke"
     * @return - ID поданного значения поданного поля
     */
    public static String getCustomAttributeValueId(CustomAttributeModel attributeModel, String customAttributeValue) {
        return attributeModel.getOptions().stream()
                .filter(e -> e.getValue().trim().equals(customAttributeValue.trim()))
                .findFirst()
                .orElseThrow()
                .getId()
                .toString();
    }

    @SneakyThrows
    public static ConcurrentLinkedQueue<WorkItemWithResults> getItemResults(List<WorkItemShortModel> workItems) {
        ConcurrentLinkedQueue<WorkItemWithResults> deq = new ConcurrentLinkedQueue<>();
        log.info("Получение данных о результатах тест-кейсов {}", workItems.size());
        workItems.stream().parallel().map(WorkItemUtils::getWorkItemResults).forEach(deq::add);
        log.info("Получение данных о тест-кейсах завершено");
        return deq;
    }

    public static String getTestCasePrintInfo(
            ProjectModel project,
            WorkItemWithResults wrapper,
            CustomAttributeModel atAttrModel,
            CustomAttributeModel typeAttrModel,
            List<SectionWithInfo> sections) {

        return TestCasePrintData.forWorkItem(
                        project,
                        wrapper,
                        atAttrModel,
                        typeAttrModel,
                        getSectionName(wrapper.getWorkItem().getSectionId(), sections),
                        getSectionPath(wrapper.getWorkItem().getSectionId(), sections))
                .toCsvString();
    }

    public static String[] getTestCasePrintInfoArray(
            ProjectModel project,
            WorkItemWithResults wrapper,
            CustomAttributeModel atAttrModel,
            CustomAttributeModel typeAttrModel,
            List<SectionWithInfo> sections) {

        return TestCasePrintData.forWorkItem(
                        project,
                        wrapper,
                        atAttrModel,
                        typeAttrModel,
                        getSectionName(wrapper.getWorkItem().getSectionId(), sections),
                        getSectionPath(wrapper.getWorkItem().getSectionId(), sections))
                .toArray();
    }

    private static String getSectionName(UUID sectionUUID, List<SectionWithInfo> sections) {
        return getSectionOnUUID(sectionUUID, sections)
                .getName()
                .replaceAll(";", ":: ")
                .replaceAll("\n", "   ");
    }

    // TODO to map to speed
    private static SectionWithInfo getSectionOnUUID(UUID sectionUUID, List<SectionWithInfo> sections) {
        return sections.stream()
                .filter(x -> x.getId() != null && x.getId().equals(sectionUUID))
                .findFirst()
                .orElse(new SectionWithInfo()
                        .toBuilder().name("Ошибка отбора секции").build());
    }

    public static String getSectionPath(UUID childSectionUUID, List<SectionWithInfo> sections) {

        String delimiter = "-->";

        List<SectionWithInfo> parentSections = Lists.reverse(getParentSections(childSectionUUID, sections));

        return parentSections.stream()
                .map(section -> section.getName().replaceAll(";", ":: ").replaceAll("\n", "   "))
                .collect(Collectors.joining(delimiter));
    }

    public static List<String> getStringPath(UUID uuid, List<SectionWithInfo> parentSections) {
        return getParentSections(uuid, parentSections).stream()
                .map(section -> section.getName().replaceAll(";", ":: ").replaceAll("\n", "   "))
                .collect(Collectors.toList());
    }

    public static List<SectionWithInfo> getParentSections(UUID childSectionUUID, List<SectionWithInfo> sections) {

        List<SectionWithInfo> parentSections = new ArrayList<>();
        UUID current = childSectionUUID;

        while (current != null) {
            var sect = getSectionOnUUID(current, sections);
            parentSections.add(sect);
            current = sect.getParentId();
        }

        return parentSections;
    }

    public static String caseResultLinkLine(
            WorkItemShortModel wi,
            CustomAttributeModel typeModel,
            CustomAttributeModel automation,
            List<SectionWithInfo> sections) {
        return caseResultLinkLine(wi, typeModel, automation, sections, List.of());
    }

    public static String caseResultLinkLine(
            WorkItemShortModel wi,
            CustomAttributeModel typeModel,
            CustomAttributeModel automation,
            List<SectionWithInfo> sections,
            List<String> addInfo) {

        String type = getAttributeValue(wi, typeModel);
        String autoStatus = getAttributeValue(wi, automation);
        String sectionName =
                getSectionOnUUID(wi.getSectionId(), sections).getName().replace(';', ':');
        // TODO project id (пока захардкожен), открывается правильный т-к и так
        return wi.getName().replace(';', ':') + ";"
                + wi.getGlobalId() + ";"
                + getUrl() + "projects/1/tests/" + wi.getGlobalId() + ";"
                + sectionName + ";"
                + autoStatus + ";"
                + type + ";"
                + wi.getIsAutomated() + ";"
                + String.join("--", wi.getTagNames()) + ";"
                + wi.getModifiedDate().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm"))
                + Utils.join(addInfo.stream().collect(toList()));
    }

    private static WorkItemWithResults getWorkItemResults(WorkItemShortModel wi) {
        List<TestResultHistoryReportModel> results = List.of();
        try {
            results = Optional.of(getTestResultsHistory(wi)).orElse(List.of());
        } catch (Exception e) {
            log.error("Ошибка обработки т-к " + wi.getGlobalId(), e);
        }
        return new WorkItemWithResults(wi, results);
    }

    public static boolean isStepsUpdated(List<WorkItemChangeModel> changes, OffsetDateTime fromDate) {
        return changes.stream()
                .filter(change -> change.getCreatedDate().isAfter(fromDate))
                .anyMatch(x -> x.getWorkItemChangedFields().getSteps() != null);
    }

    public static boolean haveChangesFor(
            List<WorkItemChangeModel> changes, Predicate<WorkItemChangeModel> predicate, OffsetDateTime dayFrom) {
        return haveChangesFor(changes, predicate, dayFrom, OffsetDateTime.now());
    }

    public static boolean haveChangesFor(
            List<WorkItemChangeModel> changes,
            Predicate<WorkItemChangeModel> predicate,
            OffsetDateTime dayFrom,
            OffsetDateTime dayTo) {
        return changes.stream()
                .filter(change -> change.getCreatedDate().isAfter(dayFrom)
                        && change.getCreatedDate().isBefore(dayTo))
                .anyMatch(predicate::test);
    }

    @SneakyThrows
    public static File printWorkItemLinesToCSV(
            ProjectModel project, List<String> printLines, List<String> customAttrNames, String reportPath) {
        File csvProjectFile = new File(reportPath + project.getGlobalId()
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("_dd-MM")) + ".csv");

        csvProjectFile.getParentFile().mkdirs();
        csvProjectFile.createNewFile();
        try (PrintWriter pw = new PrintWriter(csvProjectFile, StandardCharsets.UTF_8)) {
            pw.println("Тест-кейс;Id;Ссылка в ТМС; Секция; Статус Автоматизации;Тип тест-кейса;Ракета (связь с АТ);"
                    + "Тэги через --; Дата последнего изменения ТК " + Utils.join(customAttrNames));
            pw.println(String.join("\n", printLines));

            log.info("Тест-кейсов обработано {}", printLines.size());
        }

        return csvProjectFile;
    }

    private static TestCaseStates.DateState fromState(
            OffsetDateTime currentDate, TestCaseStates.DateState currentState) {
        return new TestCaseStates.DateState(
                currentDate,
                currentState.getAutomationStatus(),
                currentState.getTestType(),
                currentState.getState(),
                currentState.getScenarioState(),
                currentState.isAutomated());
    }

    public static List<TestCaseStates.DateState> mapToStates(
            WorkItemWithHistory wih,
            CustomAttributeModel automAttrModel,
            CustomAttributeModel typeAttrModel,
            CustomAttributeModel caseStateAttrModel,
            final LinkedList<OffsetDateTime> inputDates) {

        Queue<OffsetDateTime> dates = (Queue<OffsetDateTime>) inputDates.clone();
        ArrayList<TestCaseStates.DateState> processedChanges = new ArrayList<>();
        OffsetDateTime currentDate = dates.poll();
        var wi = wih.getWorkItem();
        TestCaseStates.DateState stateAtStart = new TestCaseStates.DateState(
                currentDate,
                find(getAttributeValue(wi.getAttributes(), automAttrModel)),
                TestType.find(getAttributeValue(wi.getAttributes(), typeAttrModel)),
                CaseStatus.valueOf(wi.getState()).getKey(),
                getAttributeValue(wi.getAttributes(), caseStateAttrModel),
                wi.getIsAutomated());

        var changes = wih.getChangeModel();
        TestCaseStates.DateState currentState = stateAtStart;

        try {
            for (WorkItemChangeModel change : changes) {
                while (change.getCreatedDate().isBefore(currentDate) && !dates.isEmpty()) {
                    processedChanges.add(currentState);
                    currentState.setDate(currentDate);
                    currentDate = dates.poll();
                    currentState = fromState(currentDate, currentState);
                }

                var attributes = change.getWorkItemChangedFields().getAttributes();
                var autoStatusChange = attributes.get(automAttrModel.getId().toString());
                var typeChange = attributes.get(typeAttrModel.getId().toString());
                var isAutoChange = change.getWorkItemChangedFields().getIsAutomated();
                var stateChange = change.getWorkItemChangedFields().getState();
                var caseStateChange = attributes.get(caseStateAttrModel.getId().toString());

                if (isAutoChange != null) {
                    if (isAutoChange.getOldValue() != null) {
                        currentState.setAutomated(isAutoChange.getOldValue());
                    }
                }

                if (autoStatusChange != null) {
                    if (autoStatusChange.getOldValue() != null) {
                        currentState.setAutomationStatus(
                                find(autoStatusChange.getOldValue().toString()));
                    }
                }

                if (typeChange != null) {
                    if (typeChange.getOldValue() != null) {
                        currentState.setTestType(
                                TestType.find(typeChange.getOldValue().toString()));
                    } else {
                        // Тест-кейс на эту дату времени не существовал
                        return processedChanges;
                    }
                }

                if (stateChange != null) {
                    if (stateChange.getOldValue() != null) {
                        currentState.setState(
                                CaseStatus.valueOf(stateChange.getOldValue().toString())
                                        .getKey());
                    }
                }

                if (caseStateChange != null) {
                    if (caseStateChange.getOldValue() != null) {
                        currentState.setScenarioState(
                                caseStateChange.getOldValue().toString());
                    }
                }
            }

            while (currentDate != null) {
                processedChanges.add(currentState);
                currentState = fromState(currentDate, currentState);
                currentDate = dates.poll();
            }
        } catch (Exception e) {
            log.error("Ошибка обработки т-к {}", wih.getWorkItem().getGlobalId(), e);
        }
        return processedChanges;
    }

    public static List<UUID> getWorkItemsIdsFromTestPlan(UUID planId) {
        var allSuites = getTestSuites(planId);
        return allSuites.stream()
                .flatMap(suite -> getTestPointsById(suite).stream().map(x -> x.getWorkItemId()))
                .collect(toList());
    }

    public static String getPriorityName(WorkItemPriorityModel itemPriority) {
        switch (itemPriority) {
            case LOWEST:
                return "Самый низкий";
            case LOW:
                return "Низкий";
            case MEDIUM:
                return "Средний";
            case HIGH:
                return "Высокий";
            case HIGHEST:
                return "Самый высокий";
            default:
                return itemPriority.toString();
        }
    }
}
