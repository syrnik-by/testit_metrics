import static ru.psb.naumen.configuration.Constants.NPR_PROP;
import static ru.psb.naumen.service.NaumenTaskApi.readMapper;
import static ru.psb.testit.metrics.ClientApi.getVariable;

import com.fasterxml.jackson.core.type.TypeReference;
import com.google.gson.JsonObject;
import com.jayway.jsonpath.JsonPath;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import ru.psb.naumen.copy_models.NaumenFullTaskGet;
import ru.psb.naumen.models.FindTaskModel;
import ru.psb.naumen.service.NaumenApiService;
import ru.psb.naumen.service.NaumenTaskApi;

// @Disabled
@Slf4j
@Tag("integration")
@EnabledIfEnvironmentVariable(named = NPR_PROP, matches = ".*")
public class NaumenApiServiceTest {
    NaumenApiService naumenApiService = NaumenApiService.instance();
    static final String mevUser = "employee$109562";

    @Test
    public void naumenGetTest() {

        String task = "GMtask$56324385";
        System.out.println(naumenApiService.getByUuid(task));

        naumenApiService.find("comment", Map.of("source", task), "UUID,source,text", 0);
    }

    @Test
    @SneakyThrows
    public void toArchiveListByUserAndProj() {
        var obj = new JsonObject();
        obj.addProperty("removed", true);
        String userToDeleteTasks = "employee$112516";
        String naumenTaskCreationResponse = NaumenApiService.instance()
                .findTask(
                        "GMtask",
                        Map.of(
                                "PMheadProj",
                                "PMprojects$21929402",
                                "PMreporterJira",
                                userToDeleteTasks,
                                "removed",
                                "false"));
        var automatedTasks = Arrays.asList(readMapper().readValue(naumenTaskCreationResponse, FindTaskModel[].class));
        log.info("Задач к архивированию: {}", automatedTasks.size());
        automatedTasks.forEach(x -> {
            log.info("Архивирована задача {}, {}", x.getLink(), x.getPMcode());
            NaumenApiService.instance().editObject(x.getUUID(), obj.toString());
        });
    }

    @Test
    public void toArchiveWithChilds() {
        var taskUuids = List.of("GMtask$207816320");
        var obj = new JsonObject();
        obj.addProperty("removed", true);

        taskUuids.forEach(taskUUID -> {
            try {
                var parentTask = readMapper().readValue(naumenApiService.getByUuid(taskUUID), NaumenFullTaskGet.class);
                parentTask.getPMlinkedTasks().stream().forEach(x -> {
                    NaumenApiService.instance().editObject(x.getUUID(), obj.toString());
                });
                NaumenApiService.instance().editObject(taskUUID, obj.toString());

            } catch (Throwable t) {
                log.error("Ошибка архивирования задачи", t);
            }
        });
    }

    @Test
    public void naumenCreateTest() {
        String body = "{\n"
                + "    \"PMreppoLink\": \"<a href=\\\"https://ahcode.headoffice.psbank.local/sandboxtemp/naumenint/some-test22-else2\\\">some-test-else</a>\",\n"
                + "    \"metaClass\": \"PMstorage$PMgitRepo\",\n"
                + "    \"title\": \"Репозиторий Git_test2\",\n"
                + "    \"PMrepoBranches\": [\n"
                + "        {\n"
                + "            \"UUID\": \"PMrepoBranch$24563104\",\n"
                + "            \"title\": \"main2\",\n"
                + "            \"metaClass\": \"PMrepoBranch$PMgitBranch\"\n"
                + "        }\n"
                + "    ],\n"
                + "    \"removed\": false,\n"
                + "    \"PMprojects\": [\n"
                + "        {\n"
                + "            \"UUID\": \"PMprojects$21929402\",\n"
                + "            \"title\": \"GIT TEST\",\n"
                + "            \"metaClass\": \"PMprojects$PMproject\"\n"
                + "        }\n"
                + "    ],\n"
                + "    \"PMimpTaskBr\": true,\n"
                + "    \"state\": \"registered\",\n"
                + "    \"PMid\": \"some-test-else\"\n"
                + "}";

        naumenApiService.create("PMstorage", body);
    }

    @Test
    public void naumenCreateCompTest() {
        String body = "{\n" + "\"title\":\"test212\", " + "\"metaClass\":\"PMproducts$PMproductComp\"" + "}";
        // 401  Unauthorized. Ошибка авторизации. У Вас нет прав на Добавление объекта в классе "Запрос" (serviceCall).
        // naumenApiService.create("PMproducts", body);

    }

    @Test
    public void getProjTest() {
        String task = "PMprojects$21929402";
        naumenApiService.getByUuid(task);
    }

    @SneakyThrows
    @Test
    public void copyTest() {
        String destinationProj = "PMprojects$21929402";
        String taskIdToCopy = "GMtask$207816320";
        String newReleaseName = "Release_2026.07.11";

        boolean withChild = true;
        new NaumenTaskApi().copyTask(destinationProj, taskIdToCopy, null, withChild, newReleaseName);
    }

    // @Disabled
    @SneakyThrows
    @Test
    public void copyWithOwnCredsTest() {
        NaumenApiService.instance()
                .auth(getVariable("username"), getVariable("password").toCharArray());

        String destinationProj = "PMprojects$21929402";
        String taskIdToCopy = "GMtask$207816320";
        String newReleaseName = "Release_2026.07.11";

        boolean withChild = true;
        new NaumenTaskApi().copyTask(destinationProj, taskIdToCopy, null, withChild, newReleaseName);
    }

    @Test
    @SneakyThrows
    public void getResTest() {
        String task = "GMtask$136652835";
        System.out.println(naumenApiService.getTaskResolution(task));
    }

    @Test
    @SneakyThrows
    public void findTest() {

        String releaseVersion = "Release_2025.11.15";
        String searchRelease = naumenApiService.findTask("PMrelease", Map.of("title", releaseVersion));

        String releaseUUID = JsonPath.parse(searchRelease).read("$.[0].UUID");

        String searchTasksRes =
                naumenApiService.findTask("GMtask", Map.of("PMfixRelease", releaseUUID, "PMheadProjCode", "PSBCORP"));

        System.out.println(searchTasksRes);
        var res2 = JsonPath.parse(searchTasksRes).read("$.[*].PMcode", String[].class);

        TypeReference<List<String>> jacksonTypeReference = new TypeReference<>() {};
        List<String> result = readMapper().readValue(searchTasksRes.toString(), jacksonTypeReference);
        System.out.println(result);
    }
}
