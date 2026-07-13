package ru.psb.at_integration;

import static ru.psb.at_integration.TaskGeneration.ATTDD_PROJECT;
import static ru.psb.at_integration.TaskGeneration.AT_TAG_AUTOMATIC;
import static ru.psb.naumen.service.NaumenTaskApi.readMapper;
import static ru.psb.testit.metrics.ClientApi.*;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.naumen.models.FindTaskModel;
import ru.psb.naumen.models.TaskState;
import ru.psb.naumen.service.NaumenApiService;
import ru.psb.testit.client.model.*;
import ru.psb.testit.metrics.ClientApi;
import ru.psb.testit.metrics.enums.AutomationStatuses;
import ru.psb.testit.metrics.helpers.WorkItemConverter;

@Slf4j
public class TaskProcessing {

    public static void main(String[] args) {
        String testItProject = args[0];
        String daysWhenUpdated = args[1];
        String task = args[2];
        String proj = args[3];
        String tags = args[4];

        var project = getProjectById(testItProject);

        end(project.getId(), task, proj, tags);
    }

    @SneakyThrows
    public static void end(UUID projUUID, String task, String proj, String tags) {
        String naumenTaskCreationResponse =
                NaumenApiService.instance().findTask(task, Map.of(proj, ATTDD_PROJECT, tags, AT_TAG_AUTOMATIC));
        var found = Arrays.asList(readMapper().readValue(naumenTaskCreationResponse, FindTaskModel[].class));
        var atTasksList = found.stream()
                .filter(x -> List.of(TaskState.PMrejected, TaskState.closed).stream()
                        .map(st -> st.name())
                        .toList()
                        .contains(x.getState()))
                .collect(Collectors.toUnmodifiableList());

        CustomAttributeModel customAttributeModel = ClientApi.getCustomAttributeModel("Статус автоматизации", projUUID);
        log.info("Найдено задач на АТ, для обновления статуса ТК {}", atTasksList);
        atTasksList.stream().forEach(taskModel -> {
            updateTestCaseState(taskModel, customAttributeModel);
        });
    }

    @SneakyThrows
    private static void updateTestCaseState(FindTaskModel taskModel, CustomAttributeModel customAttributeModel) {
        String desc = taskModel.getGMdescription();
        Pattern pattern = Pattern.compile("/tests/([^/?]+)");
        Matcher matcher = pattern.matcher(desc);
        try {
            String id = "74435"; // https://tsit-app1/projects/54149/tests/74435
            var wi = ClientApi.getWorkItemById(matcher.group(1));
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
