package ru.psb.testit.metrics;

import java.io.File;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.testit.metrics.data.ProjectData;
import ru.psb.testit.metrics.enums.MetricsMode;
import ru.psb.testit.metrics.helpers.Utils;
import ru.psb.testit.metrics.models.*;

@Slf4j
public class TMSMetricsBuilder {

    public static int PLAN_THRESHOLD = 6;
    public static int MONTH_DEPTH = 6;

    static MetricsMode printPlansMode;
    private static ResourceBundle rb = init();

    static File csvOutputFile = new File("build".concat(File.separator) + "metrics"
            + LocalDateTime.now().format(DateTimeFormatter.ofPattern("_dd-MM__HH-mm")) + ".csv");

    public static ResourceBundle init() {
        rb = ResourceBundle.getBundle(ClientApi.PROPERTY_FILE_PATH_SHORT);
        PLAN_THRESHOLD = Integer.parseInt(rb.getString("planLimit"));
        MONTH_DEPTH = Integer.parseInt(rb.getString("monthDepth"));
        switch (Integer.parseInt(rb.getString("mode"))) {
            case 0:
                printPlansMode = MetricsMode.PROJECT;
                break;
            case 1:
                printPlansMode = MetricsMode.PROJECT_EXT;
                break;
            case 2:
                printPlansMode = MetricsMode.PLAN;
                break;
            default:
                throw new RuntimeException("Нет такого режима");
        }
        log.info("Режим сбора метрик: {}", printPlansMode.getDesc());
        return rb;
    }

    @SneakyThrows
    public static void testItMetricsDashboardCSV() {
        csvOutputFile.getParentFile().mkdirs();
        csvOutputFile.createNewFile();
        try (PrintWriter pw = new PrintWriter(csvOutputFile)) {
            String csvHeader = getCsvHeader();
            pw.println(csvHeader);
            proceedAllProjects(pw);
        }
    }

    private static String getCsvHeader() {
        return Utils.toCsvString(
                ProjectInfo.projectHeaders,
                printPlansMode.equals(MetricsMode.PLAN) ? Utils.toCsvString(PlanAtInfo.csvHeaders) : "");
    }

    private static void proceedAllProjects(PrintWriter pw) {
        ProjectData.get()
                .forEach(data -> data.getProjects().forEach(proj -> proceedProject(pw, proj, data.getManager())));
    }

    @SneakyThrows
    private static void proceedProject(PrintWriter pw, String projectId, String manager) {
        try {
            var projectInfo = Utils.getProjectInfo(projectId, manager, rb.getString("sectionRegex"));
            // todo strategy
            if (printPlansMode.equals(MetricsMode.PROJECT)) {
                String projectStats = projectInfo.printInfo();
                pw.println(projectStats);
                return;
            }

            List<PlanAtInfo> atPlans = collectPlans(projectInfo);
            atPlans.forEach(TMSMetricsBuilder::collectInfoOnPlan);
            var avgInstability = atPlans.stream()
                    .mapToDouble(plan -> (double) plan.getTotalFailuresCount() / plan.getTotalAttemptsCount())
                    .average()
                    .orElse(0);
            projectInfo.setAvgStabilityCalculated(1.0 - avgInstability);
            if (printPlansMode.equals(MetricsMode.PROJECT_EXT)) {
                String projectStats = projectInfo.printInfo();
                pw.println(projectStats);
                return;
            }

            if (printPlansMode.equals(MetricsMode.PLAN)) {
                atPlans.forEach(plan -> printPlan(pw, plan));
            }

        } catch (Exception e) {
            log.error("Ошибка Проект {} ::: {}", projectId.toString(), manager, e);
        }
    }

    private static void collectInfoOnPlan(PlanAtInfo plan) {
        try {
            plan.proceedPlanAtInfo();
        } catch (Exception z) {
            log.error("Ошибка обрабоктки плана", z);
        }
    }

    private static void printPlan(PrintWriter pw, PlanAtInfo plan) {
        try {
            var printLineInfo =
                    Utils.toCsvString(plan.getProjectInfo().printInfo(), Utils.FIELD_DELIMITER, plan.printInfo());

            pw.print(printLineInfo);
            if (plan.getLink().contains("plans")) {
                try {
                    pw.print(Utils.toCsvString(Utils.FIELD_DELIMITER, plan.getPlanAnalyticInfo()));
                } catch (Exception e) {
                    log.error("Пока не сделаны данные по аналитике ранов, {}", plan.getLink());
                }
            }
        } catch (Exception z) {
            log.error("Ошибка обрабоктки плана", z);
        }
        pw.println("");
    }

    private static List<PlanAtInfo> collectPlans(ProjectInfo projInfo) {
        List<PlanAtInfo> lastAtPlansWithInfo;
        var lastAtRuns = ClientApi.getRuns(projInfo.getId(), MONTH_DEPTH);
        var atRelatedTestPlans = lastAtRuns.stream()
                .map(x -> x.getTestPlanId())
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        var lastAtPlans = atRelatedTestPlans.stream().limit(PLAN_THRESHOLD).collect(Collectors.toList());
        log.info("Найдено последних планов с АТ: {}", lastAtPlans.size());

        if (lastAtPlans.isEmpty()) {
            lastAtPlansWithInfo = lastAtRuns.stream()
                    .filter(x -> x.getTestPlanId() == null && x.getAutoTestsCount() > 30)
                    .limit(PLAN_THRESHOLD)
                    .map(el -> Utils.getPlanAtFromRun(projInfo, el))
                    .collect(Collectors.toList());
        } else {
            lastAtPlansWithInfo = lastAtPlans.stream()
                    .map(plan -> Utils.getPlanAt(projInfo, plan))
                    .collect(Collectors.toList());
        }
        return lastAtPlansWithInfo;
    }
}
