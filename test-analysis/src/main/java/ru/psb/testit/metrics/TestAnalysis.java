package ru.psb.testit.metrics;

import static java.util.stream.Collectors.toList;
import static ru.psb.naumen.service.NaumenTaskApi.*;
import static ru.psb.testit.metrics.ClientApi.*;
import static ru.psb.testit.metrics.helpers.Utils.getRegressSectionsWithChildren;
import static ru.psb.testit.metrics.helpers.Utils.intersection;
import static ru.psb.testit.metrics.helpers.WorkItemUtils.getAttributeValue;
import static ru.psb.testit.metrics.helpers.WorkItemUtils.getWorkItemsIdsFromTestPlan;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.jayway.jsonpath.JsonPath;
import java.io.File;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import ru.psb.naumen.Utils;
import ru.psb.naumen.copy_models.NaumenSimpleItem;
import ru.psb.naumen.copy_models.ProjectSearch;
import ru.psb.naumen.models.FindTaskModel;
import ru.psb.naumen.service.NaumenApiService;
import ru.psb.naumen.service.NaumenTaskApi;
import ru.psb.testit.client.model.*;
import ru.psb.testit.metrics.helpers.CsvHelper;
import ru.psb.testit.metrics.models.SectionWithInfo;

@Slf4j
public class TestAnalysis {

    private static final String IN_BOTH_MSG = "Задачи, содержатся в обеих выгрузках: \n{}";
    private static final String IN_NAUMEN_MSG = "Задачи в Naumen PR, но отсутствуют в TestIT: \n{}";
    private static final String IN_TMS_MSG = "Задачи в TestIT, но отсутствуют в Naumen PR: \n{}";

    private static final String NO_TC_WARNING = "Блокер_МК. Тест-кейсы по задаче отсутствуют в тест-плане %s";

    private static final String LINKED_TC_MESSAGE = "Тест-кейсы по задаче: %s";

    public static final String DEFAULT_REGEX = "(([a-z][a-z0-9]{1,20}-\\d+))";

    private static final Pattern PATTERN = // Pattern.compile("^([a-zA-Z]{3,12}-\\d+).*");
            Pattern.compile(DEFAULT_REGEX, Pattern.UNICODE_CHARACTER_CLASS | Pattern.CASE_INSENSITIVE);
    public static final String LIST_DELIMITER = ",; ";

    @SneakyThrows
    public static void checkReleaseByTestAnalysis(
            String projectId,
            String releaseVersion,
            String naumenProjectCode,
            boolean fromRM,
            boolean isSection,
            CheckBoxStates states,
            boolean updateBadTasks,
            boolean isCommentNeeded,
            String planIds) {

        List<TestPlanModel> testPlansFound = getTestPlanModels(releaseVersion, planIds, projectId);
        var tasksFromTMS = getTaskCodesFromTestIT(projectId, fromRM, isSection, testPlansFound);
        var naumenTasks = naumenSearchTasks(releaseVersion, naumenProjectCode, states);

        toCSVBean(releaseVersion, "NaumenTasksAt", naumenTasks);
        new ExcelReleaseReportGenerator().generateFoundTaskReport(releaseVersion, naumenTasks);

        var badTasksCodes = new ArrayList<String>();
        var notFoundInReleaseTasksCodes = new HashSet<String>();
        var intersection = matchTasks(
                naumenTasks, tasksFromTMS, releaseVersion, fromRM, badTasksCodes, notFoundInReleaseTasksCodes);

        var badTasks = new ArrayList<>(naumenTasks.stream()
                .filter(x -> badTasksCodes.contains(x.getPMcode()))
                .collect(toList()));

        printNotFoundReport(fromRM, releaseVersion, badTasks, notFoundInReleaseTasksCodes, naumenTasks, tasksFromTMS);

        if (updateBadTasks) {
            badTasks.stream().forEach(x -> updateTaskOnBadState(x, getPlanLinks(projectId, testPlansFound)));
        }

        if (!fromRM) {
            testCasesToPlanReview(
                    projectId, releaseVersion, isSection, isCommentNeeded, testPlansFound, naumenTasks, intersection);
        } else {
            commentOnTestCases(isCommentNeeded, tasksFromTMS, intersection, naumenTasks);
        }
    }

    private static void printNotFoundReport(
            boolean isRm,
            String releaseVersion,
            ArrayList<FindTaskModel> badTasks,
            HashSet<String> notFoundInReleaseTasksCodes,
            List<FindTaskModel> naumenTasks,
            List<TaskRelatedTMSModel> tasksFromTMS) {
        toCSVBean(releaseVersion, "NotFoundTasksAt", badTasks);
        List<FindTaskModel> notFoundInReleaseTasks = new ArrayList<>();
        if (!isRm) {
            notFoundInReleaseTasks = getTaskShortModelsByCodes(notFoundInReleaseTasksCodes);
        }
        new ExcelReleaseReportGenerator()
                .generateNotFoundTaskReport(releaseVersion, naumenTasks, notFoundInReleaseTasks, tasksFromTMS);
    }

    private static void commentOnTestCases(
            boolean isCommentNeeded,
            List<TaskRelatedTMSModel> tasksFromTMS,
            Collection<String> intersection,
            List<FindTaskModel> naumenTasks) {
        HashSet<String> addedComment = new HashSet<>();
        tasksFromTMS.stream().forEach(x -> {
            if (x.getTaskCodes().stream().anyMatch(code -> intersection.contains(code))) {
                x.setState("Тест-кейс присутствует в тест-плане");
                if (isCommentNeeded) {
                    var nTask = naumenTasks.stream()
                            .filter(nt -> x.getTaskCodes().contains(nt.getPMcode()))
                            .findFirst()
                            .get();
                    if (!addedComment.contains(nTask.getUUID())) {
                        updateTaskWithPlanSection(nTask.getUUID(), x.getSectionLink());
                        addedComment.add(nTask.getUUID());
                    }
                }
            } else {
                x.setState("Тест-кейс отсутствует в тест-плане");
            }
        });
    }

    private static void commentOnTestCases2(
            boolean isCommentNeeded,
            List<TaskRelatedTMSModel> tasksFromTMS,
            Collection<String> intersection,
            List<FindTaskModel> naumenTasks,
            List<TestPlanModel> planModels) {

        List<String> allWiInTps = planModels.stream()
                .flatMap(x -> getWorkItemsIdsFromTestPlan(x.getId()).stream().map(z -> z.toString()))
                .collect(toList());

        HashSet<String> addedComment = new HashSet<>();
        tasksFromTMS.stream().forEach(x -> {
            if (allWiInTps.stream().anyMatch(tpwi -> tpwi.equals(x.getUUID()))) {
                x.setState("Тест-кейс присутствует в тест-плане");
                if (isCommentNeeded) {
                    var nTask = naumenTasks.stream()
                            .filter(nt -> x.getTaskCodes().contains(nt.getPMcode()))
                            .findFirst()
                            .get();
                    if (!addedComment.contains(nTask.getUUID())) {
                        updateTaskWithPlanSection(nTask.getUUID(), x.getSectionLink());
                        addedComment.add(nTask.getUUID());
                    }
                }
            } else {
                x.setState("Тест-кейс отсутствует в тест-плане");
            }
        });
    }

    private static void testCasesToPlanReview(
            String projectId,
            String releaseVersion,
            boolean isSection,
            boolean isCommentNeeded,
            List<TestPlanModel> plans,
            List<FindTaskModel> naumenTasks,
            Collection<String> intersection) {
        var tasksFromTMSFromRm = getTaskCodesFromTestIT(projectId, true, isSection, null).stream()
                .filter(x -> x.getTaskCodes().stream().anyMatch(code -> naumenTasks.stream()
                        .map(nt -> nt.getPMcode())
                        .collect(toList())
                        .contains(code)))
                .collect(toList());
        if (isSection) {
            var allItems = getAllItems(projectId);
            var refStateModel = getCustomAttributeModel("References", projectId);

            tasksFromTMSFromRm = tasksFromTMSFromRm.stream()
                    .flatMap(sect -> allItems.stream()
                            .filter(wi -> wi.getSectionId().toString().equals(sect.getUUID()))
                            .map(x -> {
                                var task = getMappedTasks(Long.valueOf(projectId), x, refStateModel);
                                task.setTaskCodes(sect.getTaskCodes());
                                return task;
                            }))
                    .collect(toList());
        }

        commentOnTestCases2(isCommentNeeded, tasksFromTMSFromRm, intersection, naumenTasks, plans);

        toCSVBean(releaseVersion, "TestCaseToPlanReview", tasksFromTMSFromRm);

        new ExcelReleaseReportGenerator().generateTestPlanReviewReport(releaseVersion, tasksFromTMSFromRm);
    }

    public static void updateTaskWithPlanSection(String taskUUID, String link) {

        var taskComments = NaumenTaskApi.instance().getCommentsOnTask(taskUUID);
        if (taskComments.stream()
                .noneMatch(x -> x.getText().contains(String.format(LINKED_TC_MESSAGE, ""))
                        || x.getText().contains(link))) {
            String comment = String.format(LINKED_TC_MESSAGE, Utils.wrapLink(link));
            var obj = new JsonObject();
            obj.addProperty("@comment", comment);
            NaumenApiService.instance().editObject(taskUUID, obj.toString());
            log.debug("Обновлена здаача {}", taskUUID);
        }
    }

    public static void updateTaskOnBadState(FindTaskModel task, List<String> testPlanLinks) {
        var taskComments = NaumenTaskApi.instance().getCommentsOnTask(task.getUUID());

        if (taskComments.stream().noneMatch(x -> x.getText().contains(String.format(NO_TC_WARNING, "")))) {

            var body = new NaumenTaskApi().getTagUpdateBody(task, "PMtags$43473633");

            String comment = String.format(
                    NO_TC_WARNING,
                    String.join(
                            "",
                            testPlanLinks.stream().map(x -> Utils.wrapLink(x)).collect(toList())));

            var obj = JsonParser.parseString(body).getAsJsonObject();
            obj.addProperty("@comment", comment);
            NaumenApiService.instance().editObject("GMtask$203546813", obj.toString());
        }
    }

    private static List<TaskRelatedTMSModel> getTaskCodesFromTestIT(
            String uuid, boolean fromRM, boolean isSection, List<TestPlanModel> testPlansFound) {
        ProjectModel project = ClientApi.getProjectById(uuid);

        log.info("Получение данных по проекту {}", project.getName());
        var typeAttrModel = ClientApi.getCustomAttributeModel("Тип", project.getId());

        var sections = ClientApi.getSectionsByProject(project);

        var rootSections =
                sections.stream().filter(x -> x.getParentId() == null).collect(toList());

        var mappedSections = new ArrayList<>(getRegressSectionsWithChildren(sections, rootSections));
        List<TaskRelatedTMSModel> foundFromTMS;

        if (fromRM) {
            foundFromTMS = getTasksFromTMSProject(isSection, project, mappedSections);
        } else {
            foundFromTMS = getTasksFromTestPlans(isSection, project, mappedSections, testPlansFound);
        }

        if (isSection) {
            // TODO pass projectName
            foundFromTMS.forEach(sect -> {
                var matcher = PATTERN.matcher(sect.getName());
                if (matcher.find()) {
                    sect.setTaskCodes(Collections.singletonList(matcher.group(1)));
                }
            });
        }
        return foundFromTMS.stream()
                .filter(x -> x.getTaskCodes() != null && !x.getTaskCodes().isEmpty())
                .collect(Collectors.toUnmodifiableList());
    }

    private static List<TaskRelatedTMSModel> getTasksFromTMSProject(
            boolean isSection, ProjectModel project, ArrayList<SectionWithInfo> mappedSections) {
        List<TaskRelatedTMSModel> foundFromTMS;
        if (!isSection) {

            var allWorkItems =
                    new ArrayList<>(ClientApi.getAllItems(project.getId().toString()));
            // var res = allWorkItems.parallelStream().map(x ->
            // getWorkItemById(x.getId().toString())).collect(toList());
            // log.warn("{} {}", LocalDateTime.now(), res);

            log.info("Всего тест-кейсов в проекте: {}", allWorkItems.size());
            // условия отбора кейсов
            var sectUUIOD = mappedSections.stream().map(x -> x.getId()).collect(toList());
            var refStateModel = getCustomAttributeModel("References", project.getId());
            foundFromTMS = allWorkItems.stream()
                    // .filter(x -> sectUUIOD.contains(x.getSectionId()))
                    .map(x -> getMappedTasks(project.getGlobalId(), x, refStateModel))
                    .collect(toList());

        } else {
            foundFromTMS = mappedSections.stream()
                    .map(x -> TaskRelatedTMSModel.builder()
                            .UUID(String.valueOf(x.getId()))
                            .name(x.getName())
                            .isRM(true)
                            .projectGlobalId(project.getGlobalId())
                            .sectionUUID(String.valueOf(x.getId()))
                            .build())
                    .collect(Collectors.toList());
        }
        return foundFromTMS;
    }

    private static TaskRelatedTMSModel getMappedTasks(
            Long projectId, WorkItemShortModel x, CustomAttributeModel refStateModel) {
        return TaskRelatedTMSModel.builder()
                .UUID(String.valueOf(x.getId()))
                .name(x.getName())
                .isRM(false)
                .link(getUrl() + "/projects/" + projectId + "/tests/" + x.getGlobalId())
                .taskCodes(splitCodes(x.getAttributes(), refStateModel))
                .projectGlobalId(projectId)
                .sectionUUID(x.getSectionId().toString())
                .build();
    }

    private static List<String> splitCodes(Map<String, Object> attributes, CustomAttributeModel refStateModel) {
        var res = List.of(StringUtils.split(
                getAttributeValue(attributes, refStateModel)
                        .replaceAll("\n", "")
                        .replaceAll("\"", ""),
                LIST_DELIMITER));
        return res;
    }

    private static List<TaskRelatedTMSModel> getTasksFromTestPlans(
            boolean isSection,
            ProjectModel project,
            ArrayList<SectionWithInfo> mappedSections,
            List<TestPlanModel> testPlansFound) {
        List<TaskRelatedTMSModel> foundFromTMS;

        var planSuites = testPlansFound.stream()
                .flatMap(x -> getTestSuites(x.getId()).stream())
                .collect(Collectors.toSet());

        if (isSection) {
            foundFromTMS = planSuites.stream()
                    .map(x -> TaskRelatedTMSModel.builder()
                            .UUID(String.valueOf(x.getId()))
                            .name(x.getName())
                            .isRM(false)
                            .projectGlobalId(project.getGlobalId())
                            .build())
                    .peek(x -> {
                        var opted = mappedSections.stream()
                                .filter(sect -> sect.getName().equalsIgnoreCase(x.getName()))
                                .findFirst();
                        if (opted.isPresent()) {
                            x.setRM(true);
                            x.setUUID(opted.get().getId().toString());
                        }
                    })
                    .collect(Collectors.toList());
        } else {
            foundFromTMS = getTasksFromPlanReferences(project, planSuites);
        }

        return foundFromTMS;
    }

    private static List<TestPlanModel> getTestPlanModels(String releaseVersion, String planIds, String projectId) {
        var testPlans = getProjectPlans(projectId, true);

        List<String> planIdsList =
                List.of(StringUtils.split(planIds.replaceAll("\n", "").replaceAll("\"", ""), LIST_DELIMITER));

        var relVersList = List.of(StringUtils.split(releaseVersion, LIST_DELIMITER));

        List<TestPlanModel> testPlansFound = testPlans.stream()
                .filter(x -> !planIds.isEmpty()
                        ? planIdsList.contains(x.getGlobalId().toString())
                        : relVersList.contains(x.getName()))
                .collect(toList());

        log.warn("Найденные планы URL: \n{}", String.join("\n", getPlanLinks(projectId, testPlansFound)));
        return testPlansFound;
    }

    private static List<String> getPlanLinks(String projectId, List<TestPlanModel> testPlansFound) {
        return testPlansFound.stream()
                .map(x -> x.getGlobalId())
                .map(id -> ClientApi.getUrl() + "projects/" + projectId + "/test-plans/" + id)
                .collect(Collectors.toList());
    }

    private static List<TaskRelatedTMSModel> getTasksFromPlanReferences(
            ProjectModel project, Collection<TestSuiteV2TreeModel> planSuites) {
        List<TaskRelatedTMSModel> foundFromTMS;
        var ids = planSuites.stream().map(suite -> suite.getId().toString()).collect(Collectors.toList());
        var workItems = ClientApi.getAllItems(project.getId().toString());
        var planLastPoints = getPlanLastPoints(ids);

        List<TestPointWithLastResultModel> testPoints = ids.stream()
                .flatMap(x -> getListOfPoints(x, planLastPoints).stream())
                .collect(toList());
        var refStateModel = getCustomAttributeModel("References", project.getId());

        foundFromTMS = testPoints.stream()
                .peek(x -> log.error("{}", x.getWorkItemGlobalId()))
                .map(x -> TaskRelatedTMSModel.builder()
                        .UUID(String.valueOf(x.getWorkItemId()))
                        .name(x.getWorkItemName())
                        .isRM(false)
                        .link(getUrl() + "/projects/" + project.getGlobalId() + "/tests/" + x.getWorkItemGlobalId())
                        .taskCodes(getTaskCodesFromItem(x, workItems, refStateModel))
                        .projectGlobalId(project.getGlobalId())
                        .build())
                .collect(Collectors.toList());
        return foundFromTMS;
    }

    private static List<String> getTaskCodesFromItem(
            TestPointWithLastResultModel x, List<WorkItemShortModel> workItems, CustomAttributeModel refStateModel) {
        try {
            return splitCodes(
                    workItems.stream()
                            .filter(wi -> wi.getId().equals(x.getWorkItemId()))
                            .findFirst()
                            .get()
                            .getAttributes(),
                    refStateModel);
        } catch (Exception e) {
            log.error(
                    "Ошибка обработки т-к с целью получения references {}, вероятно т-к удален, TODO",
                    x.getWorkItemGlobalId());
            return List.of();
        }
    }

    public static void toCSVBean(String directory, String reportName, List objects) {
        String dir = directory
                .replaceAll("\\\\", "_")
                .replaceAll("/", "_")
                .replaceAll(";", "__")
                .replaceAll(" ", "_");

        Path.of(dir).toFile().mkdirs();

        CsvHelper.beanToCSV(
                objects,
                dir.concat(File.separator)
                        .concat(reportName)
                        .concat(LocalDateTime.now().format(DateTimeFormatter.ofPattern("_HH_mm")))
                        .concat(".csv"));
    }

    public static Collection<String> matchTasks(
            Collection<FindTaskModel> naumenTasks,
            List<TaskRelatedTMSModel> tasksFromTMS,
            String releaseVersion,
            boolean fromRM,
            ArrayList<String> badTasks,
            HashSet<String> notFoundTasks) {

        var tasksCodesInTestIt = tasksFromTMS.stream()
                .flatMap(x -> x.getTaskCodes().stream())
                .filter(Objects::nonNull)
                .collect(toList());

        var anyTask = tasksCodesInTestIt.stream().findAny().orElse("Берем код из описания");

        Function<FindTaskModel, String> getField;

        if (anyTask.contains("GMTask")) {
            getField = x -> x.getLink();
        } else {
            getField = x -> x.getPMcode();
        }

        var naumenTaskCodes = naumenTasks.stream().map(getField).collect(toList());

        Set<String> taskIds = naumenTaskCodes.stream().collect(Collectors.toSet());
        log.info("Задач в ТМС: {}, Задач в Naumen: {}", tasksCodesInTestIt.size(), naumenTasks.size());

        Set<String> result = naumenTaskCodes.stream()
                .distinct()
                .filter(tasksCodesInTestIt::contains)
                .collect(Collectors.toSet());

        log.warn(IN_BOTH_MSG, result);

        Set<String> differenceSetNaumenTasks = new HashSet<>(taskIds);
        differenceSetNaumenTasks.removeAll(tasksCodesInTestIt);

        notFoundTasks.addAll(tasksCodesInTestIt);
        notFoundTasks.removeAll(taskIds);

        log.debug("  Все Задачи в Naumen PR: {}", taskIds);
        log.debug("  Все Задачи, указанные в TestIT: {}", tasksCodesInTestIt);

        if (!differenceSetNaumenTasks.isEmpty()) {
            log.warn(IN_NAUMEN_MSG, differenceSetNaumenTasks);
        }

        if (!notFoundTasks.isEmpty() && !fromRM) {
            log.error(IN_TMS_MSG, notFoundTasks);
        }
        badTasks.addAll(differenceSetNaumenTasks);
        var intersection = intersection(tasksCodesInTestIt, naumenTaskCodes);

        var tmsTasks = tasksFromTMS.stream()
                .filter(x -> !fromRM || x.getTaskCodes().stream().anyMatch(code -> intersection.contains(code)))
                .collect(Collectors.toList());

        new ExcelReleaseReportGenerator().generateTestITTasksReport(releaseVersion, tmsTasks);
        toCSVBean(releaseVersion, "TestITTasks", tmsTasks);

        return intersection;
    }

    @SneakyThrows
    private static List<FindTaskModel> naumenSearchTasks(
            String releaseVersions, String project, CheckBoxStates states) {

        List<String> relVers = List.of(StringUtils.split(releaseVersions, LIST_DELIMITER));

        return relVers.stream()
                .flatMap(x -> getFindTaskModels(x, project, states).stream())
                .collect(toList());
    }

    @SneakyThrows
    private static List<FindTaskModel> getFindTaskModels(String releaseVersion, String project, CheckBoxStates states) {
        var naumenApiService = NaumenApiService.instance();
        String searchRelease = naumenApiService.find("PMrelease", Map.of("title", releaseVersion), "UUID,title", 0);
        String releaseUUID = JsonPath.parse(searchRelease).read("$.[0].UUID");
        if (searchRelease.length() > 100) {
            releaseUUID = getReleaseUUID(releaseVersion, project);
        }

        String searchTasksRes = naumenApiService.find(
                "GMtask",
                Map.of("PMfixRelease", releaseUUID, "PMheadProjCode", project),
                "UUID,title,PMsubject,state,PMcode,PMpsbTasktype,PMtags,PMcomponents,PMfixRelease",
                0);

        var allReleaseTasks = Arrays.asList(readMapper().readValue(searchTasksRes, FindTaskModel[].class));

        if (allReleaseTasks.size() > 2000) {
            allReleaseTasks = getFixedReleaseTasks(releaseVersion, naumenApiService, releaseUUID);
        }

        log.info("Всего задач с Исправить в релизе {}: {}", releaseVersion, allReleaseTasks.size());

        var foundTasks = applyTestAnalysisFiltering(releaseVersion, states, allReleaseTasks);

        return foundTasks;
    }

    private static String getReleaseUUID(String releaseVersion, String project) throws JsonProcessingException {
        String releaseUUID;
        String projectInfo = NaumenApiService.instance()
                .find(
                        "PMprojects",
                        Map.of("PMprojCode", project),
                        //                        "{" + "\"PMprojCode\":\"" + project + "\"" + "}",
                        "PMproduct,PMprojCode",
                        0);
        String productUUID = JsonPath.parse(projectInfo).read("$.[0].PMproduct.UUID");
        if (projectInfo.length() > 100) {
            List<ProjectSearch> projects = List.of(readMapper().readValue(projectInfo, ProjectSearch[].class));
            productUUID = projects.stream()
                    .filter(x -> x.getPMprojCode() != null && x.getPMprojCode().equals(project))
                    .findFirst()
                    .get()
                    .getPMproduct()
                    .getUUID();
        }

        String productInfo = NaumenApiService.instance().getByUuid(productUUID);
        var release = getReleaseFromProduct(releaseVersion, productInfo);
        releaseUUID = release.getUUID();
        return releaseUUID;
    }

    private static NaumenSimpleItem getReleaseFromProduct(String releaseVersion, String productInfo) {
        List<NaumenSimpleItem> releaseList =
                List.of(JsonPath.parse(productInfo).read("$.PMrelease", NaumenSimpleItem[].class));

        var release = releaseList.stream()
                .filter(x -> x.getTitle().equalsIgnoreCase(releaseVersion))
                .findFirst()
                .get();
        log.debug("Поиск релиза: {}, uuid {}", release.getTitle(), release.getUUID());
        return release;
    }

    private static List<FindTaskModel> getFixedReleaseTasks(
            String releaseVersion, NaumenApiService naumenApiService, String releaseUUID) {
        List<FindTaskModel> allReleaseTasks;
        var releaseInfo = naumenApiService.getByUuid(releaseUUID);
        List<NaumenSimpleItem> releaseItems =
                List.of(JsonPath.parse(releaseInfo).read("$.PMfixedTasks", NaumenSimpleItem[].class));

        allReleaseTasks = releaseItems.stream()
                .map(x -> getFindTaskModel(x.getUUID()))
                .filter(x -> x.getPMfixRelease().stream()
                        .findFirst()
                        .map(z -> z.getTitle())
                        .orElse("error")
                        .equals(releaseVersion))
                .collect(toList());
        return allReleaseTasks;
    }

    private static List<FindTaskModel> applyTestAnalysisFiltering(
            String releaseVersion, CheckBoxStates states, List<FindTaskModel> allReleaseTasks) {
        var foundTasks = allReleaseTasks.stream()
                .filter(x -> x.getPMpsbTasktype() != null)
                .filter(x -> List.of("Agile - User story", "Agile - Simple flow task", "Agile - Complex flow task")
                        .contains(x.getPMpsbTasktype().getTitle()))
                .filter(x -> !x.getPMpsbTasktype().getTitle().contains("Complex flow task")
                        || states.isComplexFlowTypeEnabled())
                .filter(x -> !x.getPMpsbTasktype().getTitle().contains("Simple flow task")
                        || states.isSimpleFlowTypeEnabled())
                .filter(x -> !x.getPMpsbTasktype().getTitle().contains("User story") || states.isUserStoryEnabled())
                .filter(x -> x.getPMtags().stream()
                        .noneMatch(tag -> tag.getTitle().equalsIgnoreCase("тестирование_не_требуется")))
                // .filter(x -> x.getPMcomponents().stream().noneMatch(comp ->
                // comp.getTitle().equalsIgnoreCase("Technical Debt")))
                .filter(x -> !x.getState().equalsIgnoreCase("PMrejected"))
                .collect(Collectors.toList());

        return foundTasks;
    }
}
