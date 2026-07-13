package ru.psb.testit.metrics.helpers;

import static java.util.stream.Collectors.toList;
import static ru.psb.testit.metrics.ClientApi.*;
import static ru.psb.testit.metrics.helpers.WorkItemUtils.filterWorkItemsByAttributeValue;

import java.util.*;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import ru.psb.testit.client.model.*;
import ru.psb.testit.metrics.ClientApi;
import ru.psb.testit.metrics.enums.AutomationStatuses;
import ru.psb.testit.metrics.enums.TestType;
import ru.psb.testit.metrics.models.*;

// TODO refact to concrete functional Util Classes
@Slf4j
@UtilityClass
public class Utils {

    public static final String FIELD_DELIMITER = "-----";
    public static final String CSV_DELIMITER = ";";
    private static ResourceBundle rb = ResourceBundle.getBundle(PROPERTY_FILE_PATH_SHORT);

    public static String toCsvString(Object... lines) {
        return Arrays.stream(lines).map(Object::toString).collect(Collectors.joining(CSV_DELIMITER));
    }

    public static String join(List<String> toJoin) {
        String joined = String.join(CSV_DELIMITER, toJoin);
        return joined.isBlank() ? "" : CSV_DELIMITER.concat(joined);
    }

    public static Set<SectionWithInfo> getRegressSectionsWithChildren(
            List<SectionWithInfo> allSections, List<SectionWithInfo> regressRoots) {
        ArrayList<SectionWithInfo> arrRoots = new ArrayList(regressRoots);
        List<UUID> ids = regressRoots.stream().map(x -> x.getId()).collect(toList());
        return allSections.stream()
                .filter(child -> ids.contains(child.getParentId()))
                .flatMap(x -> {
                    arrRoots.add(x);
                    arrRoots.addAll(getRegressSectionsWithChildren(allSections, List.of(x)));
                    return arrRoots.stream();
                })
                .collect(Collectors.toSet());
    }

    public static PlanAtInfo getPlanAtFromRun(ProjectInfo projectInfo, TestRunModel el) {
        var fullRun = ClientApi.getFullRunById(el.getId());
        PlanAtInfo atRunToPlan = new PlanAtInfo();
        atRunToPlan.setUuid(el.getId());
        atRunToPlan.setName(el.getName());
        atRunToPlan.setStartedDate(el.getStartedDate());
        atRunToPlan.setRuns(Set.of(fullRun));
        atRunToPlan.setProjectInfo(projectInfo);
        atRunToPlan.setLink(projectInfo
                .getTmsLink()
                .concat("/autotests/test-runs/")
                .concat(el.getId().toString()));
        return atRunToPlan;
    }

    public static Set<String> intersection(Collection<String> list1, Collection<String> list2) {
        Set<String> list = new HashSet<>();

        for (String t : list1) {
            if (list2.stream().anyMatch(anyValue -> anyValue.contains(t))) {
                list.add(t);
            }
        }

        return list;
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

    public static PlanAtInfo getPlanAt(ProjectInfo projectInfo, UUID planUUID) {
        var planInfo = new PlanAtInfo();
        try {
            var planRunsReq = ClientApi.getShortRunsByPlan(planUUID).stream()
                    .filter(x -> filterBadRuns(x))
                    .map(run -> ClientApi.getFullRunById(run.getId()))
                    .collect(Collectors.toSet());

            TestPlanModel tpModel = ClientApi.getTestPlanById(planUUID.toString());
            planInfo.setTestPlanModel(tpModel);
            planInfo.setName(tpModel.getName());
            planInfo.setLink(projectInfo.getTmsLink() + "/test-plans/" + tpModel.getGlobalId());

            planInfo.setRuns(planRunsReq);
            planInfo.setProjectInfo(projectInfo);
            planInfo.setUuid(planUUID);

        } catch (Exception e) {
            log.info("Не удалось обработать тестплан {}", planUUID, e);
        }
        return planInfo;
    }

    private static boolean filterBadRuns(TestRunModel x) {
        return !Objects.equals(x.getCreatedByUserName(), "Andrey Penzin");
    }

    @SneakyThrows
    public static ProjectInfo getProjectInfo(String projectId, String manager, String sectionRegex) {
        var project = ClientApi.getProjectById(projectId);
        var projInfoBuilder = ProjectInfo.builder().avgStabilityCalculated(-100.0);
        var projectUIOD = project.getId();
        log.info("Процессинг ::: {}, {} ", projectId, manager);

        var projLink = getUrl() + "projects/" + project.getGlobalId();

        log.info("Процессинг инфы по проекту ::: {}, {} ", projLink, project.getName());

        projInfoBuilder
                .manager(manager)
                .projectModel(project)
                .tmsLink(projLink)
                .globalId(project.getGlobalId())
                .desc(project.getDescription().replace("\n", "--").replace(CSV_DELIMITER, "--"))
                .name(project.getName())
                .id(projectUIOD);

        var workItems = ClientApi.getTestCases(projectUIOD);

        var allAutoTests = ClientApi.getAllAutoTests(projectUIOD);
        var prCases = project.getTestCasesCount();

        projInfoBuilder.autotests(allAutoTests).cases(workItems).testCases(prCases);

        var allSections = ClientApi.getSectionsByProject(project);
        Integer regressDirectoryItems = 0;
        try {
            var rootRegress = allSections.stream()
                    .filter(sect -> sect.getName().matches(sectionRegex))
                    .collect(toList());
            var sections = getRegressSectionsWithChildren(allSections, rootRegress);
            regressDirectoryItems = sections.stream()
                    .map(SectionWithInfo::getTestCaseCount)
                    .reduce(Integer::sum)
                    .orElse(0);
            String dirs = rootRegress.stream().map(x -> x.getName()).collect(Collectors.joining("--"));
            projInfoBuilder.foundRegressDirs(dirs);
            projInfoBuilder.regressSuites(sections);
        } catch (Exception e) {
            log.error("Проблема с поиском регрессионой папки в проекте ТМС {}", project.getName());
        }
        projInfoBuilder.regressDirectoryItems(regressDirectoryItems);

        infoByTypes(projectUIOD, workItems, allAutoTests, projInfoBuilder);

        return projInfoBuilder.build();
    }

    private static void infoByTypes(
            UUID projectId,
            List<WorkItemShortModel> workItems,
            List<AutoTestModel> allAutoTests,
            ProjectInfo.ProjectInfoBuilder projInfoBuilder) {
        var automAttrModel = getAutomationAttributeModel(projectId);
        var typeAttrModel = getCustomAttributeModel("Тип", projectId);

        var regress = filterWorkItemsByAttributeValue(workItems, typeAttrModel, TestType.REGRESS.getName());

        var automatedCases =
                workItems.stream().filter(WorkItemShortModel::getIsAutomated).collect(toList());

        var automated = automatedCases.size();

        var regressAutomated =
                regress.stream().filter(WorkItemShortModel::getIsAutomated).count();

        var noNeed = filterWorkItemsByAttributeValue(regress, automAttrModel, AutomationStatuses.NO_NEED.getName())
                .size();
        var blocked = filterWorkItemsByAttributeValue(regress, automAttrModel, AutomationStatuses.BLOCKED.getName())
                .size();
        var automatedStatus = filterWorkItemsByAttributeValue(
                        regress, automAttrModel, AutomationStatuses.AUTOMATED.getName())
                .size();
        var need = filterWorkItemsByAttributeValue(regress, automAttrModel, AutomationStatuses.NEED.getName())
                .size();

        var smokes = filterWorkItemsByAttributeValue(workItems, typeAttrModel, TestType.SMOKE.getName())
                .size();
        var integrationCases = filterWorkItemsByAttributeValue(workItems, typeAttrModel, TestType.INTEGRATION.getName())
                .size();
        var functionalTc = filterWorkItemsByAttributeValue(workItems, typeAttrModel, TestType.FUNCTIONAL.getName())
                .size();
        var excluded = filterWorkItemsByAttributeValue(workItems, typeAttrModel, TestType.EXCLUDED.getName())
                .size();

        var zeroRuns = allAutoTests.stream()
                .filter(x -> x.getStabilityPercentage() != null)
                .count();
        var totalStability = allAutoTests.stream()
                .filter(x -> x.getStabilityPercentage() != null)
                .map(x -> x.getStabilityPercentage())
                .reduce(0, Integer::sum);
        var perc = String.format("%.3f", (double) totalStability / zeroRuns);

        Integer regressDur = regress.stream()
                .map(wi -> wi.getDuration())
                .reduce(Integer::sum)
                .get();
        Integer regressDurOnAt = automatedCases.stream()
                .map(wi -> wi.getDuration())
                .reduce(Integer::sum)
                .orElse(0);

        projInfoBuilder
                .avgStability(perc)
                .regressManualDurAutomated(regressDurOnAt)
                .regressDur(regressDur)
                .excluded(excluded)
                .regressAutomated(regressAutomated)
                .regressCases(regress.size())
                .functional(functionalTc)
                .integrationCases(integrationCases)
                .smokes(smokes)
                .automatedUnits((long) allAutoTests.size())
                .need(need)
                .blocked(blocked)
                .atTc((long) automated)
                .noNeed(noNeed)
                .automatedStatus(automatedStatus);
    }

    public static CustomAttributeModel getAutomationAttributeModel(UUID projectId) {
        String defaultStatusName = "Статус автоматизации";
        if (rb.containsKey("status")) {
            defaultStatusName = rb.getString("status");
        }

        var automAttrModel = getCustomAttributeModel(defaultStatusName, projectId);
        if (automAttrModel.getId() == null) {
            automAttrModel = getCustomAttributeModel("status_auto", projectId);
        }
        return automAttrModel;
    }

    @SneakyThrows
    public static Set<String> getProjectSteps(String projectId) {
        var project = getProjectById(projectId);
        var ats = ClientApi.getAllAutoTests(project.getId()).stream().limit(30).collect(toList());

        Set<String> steps = ats.stream()
                .map(x -> ClientApi.getAutoTestById(x.getGlobalId()))
                .flatMap(at -> at.getSteps().stream().map(step -> step.getTitle()))
                .collect(Collectors.toSet());
        // TODO REMOVE LINKS and FILE to template (some parametrization)

        return steps;
    }
}
