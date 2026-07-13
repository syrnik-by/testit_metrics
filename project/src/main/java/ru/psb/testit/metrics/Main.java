package ru.psb.testit.metrics;

import static java.util.stream.Collectors.toList;
import static ru.psb.testit.metrics.ClientApi.addWorkItemTag;
import static ru.psb.testit.metrics.helpers.WorkItemUtils.*;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.testit.client.model.CustomAttributeModel;
import ru.psb.testit.client.model.ProjectModel;
import ru.psb.testit.client.model.WorkItemPriorityModel;
import ru.psb.testit.client.model.WorkItemShortModel;
import ru.psb.testit.metrics.enums.TestType;
import ru.psb.testit.metrics.helpers.Utils;
import ru.psb.testit.metrics.helpers.excel.ExcelReportProjectModelGenerator;
import ru.psb.testit.metrics.models.SectionWithInfo;
import ru.psb.testit.metrics.models.WorkItemWithResults;

@Slf4j
public class Main {

    @SneakyThrows
    public static void printProjectTestCaseModelInfo(
            String uuid,
            String newTag,
            int minAttempts,
            int maxAttempts,
            OffsetDateTime dateFrom,
            OffsetDateTime dateTo,
            OffsetDateTime createdTo,
            UserSelectionData data) {

        ProjectModel project = ClientApi.getProjectById(uuid);
        log.info("Начало обработки проекта {}", project.getName());
        log.info("Выбранные приоритеты: {}", data.getSelectedPriorities());
        log.info("Выбранные типы тестов: {}", data.getSelectedTestTypes());
        log.info("Выбранные секции: {}", data.getSelectedSectionIds());

        var sections = ClientApi.getSectionsByProject(project);
        var allWorkItems = new ArrayList<>(ClientApi.getTestCases(project.getId()));
        sections.forEach(x -> x.setTestCaseCount((int) allWorkItems.stream()
                .filter(wi -> wi.getSectionId().equals(x.getId()))
                .count()));

        redistributeSections(sections, data.getParentCountLimit());

        var atAttrModel = Utils.getAutomationAttributeModel(project.getId());
        var typeAttrModel = ClientApi.getCustomAttributeModel("Тип", project.getId());

        log.info("Всего тест-кейсов в проекте: {}", allWorkItems.size());

        // Фильтрация по секциям
        var workItemsBySections = filterBySections(allWorkItems, data.getSelectedSectionIds());
        log.info("После фильтрации по секциям: {}", workItemsBySections.size());

        // Фильтрация по дате создания
        var workItemsByDate = workItemsBySections.stream()
                .filter(x -> x.getCreatedDate().isBefore(createdTo))
                .collect(Collectors.toList());
        log.info("После фильтрации по дате создания: {}", workItemsByDate.size());

        // Фильтрация по типам тестов
        var workItemsByType = filterByTestTypes(workItemsByDate, data.getSelectedTestTypes(), typeAttrModel);
        log.info("После фильтрации по типам тестов: {}", workItemsByType.size());

        // Фильтрация по приоритетам
        List<WorkItemShortModel> filteredByPriority = workItemsByType;
        if (data.getSelectedPriorities() != null
                && !data.getSelectedPriorities().isEmpty()) {
            filteredByPriority = workItemsByType.stream()
                    .filter(item -> isPrioritySelected(item.getPriority(), data.getSelectedPriorities()))
                    .collect(Collectors.toList());
            log.info("После фильтрации по приоритетам: {}", filteredByPriority.size());
        }

        var itemsWithResults = getItemResults(filteredByPriority);

        var resultPredicate = workItemsRegressAttemptsPredicate(minAttempts, maxAttempts, dateTo, dateFrom);
        var filtered = itemsWithResults.parallelStream().filter(resultPredicate).collect(Collectors.toList());

        log.info("Итоговое количество тест-кейсов после всех фильтров: {}", filtered.size());

        new ExcelReportProjectModelGenerator()
                .generateExcelReport(
                        project,
                        filtered,
                        atAttrModel,
                        typeAttrModel,
                        sections,
                        data.getParentCountLimit(),
                        data.getReleasesCountPerYear());

        updateTags(
                newTag, filtered.stream().map(WorkItemWithResults::getWorkItem).collect(Collectors.toList()));
    }

    private static boolean isPrioritySelected(
            WorkItemPriorityModel itemPriorityModel, List<String> selectedPriorities) {
        if (selectedPriorities == null || selectedPriorities.isEmpty()) {
            return true;
        }

        String priorityName = getPriorityName(itemPriorityModel);
        return selectedPriorities.contains(priorityName);
    }

    /**
     * разноуровневая группировка маленьких секций
     */
    public static List<SectionWithInfo> redistributeSections(List<SectionWithInfo> sections, int limit) {
        List<SectionWithInfo> result = new ArrayList<>();
        var byParent = sections.stream()
                .filter(x -> x.getParentId() != null)
                .collect(Collectors.groupingBy(x -> x.getParentId()));

        sections.forEach(x -> x.setSectionParents(getParentSections(x.getId(), sections).stream()
                .map(p -> p.getName())
                .collect(Collectors.toList())));

        byParent.entrySet().stream()
                .sorted(Comparator.comparingInt(
                        x -> -getStringPath(x.getKey(), sections).size()))
                .forEach((x) -> {
                    var path = getStringPath(x.getKey(), sections);
                    if (path.size() < limit) {
                        return;
                    }
                    var parentSection = sections.stream()
                            .filter(s -> s.getId().equals(x.getKey()))
                            .findFirst()
                            .get();
                    var sectionsToJoin = x.getValue().stream()
                            .filter(sect -> sect.getTestCaseCount() < 45)
                            .collect(Collectors.toList());
                    AtomicInteger totalInIncluded = new AtomicInteger();
                    sectionsToJoin.forEach(sect -> {
                        sect.setIncludedIn(x.getKey());
                        log.debug("include {} in parent", sect.getName());
                        totalInIncluded.addAndGet((int) sect.getTestCaseCount());
                    });

                    parentSection.setTestCaseCount(totalInIncluded.get() + parentSection.getTestCaseCount());
                });

        return result;
    }

    private static String getPriorityName(WorkItemPriorityModel itemPriority) {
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

    static Predicate<WorkItemWithResults> workItemsRegressAttemptsPredicate(
            int min, int max, OffsetDateTime createdTo, OffsetDateTime createdFrom) {
        return arr -> isBetween(
                min,
                max,
                Math.toIntExact(arr.getResults().stream()
                        .filter(x -> x.getCreatedDate().isBefore(createdTo)
                                && x.getCreatedDate().isAfter(createdFrom))
                        .count()));
    }

    public static boolean isBetween(int low, int high, int bmi) {
        return high >= low ? bmi >= low && bmi <= high : bmi >= high && bmi <= low;
    }

    static void updateTags(String newTag, Collection<WorkItemShortModel> items) {
        if (newTag != null && !newTag.isEmpty()) {
            var itemsToUpdate = items.stream()
                    .filter(x -> !x.getTagNames().contains(newTag))
                    .collect(toList());

            log.info("Производится правка тэгов {}, число кейсов {}", newTag, itemsToUpdate.size());

            itemsToUpdate.stream().parallel().forEach(item -> addWorkItemTag(item, newTag));
        } else {
            log.warn("Не передан тэг для обновления");
        }
    }

    public static List<WorkItemShortModel> filterByTestTypes(
            List<WorkItemShortModel> items, List<TestType> testTypes, CustomAttributeModel typeAttrModel) {
        if (testTypes == null || testTypes.isEmpty()) {
            return items;
        }

        Set<String> typeNames = testTypes.stream().map(TestType::getName).collect(Collectors.toSet());

        return items.stream()
                .filter(item -> typeNames.contains(getAttributeValue(item, typeAttrModel)))
                .collect(Collectors.toList());
    }

    public static List<WorkItemShortModel> filterBySections(List<WorkItemShortModel> items, List<UUID> sectionIds) {
        if (sectionIds == null || sectionIds.isEmpty()) {
            return items;
        }
        Set<UUID> sectionIdSet = new HashSet<>(sectionIds);
        return items.stream()
                .filter(item -> sectionIdSet.contains(item.getSectionId()))
                .collect(Collectors.toList());
    }
}
