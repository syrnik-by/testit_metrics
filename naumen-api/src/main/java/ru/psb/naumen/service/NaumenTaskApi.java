package ru.psb.naumen.service;

import static java.util.regex.Pattern.CASE_INSENSITIVE;
import static ru.psb.naumen.service.NaumenApiService.TASKS_ATTRS;
import static ru.psb.naumen.service.NaumenApiService.getUUIDLink;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.google.gson.Gson;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.naumen.configuration.MyPropertyNamingStrategy;
import ru.psb.naumen.copy_models.*;
import ru.psb.naumen.models.Comment;
import ru.psb.naumen.models.FindTaskModel;

@Slf4j
public class NaumenTaskApi {

    NaumenApiService naumenApiService = NaumenApiService.instance();

    // Зелинская Полина Германовна
    static final String mevUser = "employee$112516";

    Pattern pattern =
            Pattern.compile("Release_[0-9]{4}\\.\\d{1,2}.\\d{1,2}", Pattern.UNICODE_CHARACTER_CLASS | CASE_INSENSITIVE);

    static NaumenTaskApi instance = new NaumenTaskApi();

    public static NaumenTaskApi instance() {
        return instance;
    }

    @SneakyThrows
    public String copyTask(
            String destinationProj, String taskUUID, String parent, boolean withChild, String newReleaseName) {

        var link = "Не удалось скопировать задачу, см лог";

        try {
            var proj = new NaumenSimpleItem();
            proj.setUUID(destinationProj);

            NaumenFullTaskGet oldTask =
                    readMapper().readValue(naumenApiService.getByUuid(taskUUID), NaumenFullTaskGet.class);

            if (oldTask.isRemoved()) {
                log.info("Задача {} в архиве, копирование пропущено", oldTask.getPMcode());
                return "Задача из архива";
            }

            NaumenSimpleItem responsible = oldTask.getResponsible();
            String metaClass = oldTask.getMetaClass();
            responsible.setMetaClass(null);
            responsible.setTitle(null);

            NaumenSimpleItem author = oldTask.getAuthor();
            if (author != null) {
                author.setTitle(null);
                author.setMetaClass(null);
            }

            String newTaskTitle = getNewTaskTitle(newReleaseName, oldTask.getPMsubject());

            NaumenCodeItem pMpriority = new NaumenCodeItem();
            pMpriority.setUUID(oldTask.getPMpriority().getUUID());
            oldTask.setPMpriority(pMpriority);
            oldTask.setEmplPost(null);
            // TODO только для тестового проекта
            if (destinationProj.equals("PMprojects$21929402")) {
                oldTask.setPMheadProj(proj);
                oldTask.setPMlinkedProj(List.of(proj));
                responsible.setUUID(mevUser);

                NaumenSimpleItem responsibleTeam = new NaumenSimpleItem();
                responsibleTeam.setUUID("team$21929602");
                oldTask.setPMreporterJira(responsible);
                oldTask.setResponsibleTeam(responsibleTeam);
                // oldTask.setCreationDate(null);
                //  newTaskTitle = "test";
                // oldTask.setNumber(null);
            }
            oldTask.setState(null);
            oldTask.setPMplanWorkRec(null);
            oldTask.setPMcounterState(null);
            oldTask.setAuthor(author);
            oldTask.setCountTimer(null);
            oldTask.setPMresolution(null);
            oldTask.setPMlinkDocKMS(null);
            oldTask.setPMsubject(null);
            oldTask.setResponsible(responsible);
            oldTask.setResponsibleEmployee(responsible);
            oldTask.setPMsubject(newTaskTitle);
            oldTask.setPMtimeInStatus(null);
            oldTask.setGMtimeZone(null);
            oldTask.setPMserviceTime(null);
            oldTask.setTitle(null);
            oldTask.setPMoverdue(null);
            oldTask.setPMworkRecords(null);
            oldTask.setGMdateDecision(null);
            oldTask.setState(null);
            oldTask.setUUID(null);
            oldTask.setMetaClass(null);
            TaskMapperImpl taskMapper = new TaskMapperImpl();

            var taskPost = taskMapper.taskGetToTaskPostDTO(oldTask);

            // только для тестов
            if (destinationProj.equals("PMprojects$21929402")) {
                taskPost.setPMrespOU(null);
                taskPost.setCenter(null);
                taskPost.setDepartment(null);
                taskPost.setAuthor(mevUser);
            }
            taskPost.setPMfile(null);
            taskPost.setPMtags(null);
            taskPost.setPMparent(parent);
            String body = writeMapper().writeValueAsString(taskPost);

            var response = naumenApiService.create(metaClass, body, "");

            NaumenFullTaskGet newTask;
            // чтобы не грузить naumen поиском задачиц
            String naumenTaskCreationResponse = naumenApiService.find(
                    "GMtask", Map.of("PMheadProj", destinationProj, "PMsubject", newTaskTitle), TASKS_ATTRS, 0);

            NaumenFullTaskGet[] found = readMapper().readValue(naumenTaskCreationResponse, NaumenFullTaskGet[].class);
            newTask = Arrays.stream(found).reduce((first, second) -> second).orElse(null);

            log.info("Создана задача {}, {}, {}", newTask.getUUID(), newTask.getPMcode(), newTask.getPMsubject());
            if (withChild) {
                copyChilds(oldTask, newTask, newReleaseName, destinationProj);
            }
            link = newTask.link();

        } catch (Exception exception) {
            log.error(
                    "Не удалось скопировать задачу" + getUUIDLink(taskUUID) + ", произведите операцию вручную",
                    exception); // TODO
        }
        return link;
    }

    public static ObjectMapper readMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(MapperFeature.ACCEPT_CASE_INSENSITIVE_PROPERTIES, true);
        mapper.configure(SerializationFeature.WRITE_NULL_MAP_VALUES, false);
        mapper.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        return mapper;
    }

    public static ObjectMapper writeMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(SerializationFeature.WRITE_NULL_MAP_VALUES, false);
        mapper.setSerializationInclusion(JsonInclude.Include.NON_DEFAULT);
        mapper.setPropertyNamingStrategy(new MyPropertyNamingStrategy());
        return mapper;
    }

    public void copyChilds(
            NaumenFullTaskGet parentTask, NaumenFullTaskGet newParent, String newReleaseName, String destProj) {

        parentTask.getPMlinkedTasks().stream().forEach(x -> {
            copyTask(destProj, x.getUUID(), newParent.getUUID(), true, newReleaseName);
        });
    }

    private String getNewTaskTitle(String newReleaseName, String oldTaskName) {

        if (newReleaseName.isBlank()) {
            return oldTaskName;
        }

        String newTitle;
        var matcher = pattern.matcher(oldTaskName);
        if (matcher.find()) {
            newTitle = matcher.replaceFirst(newReleaseName);
        } else {
            var index = oldTaskName.indexOf('.');

            if (index > 0) {
                newTitle = oldTaskName
                        .substring(0, index)
                        .concat(" ")
                        .concat(newReleaseName)
                        .concat(oldTaskName.substring(index));
            } else newTitle = oldTaskName.concat(" ").concat(newReleaseName);
        }
        return newTitle;
    }

    @SneakyThrows
    public String getTagUpdateBody(FindTaskModel task, String tagUUID) {

        var tagUUIDs = task.getPMtags().stream().map(x -> x.getUUID()).collect(Collectors.toSet());
        tagUUIDs.add(tagUUID);

        String newTags = "{ \"PMtags\": " + new Gson().toJson(tagUUIDs) + "}";

        return newTags;
    }

    @SneakyThrows
    public static List<Comment> getCommentsOnTask(String taskUUID) {
        String response =
                NaumenApiService.instance().find("comment", Map.of("source", taskUUID), "UUID,source,text", 0);

        Comment[] found = readMapper().readValue(response, Comment[].class);
        return List.of(found);
    }

    @SneakyThrows
    public static FindTaskModel getFindTaskModel(String uuid) {
        return findTaskByCode(NaumenApiService.instance().getByUuid(uuid, TASKS_ATTRS));
    }

    @SneakyThrows
    public static List<FindTaskModel> getTaskShortModelsByCodes(Collection<String> codes) {

        return codes.stream().map(taskCode -> findTaskByCode(taskCode)).collect(Collectors.toList());
    }

    @SneakyThrows
    private static FindTaskModel findTaskByCode(String taskCode) {
        var response = NaumenApiService.instance().find("GMtask", Map.of("PMcode", taskCode), TASKS_ATTRS, 0);

        return Arrays.stream(readMapper().readValue(response, FindTaskModel[].class))
                .findFirst()
                .orElse(new FindTaskModel()
                        .toBuilder()
                                .PMcode(taskCode)
                                .title("Задача с кодом " + taskCode + " не найдена!")
                                .build());
    }
}
