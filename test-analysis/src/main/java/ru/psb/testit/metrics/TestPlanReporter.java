package ru.psb.testit.metrics;

import static ru.psb.testit.metrics.ClientApi.*;

import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.testit.client.model.*;
import ru.psb.testit.metrics.models.SectionWithInfo;

@Slf4j
public class TestPlanReporter {

    private final TestPlanModel testPlan;
    private final ProjectModel project;
    private final List<SectionWithInfo> sections;

    ArrayList<SectionWithInfo> mappedSections;
    List<TestSuiteV2TreeModel> planSuites;

    public TestPlanReporter(int testPlanId, String projectId) {
        project = getProjectById(String.valueOf(projectId));
        testPlan = getTestPlanModel(testPlanId, project.getId(), true);
        sections = ClientApi.getSectionsByProject(project);

        mappedSections = getSectionByParentName(sections, testPlan.getName());
        planSuites = getTestSuites(testPlan.getId());
        Path.of(getDirName()).toFile().mkdirs();
    }

    public String getDirName() {
        return testPlan.getName().replaceAll("/", "_").replaceAll("\\\\", "_").replaceAll(" ", "_");
    }

    @SneakyThrows
    public void printCsvAggReport() {
        File csvAgg = new File(getDirName() + "/TestPlanAgg_" + testPlan.getGlobalId() + ".csv");

        try (PrintWriter pw = new PrintWriter(csvAgg, StandardCharsets.UTF_8)) {
            pw.println("Функционал;Успешен;Заблокирован;Ошибки;Ожидает;Общий итог;Ссылка в РМ;Ссылка в ТП");

            var highLvlSuites = getTestSuites(testPlan.getId());
            // TODO поменять на конкретную глубину (с начала или с конца РМ (с корневой папки к дочерним или с
            // тест-кейса к родителям)
            // while (highLvlSuites.size() < 3) {
            //     highLvlSuites = highLvlSuites.stream().flatMap(x ->
            // x.getChildren().stream()).collect(Collectors.toList());
            // }
            log.info("Аггрегированный отчет для секций: {} ", highLvlSuites.size());
            highLvlSuites.stream()
                    .map(suite -> getSuiteStatsAggregated(suite))
                    .filter(x -> x.getTotal() > 0)
                    .forEach(suite -> pw.println(toCsvString(
                            suite.getName(),
                            suite.getPassed(),
                            suite.getBlocked(),
                            suite.getErrors(),
                            suite.getNoResults(),
                            suite.getTotal(),
                            formSectionLink(suite.getSuite()),
                            formSuiteLink(suite.getSuite()))));
        }
    }

    public String formSectionLink(TestSuiteV2TreeModel suite) {

        var opted = mappedSections.stream()
                .filter(sect -> sect.getName().equalsIgnoreCase(suite.getName()))
                .findFirst();
        if (opted.isPresent()) {
            return ClientApi.getUrl()
                    .concat("projects/")
                    .concat(String.valueOf(project.getGlobalId()))
                    .concat("/tests?isolatedSection=")
                    .concat(opted.get().getId().toString());
        } else {
            return "Не нашлась секция по имени";
        }
    }

    public String formSuiteLink(TestSuiteV2TreeModel suite) {

        return ClientApi.getUrl()
                .concat("projects/")
                .concat(String.valueOf(project.getGlobalId()))
                .concat("/test-plans/")
                .concat("" + testPlan.getGlobalId())
                .concat(suite.getId().toString());
    }

    @SneakyThrows
    public void printCsvFullReport() {
        File csvAll = new File(getDirName() + "/TestPlanAll_" + testPlan.getGlobalId() + ".csv");
        try (PrintWriter pw = new PrintWriter(csvAll, StandardCharsets.UTF_8)) {
            pw.println("Набор тестов;Ссылка в ТМС;ID;Наименование;Результат");

            var allSuites = getTestSuites(testPlan.getId());
            var cases = getTestCases(project.getId());
            allSuites.forEach(suite ->
                    getTestPointsById(suite).forEach(point -> pw.println(caseResultLine(suite, point, cases))));
        }
    }

    @SneakyThrows
    public void printCsvSuiteReport() {

        File csvPlan = new File(getDirName() + "/TestPlanSuite_" + testPlan.getGlobalId() + ".csv");
        var suites = collectDataOnSuites(testPlan);
        log.info("Отчет для секций: {} ", suites.size());
        try (PrintWriter pw = new PrintWriter(csvPlan, StandardCharsets.UTF_8)) {
            pw.println("Функционал;Успешен;Заблокирован;Ошибки;Общий итог;Ссылка в РМ;Ссылка в ТП");
            suites.stream()
                    .filter(x -> x.getTotal() > 0)
                    .forEach(suite -> pw.println(toCsvString(
                            suite.getName(),
                            suite.getPassed(),
                            suite.getBlocked(),
                            suite.getErrors(),
                            suite.getTotal(),
                            formSectionLink(suite.getSuite()),
                            formSuiteLink(suite.getSuite()))));
        }
    }

    private String caseResultLine(
            TestSuiteV2TreeModel suite, TestPointByTestSuiteModel point, List<WorkItemShortModel> cases) {
        var wi = cases.stream()
                .filter(cs -> cs.getId().equals(point.getWorkItemId()))
                .findFirst()
                .get();

        return suite.getName() + ";" + ClientApi.getUrl() + "projects/" + project.getGlobalId() + "/tests/"
                + wi.getGlobalId() + ";"
                + wi.getGlobalId() + ";" + wi.getName().replace(';', ':') + ";"
                + getStatusMapped(point.getStatus());
    }

    private static String getStatusMapped(String status) {
        String result;
        switch (status) {
            case "Passed":
                result = "Успешен";
                break;
            case "Blocked":
                result = "Заблокирован";
                break;
            case "Failed":
                result = "Ошибка";
                break;
            default:
                result = "Неожиданный статус";
                break;
        }
        return result;
    }

    public static String toCsvString(Object... lines) {
        return Arrays.stream(lines).map(Object::toString).collect(Collectors.joining(";"));
    }

    @SneakyThrows
    public static List<SuiteData> collectDataOnSuites(TestPlanModel plan) {
        var allSuites = getTestSuites(plan.getId());

        return allSuites.stream().map(suite -> getSuiteStats(suite)).collect(Collectors.toList());
    }

    private static SuiteData getSuiteStats(TestSuiteV2TreeModel suite) {
        long passed = countByStatus(suite, "Passed");
        long blocked = countByStatus(suite, "Blocked");
        long errors = countByStatus(suite, "Failed");
        long awaiting = countByStatusAggregated(suite, "NoResults");
        return new SuiteData(suite, suite.getName(), passed, blocked, errors, awaiting);
    }

    @SneakyThrows
    private static long countByStatus(TestSuiteV2TreeModel suite, String status) {
        return getTestPointsById(suite).stream()
                .filter(point -> point.getStatus().equals(status))
                .count();
    }

    private static SuiteData getSuiteStatsAggregated(TestSuiteV2TreeModel suite) {
        // TODO cache by 1 report
        long passed = countByStatusAggregated(suite, "Passed");
        long blocked = countByStatusAggregated(suite, "Blocked");
        long errors = countByStatusAggregated(suite, "Failed");
        long awaiting = countByStatusAggregated(suite, "NoResults");

        return new SuiteData(suite, suite.getName(), passed, blocked, errors, awaiting);
    }

    @SneakyThrows
    private static long countByStatusAggregated(TestSuiteV2TreeModel suite, String status) {
        return getChildrenSuites(List.of(suite)).stream()
                .map(x -> getTestPointsById(x).stream()
                        .filter(point -> point.getStatus().equals(status))
                        .count())
                .reduce(Long::sum)
                .orElse(0L);
    }
}
