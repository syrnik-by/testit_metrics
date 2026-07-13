package ru.psb.testit.metrics.models;

import static ru.psb.testit.metrics.enums.AutomationStatuses.*;
import static ru.psb.testit.metrics.enums.TestType.*;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Data;
import org.apache.commons.lang3.time.DurationFormatUtils;
import ru.psb.testit.client.model.AutoTestModel;
import ru.psb.testit.client.model.ProjectModel;
import ru.psb.testit.client.model.WorkItemShortModel;
import ru.psb.testit.metrics.helpers.Utils;

@Data
@Builder
public class ProjectInfo {
    List<AutoTestModel> autotests;
    List<WorkItemShortModel> cases;

    Integer regressDur;
    Integer regressManualDurAutomated;

    ProjectModel projectModel;
    Set<SectionWithInfo> regressSuites;
    UUID id;
    Long globalId;
    String avgStability;
    Double avgStabilityCalculated;

    Integer testCases;
    Long atTc;
    String desc;
    String manager;
    String tmsLink;
    Long regressAutomated;
    Integer regressDirectoryItems = 0;
    String foundRegressDirs = "";
    String name;
    Integer blocked;
    Long automatedUnits;
    Integer noNeed;
    Integer automatedStatus;
    Integer need;
    Integer smokes;
    Integer integrationCases;
    Integer functional;
    Integer excluded;
    Integer regressCases;

    public String printMainInfo() {
        return Utils.toCsvString(name, manager, tmsLink, desc);
    }

    public String printInfo() {
        return Utils.toCsvString(
                printMainInfo(),
                automatedUnits,
                testCases,
                foundRegressDirs,
                regressDirectoryItems,
                regressCases,
                DurationFormatUtils.formatDuration(regressDur * 1000, "HH:mm"),
                atTc,
                regressAutomated,
                DurationFormatUtils.formatDuration(regressManualDurAutomated * 1000, "HH:mm"),
                String.format("%.3f", (double) atTc / regressCounter() * 100),
                // String.format("%.3f", ((double) automatedStatus / regressCounter() * 100)),
                String.format("%.3f", ((double) regressAutomated / regressCases * 100)),
                avgStability,
                String.format("%.3f", (avgStabilityCalculated * 100)),
                smokes,
                integrationCases,
                excluded,
                functional,
                noNeed,
                blocked,
                automatedStatus,
                need);
    }

    public static String projectHeaders;

    public static String projectMainHeaders = Utils.toCsvString("Проект", "Рук Отдела", "Ссылка в TMS", "Описание");

    static {
        projectHeaders = Utils.toCsvString(
                projectMainHeaders,
                "Элементов АТ",
                "Число Тест-кейсов",
                "Папки регрессионной модели",
                "Тест-кейсов в папке регрессионной модели (плохо с покрытием так как вразнобой данные)",
                REGRESS.getDesc(),
                "Длительность всего ручного регресса",
                "ТК связанных с АТ (ракета)",
                "Автоматизировано ТК в регресс модели",
                "Длительность ручного регресса для автоматизированных тест-кейсов",
                "Возможный Процент покрытия ??",
                // "Покрытие Ракета ??",
                "Покрытие Ракета к регрессионным т-к ??",
                "Средняя стабильность АТ проекта по калькуляции TestIT",
                "Средняя стабильность АТ проекта за последние месяцы",
                SMOKE.getDesc(),
                INTEGRATION.getDesc(),
                EXCLUDED.getDesc(),
                FUNCTIONAL.getDesc(),
                NO_NEED.getName(),
                BLOCKED.getName(),
                AUTOMATED.getName(),
                NEED.getName());
    }

    private long regressCounter() {
        if (regressDirectoryItems > 0) return getAtRegressOnDir();
        return regressCases - noNeed - blocked;
    }

    private long getAtRegressOnDir() {
        var sections = regressSuites.stream().map(SectionWithInfo::getId).collect(Collectors.toList());
        return cases.stream().filter(x -> sections.contains(x.getSectionId())).count();
    }
}
