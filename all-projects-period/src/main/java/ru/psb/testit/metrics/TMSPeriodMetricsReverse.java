package ru.psb.testit.metrics;

import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toList;
import static ru.psb.testit.metrics.ClientApi.*;
import static ru.psb.testit.metrics.enums.AutomationStatuses.*;
import static ru.psb.testit.metrics.enums.TestType.REGRESS;
import static ru.psb.testit.metrics.helpers.Utils.*;
import static ru.psb.testit.metrics.helpers.WorkItemUtils.*;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.Setter;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.testit.metrics.data.ProjectData;
import ru.psb.testit.metrics.enums.AutomationStatuses;
import ru.psb.testit.metrics.models.ProjectInfo;
import ru.psb.testit.metrics.models.TestCaseStates;
import ru.psb.testit.metrics.models.WorkItemWithHistory;

@Slf4j
public class TMSPeriodMetricsReverse {

    static String csvOutputFilePath = "build".concat(File.separator).concat("periodicMetrics");

    public static HashMap<String, String> getFilter() {
        return filter;
    }

    private static HashMap<String, String> filter = new HashMap<>();

    @Getter
    @Setter
    private static Predicate<TestCaseStates.DateState> predicate = dateState -> true; // по дефолту ничего нет

    public static void testItMetricsDashboardPeriodCSV(String from, String dateTo, Period period, String filePath)
            throws FileNotFoundException {

        String fileSuffix = LocalDateTime.now().format(DateTimeFormatter.ofPattern("_dd-MM__HH-mm")) + ".csv";
        if (!Files.exists(Path.of("build"))) {
            csvOutputFilePath = "periodicMetrics";
        }
        File csvOutputFile = new File(csvOutputFilePath.concat(fileSuffix));

        try (PrintWriter pw = new PrintWriter(csvOutputFile)) {

            OffsetDateTime fromDate = LocalDate.parse(from, DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                    .atTime(OffsetTime.MIN);
            OffsetDateTime toDate = LocalDate.parse(dateTo, DateTimeFormatter.ofPattern("dd.MM.yyyy"))
                    .atTime(OffsetTime.MAX);

            String periodicHeader = getPeriodicHeader(period, fromDate, toDate);
            log.debug(periodicHeader);

            String csvHeader = toCsvString(ProjectInfo.projectMainHeaders, "Дата", periodicHeader);
            pw.println(csvHeader);

            ProjectData.get(filePath).forEach(data -> Optional.ofNullable(data.getProjects()).orElse(List.of()).stream()
                    .parallel()
                    .forEach(proj -> proceedProject(pw, proj, data.getManager(), fromDate, toDate, period)));
        }
    }

    private static String getPeriodicHeader(Period period, OffsetDateTime fromDate, OffsetDateTime toDate) {

        return "Число тест-кейсов в РМ; Передано в АТ;"
                + "Автоматизировано (Статус); Автоматизировано(ракета); Заблокировано АТ; "
                + "Другие статусы АТ; По заданным критериям";
    }

    @SneakyThrows
    private static void proceedProject(
            PrintWriter pw, String projectId, String manager, OffsetDateTime from, OffsetDateTime to, Period period) {
        try {
            var projectInfo = getProjectInfo(projectId, manager, from, to, period);

            String projectStats = projectInfo;
            pw.println(projectStats);

        } catch (Exception e) {
            log.error("Ошибка Проект {} ::: {}", projectId.toString(), manager, e);
        }
    }

    @SneakyThrows
    public static String getProjectInfo(
            String projectId, String manager, OffsetDateTime dayFrom, OffsetDateTime dayTo, Period period) {

        var project = ClientApi.getProjectById(projectId);
        var projInfoBuilder = ProjectInfo.builder().avgStabilityCalculated(-100.0);

        UUID projectUIOD = project.getId();

        log.info("Процессинг ::: {}, {} \n ", projectId, manager);

        var projLink = getUrl() + "projects/" + project.getGlobalId();

        log.info("Процессинг инфы по проекту ::: {}, {} \n", projLink, project.getName());

        var automAttrModel = getAutomationAttributeModel(projectUIOD);
        var typeAttrModel = getCustomAttributeModel("Тип", projectUIOD);

        var caseStateAttrModel = getCustomAttributeModel("Статус сценария", projectUIOD);

        var filteredWorkItems = ClientApi.getTestCases(projectUIOD).stream()
                .parallel()
                // первоначальный фильтр по кейсам
                // регресс или исключен (для старых) или автоматизирован или выставлены важные статусы АТ
                .filter(x -> haveAttribute(x, typeAttrModel, REGRESS.getName())
                        || x.getIsAutomated()
                        // || haveAttribute(x, typeAttrModel, EXCLUDED.getName())
                        || haveAttribute(x, automAttrModel, AutomationStatuses.AUTOMATED.getName())
                        || haveAttribute(x, automAttrModel, NEED.getName()))
                .collect(toList());

        log.info("workItemsToExplore: {} \n", filteredWorkItems.size());

        var filteredWorkItemsWithHistory = filteredWorkItems.parallelStream()
                .map(wi -> new WorkItemWithHistory(
                        wi,
                        ClientApi.getWorkItemHistoryOnDays(
                                wi.getId(), dayFrom, LocalDate.now().atTime(OffsetTime.MAX))))
                .collect(Collectors.toList());

        LinkedList<OffsetDateTime> dateTimes = new LinkedList<>();

        for (OffsetDateTime dayOn = dayTo; dayOn.isAfter(dayFrom); dayOn = dayOn.minus(period)) {
            dateTimes.add(dayOn);
        }

        var wiStates = filteredWorkItemsWithHistory.stream()
                .parallel()
                .map(wi -> new TestCaseStates(
                        wi.getWorkItem().getId(),
                        mapToStates(wi, automAttrModel, typeAttrModel, caseStateAttrModel, dateTimes)))
                .collect(toList());

        projInfoBuilder
                .manager(manager)
                .projectModel(project)
                .tmsLink(projLink)
                .globalId(project.getGlobalId())
                .desc(project.getDescription().replace("\n", FIELD_DELIMITER).replace(CSV_DELIMITER, "--"))
                .name(project.getName())
                .id(projectUIOD);

        String mainInfo = projInfoBuilder.build().printMainInfo();

        StringBuilder aggregatedMultilineInfo = new StringBuilder();

        for (OffsetDateTime dayOn :
                dateTimes.stream().sorted().collect(toList()).subList(1, dateTimes.size())) {

            String datas = getPeriodDataToPrint(wiStates, dayOn);
            String oneDateInfo = toCsvString(
                    mainInfo, DateTimeFormatter.ofPattern("yyyy-MM-dd").format(dayOn), datas);

            aggregatedMultilineInfo.append(oneDateInfo).append("\n");
        }

        return aggregatedMultilineInfo.toString();
    }

    private static String getPeriodDataToPrint(List<TestCaseStates> wis, final OffsetDateTime finalDayOn) {

        List<TestCaseStates.DateState> wisOnDay = wis.parallelStream()
                .map(x -> x.getStates().stream()
                        .filter(wiGroup -> wiGroup.getDate().isEqual(finalDayOn))
                        .findFirst()
                        .orElse(null))
                // убираем ат, которые не существует на заданную дату
                .filter(Objects::nonNull)
                .collect(toList());

        long regressOnDate =
                wisOnDay.stream().filter(x -> x.getTestType() == REGRESS).count();

        long passedToAtOnDate = wisOnDay.stream()
                .filter(x -> List.of(PASSED_TO, NEED).contains(x.getAutomationStatus()))
                .count();

        long atOnDate = wisOnDay.stream()
                .filter(x -> x.getAutomationStatus().equals(AutomationStatuses.AUTOMATED))
                .count();

        long atLinkOnDate =
                wisOnDay.stream().filter(TestCaseStates.DateState::isAutomated).count();

        long atBlockedOnDate = wisOnDay.stream()
                .filter(x -> x.getAutomationStatus().equals(BLOCKED))
                .count();

        long anyStAtOnDate = wisOnDay.stream()
                .filter(x -> List.of(OTHER, TO_UPDATE).contains(x.getAutomationStatus()))
                .count();

        long customStats = wisOnDay.stream()
                .filter(x -> x.getTestType().equals(REGRESS)
                        && compare(x.getState(), "Статус")
                        && compare(x.getScenarioState(), "Статус сценария")
                        && compare(x.getAutomationStatus().getName(), "Статус автоматизации"))
                .count();

        return toCsvString(
                regressOnDate, passedToAtOnDate, atOnDate, atLinkOnDate, atBlockedOnDate, anyStAtOnDate, customStats);
    }

    private static boolean compare(String fieldValue, String filterFieldName) {
        return Arrays.stream(Optional.ofNullable(filter.get(filterFieldName))
                        .filter(not(String::isBlank))
                        .orElse(fieldValue)
                        .split(";"))
                .collect(toList())
                .contains(fieldValue);
    }

    @SneakyThrows
    public static String readConfig() {
        return ProjectData.get().stream().flatMap(x -> x.getProjects().stream()).collect(Collectors.joining("\n"));
    }
}
