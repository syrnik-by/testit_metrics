package ru.psb.at_integration;

import static java.util.stream.Collectors.toList;
import static ru.psb.naumen.service.NaumenTaskApi.readMapper;
import static ru.psb.naumen.service.NaumenTaskApi.writeMapper;
import static ru.psb.testit.metrics.ClientApi.*;
import static ru.psb.testit.metrics.helpers.WorkItemUtils.*;

import com.fasterxml.jackson.core.JsonProcessingException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.naumen.models.FindTaskModel;
import ru.psb.naumen.models.PriorityNaumen;
import ru.psb.naumen.models.TaskState;
import ru.psb.naumen.service.NaumenApiService;
import ru.psb.testit.client.model.*;
import ru.psb.testit.metrics.ClientApi;
import ru.psb.testit.metrics.enums.AutomationStatuses;
import ru.psb.testit.metrics.enums.TestType;
import ru.psb.testit.metrics.helpers.SysPropertyUtils;
import ru.psb.testit.metrics.helpers.Utils;
import ru.psb.testit.metrics.helpers.WorkItemConverter;

@Slf4j
public class TaskGeneration {

    public static final String tagAtDev = "PMtags$8189219";
    public static final String atCenter = "ou$19285217";
    public static final String atFunc = "GMdirectory$4510845";

    public static final String atDriver = "PMproducts$4514024";

    // если 0 - то вычитывать все что можно.
    public static final int MAX_TASKS_PER_PROJ = SysPropertyUtils.getInteger("MAX_TASKS_PER_LEAD", "2");

    public static final int taskCreationMode = SysPropertyUtils.getInteger("CREATION_MODE", "1");

    public static final String PM_PROCESS_UUIO = "GMdirectory$4511370";

    public static final String ATTDD_PROJECT = "PMprojects$21929402"; // "PMprojects$920015";

    public static final String simpleTaskType = "PMibtask$51632";

    public static final String subTaskType = "PMibtask$51631";

    public static final String epicTaskType = "PMibtask$51630";
    // TODO bankProejct
    public static final String DRBP_AT_TAG_AUTOMATIC = "PMtags$45956715";

    public static final String AT_TAG_AUTOMATIC = "PMtags$162797353";
    public static final String AT_LINK_DESCRIPTION = "Задача на АТ";

    public static void main(String[] args) {
        String leadUUID = args[0];
        String nprProject = args[1];
        String projectId = args[2];
        int daysFromUpdate = Integer.parseInt(args[3]);
        String projectTag = args[4];
        createPeriodTasks(leadUUID, projectId, "ATTDD", nprProject, projectTag, daysFromUpdate);
    }

    @SneakyThrows
    public static void createPeriodTasks(
            String leadUUID,
            String testItProjectId,
            String nprCode,
            String projectUUID,
            String projectTag,
            int daysFromUpdate) {

        var project = getProjectById(testItProjectId);
        var cases = getTestCasesToProcess(
                project.getGlobalId().toString(),
                OffsetDateTime.now().minusDays(0),
                OffsetDateTime.now().minusDays(daysFromUpdate));

        if (cases.isEmpty()) {
            throw new RuntimeException("Не отобралось кейсов по заданным условиям");
        }

        List<String> createdTasks = new ArrayList<>();
        // TODO filter only opened tasks for
        String description = "Список отобранных ТК для АТ в подзадачах";
        if (taskCreationMode == 1) {
            // TODO красивые отступы //https://alm.headoffice.psbank.local/sd/operator/#uuid:GMtask$175365693
            description = "Тест-кейсы на автоматизацию для проекта %s : ".formatted(project.getName());
            description += cases.stream()
                    .map(x -> getFormattedTestCaseName(x) + "\n" + getLink(x, project))
                    .collect(Collectors.joining("\n\n"));
        } else {
            cases.forEach(tCase -> {
                var atTask = crateAtTask(leadUUID, projectUUID, tCase, project, projectTag);
                createdTasks.add(atTask.getUUID());
            });
        }
        // Note - дата создания
        String subj = "Эпик на автоматизацию проекта '%s' на Спринт [%s]".formatted(project.getName(), LocalDate.now());
        var parentTask = createSprintTask(leadUUID, projectUUID, createdTasks, description, subj);
    }

    private static FindTaskModel crateAtTask(
            String leadUUID, String projectUUID, WorkItemModel tCase, ProjectModel project, String projectTag) {
        String name = getFormattedTestCaseName(tCase);
        String subjectForAtTask = "Автоматизация ТК %s".formatted(name);
        String link = getLink(tCase, project);
        String priorityUUID = PriorityNaumen.filterByName(getAttributeValue(tCase.getAttributes(), null))
                .getUuid();
        List<String> tagList = List.of(tagAtDev, AT_TAG_AUTOMATIC, projectTag);

        if (!projectUUID.equals(ATTDD_PROJECT)) {
            tagList.add(DRBP_AT_TAG_AUTOMATIC);
        }

        var taskForAutomation = AtNaumenTaskModel.builder()
                .center(List.of(atCenter))
                .PMprocess(PM_PROCESS_UUIO)
                // .PMparent(parentTask.getUUID())
                .GMdescription(wrapLink(link))
                .PMsubject(subjectForAtTask)
                .PMdriverComp(atDriver)
                .PMfunctionNDM(atFunc)
                .PMtags(tagList)
                .responsible(leadUUID)
                .responsibleEmployee(leadUUID)
                .PMreporterJira(leadUUID)
                .GMsubscribers(List.of(leadUUID))
                .PMpsbTasktype(subTaskType)
                .PMlinkedProj(List.of(projectUUID))
                .PMheadProj(projectUUID)
                .PMpriority(priorityUUID)
                // .PMfunctionNDM()
                // .PMpriority()
                .build();
        var atTask = createTask(taskForAutomation);
        // TODO update TMS after task creation disabled
        // addLinkToCase(tCase, atTask.getLink());
        return atTask;
    }

    private static String getFormattedTestCaseName(WorkItemModel tCase) {
        return "["
                + (tCase.getName().contains(tCase.getGlobalId().toString())
                        ? tCase.getName()
                        : tCase.getGlobalId().toString().concat("] [").concat(tCase.getName()))
                + "]";
    }

    private static String getLink(WorkItemModel x, ProjectModel project) {
        return ClientApi.getUrl() + "projects/" + project.getGlobalId() + "/tests/" + x.getGlobalId();
    }

    private static FindTaskModel createSprintTask(
            String leadUUID,
            String projectUUID,
            List<String> createdTasks,
            String description,
            String subjectForLeadTask)
            throws JsonProcessingException {
        // создание задачи на Лида

        String naumenTaskCreationResponse = NaumenApiService.instance()
                .findTask("GMtask", Map.of("PMheadProj", projectUUID, "PMsubject", subjectForLeadTask));

        FindTaskModel parentTask;
        if (readMapper().readValue(naumenTaskCreationResponse, FindTaskModel[].class).length == 0) {
            var leadTask = AtNaumenTaskModel.builder()
                    .center(List.of(atCenter))
                    .PMprocess(PM_PROCESS_UUIO)
                    .PMfunctionNDM(null)
                    .PMsubject(subjectForLeadTask)
                    .GMdescription(description)
                    .responsible(leadUUID)
                    .responsibleEmployee(leadUUID)
                    .PMreporterJira(leadUUID)
                    .PMlinkedProj(List.of(projectUUID))
                    .PMheadProj(projectUUID)
                    .PMtags(List.of(AT_TAG_AUTOMATIC))
                    .GMsubscribers(List.of(leadUUID))
                    .PMpsbTasktype(epicTaskType)
                    .PMlinkedTasks(createdTasks)
                    .build();

            parentTask = createTask(leadTask);

        } else {
            FindTaskModel[] found = readMapper().readValue(naumenTaskCreationResponse, FindTaskModel[].class);

            parentTask = Arrays.stream(found).reduce((first, second) -> second).orElse(null);
        }
        log.info("Задача-эпик {}", parentTask.getLink());
        return parentTask;
    }

    @SneakyThrows
    public static void end(UUID projUUID) {
        String naumenTaskCreationResponse = NaumenApiService.instance()
                .findTask("GMtask", Map.of("PMheadProj", ATTDD_PROJECT, "PMtags", AT_TAG_AUTOMATIC));
        var found = Arrays.asList(readMapper().readValue(naumenTaskCreationResponse, FindTaskModel[].class));
        var atTasksList = found.stream()
                .filter(x -> List.of(TaskState.PMrejected, TaskState.closed).stream()
                        .map(st -> st.name())
                        .toList()
                        .contains(x.getState()))
                .collect(Collectors.toUnmodifiableList());

        Pattern pattern =
                Pattern.compile("(https://\\S+/(\\d+))", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);

        CustomAttributeModel customAttributeModel = ClientApi.getCustomAttributeModel("Статус автоматизации", projUUID);
        log.info("Найдено здаач на АТ, для обновления статуса ТК {}", atTasksList);
        atTasksList.stream().forEach(taskModel -> {
            updateTestCaseState(taskModel, pattern, customAttributeModel);
        });
    }

    @SneakyThrows
    private static void updateTestCaseState(
            FindTaskModel taskModel, Pattern pattern, CustomAttributeModel customAttributeModel) {
        String desc = taskModel.getGMdescription();
        Matcher matcher = pattern.matcher(desc);
        try {
            String id = "74435"; // matcher.group(2);
            id = "74435"; // https://tsit-app1/projects/54149/tests/74435
            var wi = ClientApi.getWorkItemById(id);
            var newState = updateState(wi, taskModel.getState(), customAttributeModel);

            log.info("Статус т-к обновлен {} ", wi.getGlobalId());

            workItemsApi.updateWorkItemWithHttpInfo(WorkItemConverter.workItemModelToWorkItemPutModel(newState));
        } catch (Exception e) {
            log.info(
                    "Не удалось обновить Статус автоматизациия для {}: Проверьте формат ссылки в задаче",
                    taskModel.getLink(),
                    e);
        }
    }

    public static String wrapLink(String link) {
        return """
                    <div>
                     	<a href="%s"
                         target="_top" style="user-select: auto;" fr-original-style="">
                         %s</a>
                    </div>
                """
                .formatted(link, link)
                .trim();
    }

    @SneakyThrows
    public static void addLinkToCase(WorkItemModel model, String link) {

        //  WorkItemModel model = workItemsApi.getWorkItemById(wi.getId().toString(), null, null);
        model = workItemsApi.getWorkItemById("001764ae-60e6-4917-a519-0b5c1a0b6f6d", null, null);

        // TODO remove https://tsit-app1/projects/300/tests/411370

        WorkItemPutModel putItem = WorkItemConverter.workItemModelToWorkItemPutModel(model);

        LinkPutModel itemToUpdate = new LinkPutModel();
        itemToUpdate.setUrl(link);
        itemToUpdate.setDescription(AT_LINK_DESCRIPTION);
        itemToUpdate.setType(LinkType.RELATED);

        var putList = putItem.getLinks();
        if (!putList.contains(itemToUpdate)) {
            putList.add(itemToUpdate);
            putItem.setLinks(putList);
            try {
                workItemsApi.updateWorkItemWithHttpInfo(putItem);
            } catch (Exception e) {
                log.error("Ошибка обновления ссылок для тест-кейса {}", model.getGlobalId());
                throw e;
            }
        }
    }

    @SneakyThrows
    private static FindTaskModel createTask(AtNaumenTaskModel task) {
        String naumenTaskCreationResponse;
        String body = writeMapper().writeValueAsString(task);
        NaumenApiService.instance().create("GMtask$PMsubivTask", body);
        naumenTaskCreationResponse = NaumenApiService.instance()
                .findTask("GMtask", Map.of("PMheadProj", task.getPMheadProj(), "PMsubject", task.getPMsubject()));

        FindTaskModel[] found = readMapper().readValue(naumenTaskCreationResponse, FindTaskModel[].class);
        FindTaskModel createdTask =
                Arrays.stream(found).reduce((first, second) -> second).orElse(null);

        log.info("Создана задача {} : {}", createdTask.getPMcode(), createdTask.getLink());
        return createdTask;
    }

    @SneakyThrows
    public static List<WorkItemModel> getTestCasesToProcess(
            String uuid, OffsetDateTime createdTo, OffsetDateTime updatedFrom) {

        ProjectModel project = ClientApi.getProjectById(uuid);
        log.info("Начало обработки проекта {}", project.getName());

        var atAttrModel = Utils.getAutomationAttributeModel(project.getId());
        var typeAttrModel = ClientApi.getCustomAttributeModel("Тип", project.getId());
        var caseStateAttrModel = getCustomAttributeModel("Статус сценария", project.getId());

        var workItems = ClientApi.getTestCases(project.getId());
        log.info("Всего тест-кейсов в проекте: {}", workItems.size());
        // условия отбора кейсов
        //   Predicate<WorkItemShortModel> predicate = getWorkItemProjectFilterPredicate(project, sections,
        // typeAttrModel);

        // TODO остается вопрос по необходимаости включения автоматизированных т-к
        // TODO пока что все требуащие АТ, но созданные за месяц
        // TODO фильтр по сслыкам придумать, (так как наличие ссылки еще не значит что там задача для АТ)

        workItems = workItems.stream()
                // .filter(x -> !x.getIsAutomated())
                .filter(x -> !getAttributeValue(x, atAttrModel).isEmpty())
                .filter(x -> getAttributeValue(x, atAttrModel).equals(AutomationStatuses.NEED.getName()))
                .filter(x -> List.of(TestType.REGRESS.getName(), TestType.SMOKE.getName())
                        .contains(getAttributeValue(x, typeAttrModel)))
                .filter(x -> x.getModifiedDate().isAfter(updatedFrom))
                .collect(Collectors.toList());

        // TODO не работает с токеном, только логопасс
        //  var filteredWorkItemsWithHistory = workItems.parallelStream()
        //          .map(wi -> new WorkItemWithHistory(
        //                  wi,
        //                  ClientApi.getWorkItemHistoryOnDays(
        //                          wi.getId(), updatedFrom, LocalDate.now().atTime(OffsetTime.MAX))))
        //          .collect(Collectors.toList());
        //
        //  LinkedList<OffsetDateTime> dateTimes = new LinkedList<>();
        //
        //  var wiStates = filteredWorkItemsWithHistory.stream()
        //          .parallel()
        //          .map(wi -> new TestCaseStates(
        //                  wi.getWorkItem().getId(),
        //                  mapToStates(wi, atAttrModel, typeAttrModel, caseStateAttrModel, dateTimes)))
        //          .filter(x -> x.getStates().stream()
        //                  .anyMatch(st -> st.getAutomationStatus().equals(AutomationStatuses.TO_UPDATE)
        //                          && st.getDate().isAfter(updatedFrom)))
        //          .collect(toList());
        //
        //  filteredWorkItemsWithHistory = filteredWorkItemsWithHistory.stream().filter(
        //                  itemH -> wiStates.stream().anyMatch(state -> state.getId() == itemH.getWorkItem().getId()))
        //          .toList();
        log.info("Тест кейсов до фильтрации по ссылкам: {} \n", workItems.size());

        var filteredWorkItems = workItems.stream()
                // .filter(predicate)
                .limit(MAX_TASKS_PER_PROJ)
                .map(wih -> ClientApi.getWorkItemById(wih.getId().toString()))
                .filter(wi -> wi.getLinks().stream()
                        .noneMatch(x -> x.getType() != LinkType.RELATED
                                && x.getUrl().toLowerCase().contains("alm")
                                && x.getDescription() == AT_LINK_DESCRIPTION))
                .collect(toList());
        log.info("Тест кейсов соответствующих условиям: {} \n", workItems.size());
        log.info("Будет создано задач на АТ {}: {}", createdTo, filteredWorkItems.size());
        return filteredWorkItems;
    }

    @SneakyThrows
    public static WorkItemModel updateState(
            WorkItemModel model, String atTaskStatus, CustomAttributeModel attributeModel) {

        var attributes = model.getAttributes();

        CustomAttributeOptionModel customAttributeOptionModel;
        if (atTaskStatus.equals(TaskState.PMrejected.name())) {
            customAttributeOptionModel = attributeModel.getOptions().stream()
                    .filter(x -> x.getValue().equals(AutomationStatuses.BLOCKED.getName()))
                    .findFirst()
                    .get();
        } else {
            customAttributeOptionModel = attributeModel.getOptions().stream()
                    .filter(x -> x.getValue().equals(AutomationStatuses.AUTOMATED.getName()))
                    .findFirst()
                    .get();
        }

        attributes.put(attributeModel.getId().toString(), customAttributeOptionModel.getId());
        model.setAttributes(attributes);
        return model;
    }
}
