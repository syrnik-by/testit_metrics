package ru.psb.testit.metrics;

import static java.util.stream.Collectors.toList;
import static ru.psb.testit.metrics.helpers.Utils.getRegressSectionsWithChildren;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import kong.unirest.GenericType;
import kong.unirest.Unirest;
import kong.unirest.UnirestInstance;
import kong.unirest.jackson.JacksonObjectMapper;
import kong.unirest.json.JSONObject;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpHeaders;
import org.openapitools.jackson.nullable.JsonNullableModule;
import ru.psb.testit.client.api.*;
import ru.psb.testit.client.invoker.*;
import ru.psb.testit.client.model.*;
import ru.psb.testit.metrics.helpers.SysPropertyUtils;
import ru.psb.testit.metrics.helpers.WorkItemConverter;
import ru.psb.testit.metrics.models.PlanAtInfo;
import ru.psb.testit.metrics.models.ProviderInfo;
import ru.psb.testit.metrics.models.SectionWithInfo;

/**
 * FACADE для всех API TestIT (clientApi-s и webApi)
 */
@Slf4j
public class ClientApi {

    public static final String PROPERTY_FILE_PATH_SHORT = "testit";
    private static final String PRIVATE_TOKEN = "privateToken";

    @Getter
    private static ResourceBundle rb;

    public static String getUrl() {
        return getVariable("url");
    }

    public static boolean authFailed = true;

    static {
        auth();
    }

    @Getter
    private static ApiClient apiClient;

    @Getter
    private static AutoTestsApi autoTestClient;

    @Getter
    private static TestPlansApi testPlanClient;

    @Getter
    public static WorkItemsApi workItemsApi;

    @Getter
    private static ProjectsApi projectsClient;

    @Getter
    private static TestSuitesApi suitesApi;

    @Getter
    private static SectionsApi sectionsApi;

    @SneakyThrows
    public static UnirestInstance getApi() {
        if (api == null) {
            auth();
        }
        return api;
    }

    private static UnirestInstance api;

    public static void updateWorkItemsTag(List<WorkItemShortModel> workItems, String newTag) {
        log.info("Сменить тэг на {}, число кейсов {}", newTag, workItems.size());
        workItems.parallelStream().forEach(wi -> {
            addWorkItemTag(wi, newTag);
        });
    }

    @SneakyThrows
    public static void addWorkItemTag(WorkItemShortModel wi, String tagS) {
        WorkItemModel model = workItemsApi.getWorkItemById(wi.getId().toString(), null, null);
        WorkItemPutModel putItem = WorkItemConverter.workItemModelToWorkItemPutModel(model);

        TagShortModel tag = new TagShortModel();
        tag.setName(tagS);
        var tagList = model.getTags();
        if (!tagList.contains(tag)) {
            tagList.add(tag);
            putItem.setTags(tagList);
            try {
                workItemsApi.updateWorkItemWithHttpInfo(putItem);
            } catch (Exception e) {
                log.error("Упал апдейт тегов для кейса {}", wi.getGlobalId());
                throw e;
            }
        }
    }

    @SneakyThrows
    public static List<WorkItemShortModel> getWorkItemsBySuite(UUID uuid) {
        return getSuitesApi().getWorkItemsById(uuid, false, null, null, null, null, null, null);
    }

    @SneakyThrows
    public static void removeWorkItemTag(WorkItemShortModel wi, String tagS) {
        WorkItemModel model = workItemsApi.getWorkItemById(wi.getId().toString(), null, null);
        WorkItemPutModel putItem = WorkItemConverter.workItemModelToWorkItemPutModel(model);

        TagShortModel tag = new TagShortModel();
        tag.setName(tagS);
        var tagList = model.getTags();
        tagList.remove(tag);
        putItem.setTags(tagList);
        try {
            workItemsApi.updateWorkItemWithHttpInfo(putItem);
        } catch (Exception e) {
            log.error("Ошибка при апдейте тэгов для тест-кейса {}", wi.getGlobalId());
            throw e;
        }
    }

    public static JacksonObjectMapper getJacksonObjectMapper() {
        ObjectMapper mapper = getObjectMapper();
        return new JacksonObjectMapper(mapper);
    }

    @SneakyThrows
    private static ProjectModel getProjectModelByGlobalId(long projectGlobalId) {
        var allProjects = projectsClient.getAllProjects(false, null, 0, 0, null, null, null);

        return allProjects.stream()
                .filter(x -> x.getGlobalId() == projectGlobalId)
                .findFirst()
                .orElseThrow();
    }

    /**
     *  Copied from TestIT Client
     */
    private static ObjectMapper getObjectMapper() {
        ObjectMapper mapperJackson = new ObjectMapper();

        mapperJackson.registerModule(new JsonNullableModule());
        mapperJackson.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        JsonMapper.builder().configure(MapperFeature.ALLOW_COERCION_OF_SCALARS, false);
        mapperJackson.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);
        mapperJackson.configure(DeserializationFeature.FAIL_ON_INVALID_SUBTYPE, true);
        mapperJackson.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapperJackson.enable(SerializationFeature.WRITE_ENUMS_USING_TO_STRING);
        mapperJackson.enable(DeserializationFeature.READ_ENUMS_USING_TO_STRING);
        mapperJackson.setDateFormat(new RFC3339DateFormat());
        mapperJackson.registerModule(new JavaTimeModule());
        JsonNullableModule jnm = new JsonNullableModule();
        mapperJackson.registerModule(jnm);
        return mapperJackson;
    }

    // TODO 4.3 apiV2TestPlansIdTestRunsGet
    public static List<TestRunModel> getShortRunsByPlan(UUID plan) {
        return Arrays.asList(getApi().get(getUrl().concat("api/testPlans/" + plan + "/testRuns"))
                .asObject(TestRunModel[].class)
                .getBody());
    }

    public static TestPointAnalyticResult getPlanAnalytic(UUID uuid) {
        return getApi().get(getUrl().concat("api/testPlans/" + uuid + "/analytics"))
                .asObject(TestPointAnalyticResult.class)
                .getBody();
    }

    @SneakyThrows
    public static List<String> getSuiteListUUIDS(UUID planId) {
        var childrenSuites = getTestSuites(planId);
        return childrenSuites.stream().map(suite -> suite.getId().toString()).collect(Collectors.toList());
    }

    @SneakyThrows
    public static Long countChangesByHandBad(PlanAtInfo plan) {
        var allSuites = getSuiteListUUIDS(plan.getUuid());
        var planLastPoints = getPlanLastPoints(allSuites);
        var dirtyHandsCounter = allSuites.stream()
                .map(suite -> getListOfPoints(suite, planLastPoints).stream()
                        .filter(point -> point.getIsAutomated()
                                && point.getLastTestResult() != null
                                && point.getStatus().equals("Passed")
                                && point.getLastTestResult().getAutoTestId() == null
                                && !plan.getRuns().stream()
                                        .map(TestRunModel::getId)
                                        .collect(Collectors.toList())
                                        .contains(point.getLastTestResult().getTestRunId()))
                        .count())
                .reduce(Long::sum)
                .orElse(0L);
        return dirtyHandsCounter;
    }

    public static JSONObject getPlanLastPoints(List<String> allSuites) {
        var planLastPoints = getApi().post(getUrl().concat("api/testSuites/points-with-last-result"))
                .body(allSuites)
                .asJson()
                .getBody()
                .getObject();
        return planLastPoints;
    }

    public static List<TestPointWithLastResultModel> getListOfPoints(String suite, JSONObject planLastPoints) {
        return getTestPointWithLastResultModels(
                Optional.ofNullable(planLastPoints.opt(suite)).orElse(List.of()));
    }

    @SneakyThrows
    private static List<TestPointWithLastResultModel> getTestPointWithLastResultModels(Object x) {
        TypeReference<List<TestPointWithLastResultModel>> jacksonTypeReference = new TypeReference<>() {};
        List<TestPointWithLastResultModel> result = getObjectMapper().readValue(x.toString(), jacksonTypeReference);
        return result;
    }

    @SneakyThrows
    public static ApiClient createDefaultApiClient(String token) {

        ApiClient defaultClient = Configuration.getDefaultApiClient();
        defaultClient.setBasePath(StringUtils.chop(getUrl()));
        defaultClient.setApiKeyPrefix(StringUtils.capitalize(PRIVATE_TOKEN));
        defaultClient.setApiKey(token);
        return defaultClient;
    }

    public static List<WorkItemChangeModel> getWorkItemHistory(UUID workItemUUID) {
        return Optional.ofNullable(getApi().get(getUrl().concat("api/WorkItems/" + workItemUUID + "/history"))
                        .queryString("orderBy", "createdDate desc")
                        .queryString("skip", "0")
                        .queryString("take", "100")
                        .asObject(new GenericType<List<WorkItemChangeModel>>() {})
                        .getBody())
                .orElse(List.of());
    }

    @SneakyThrows
    public static List<SectionWithInfo> getSectionsByProject(ProjectModel project) {

        try {
            return getApi().post(getUrl().concat("api/projects/" + project.getId() + "/sections"))
                    .body("{\"isDeleted\": false," + "\"sectionsIds\" : []}")
                    .asObject(new GenericType<List<SectionWithInfo>>() {})
                    .getBody();
        } catch (NullPointerException npe) {
            return projectsClient
                    .getSectionsByProjectId(project.getId().toString(), null, null, null, null, null)
                    .stream()
                    .map(sect -> new SectionWithInfo(
                            sect.getParentId(), sect.getId(), sect.getName(), 0, 0, 0, null, null, null))
                    .collect(Collectors.toList());
        }
    }

    @SneakyThrows
    public static TestPlanModel getTestPlanById(String testPlanId) {
        return testPlanClient.getTestPlanById(testPlanId.toString());
    }

    public static List<AutoTestModel> getAllAutoTests(UUID projectId) throws ApiException {
        return autoTestClient.getAllAutoTests(
                projectId, null, null, null, false, true, null, false, true, false, false, null, null, null, null, null,
                false, true, false, false, 0, 0, null, null, null);
    }

    @SneakyThrows
    public static TestPlanModel getTestPlanModel(int planId, UUID projectUUID) {
        return getTestPlanModel(planId, projectUUID, false);
    }

    @SneakyThrows
    public static TestPlanModel getTestPlanModel(int planId, UUID projectUUID, boolean withDeleted) {
        var plans = getProjectPlans(projectUUID.toString(), withDeleted);
        var plan = plans.stream()
                .filter(x -> x.getGlobalId() == planId)
                .findFirst()
                .get();
        return plan;
    }

    @SneakyThrows
    public static List<WorkItemShortModel> getTestCases(UUID projectId) {

        return projectsClient
                .getWorkItemsByProjectId(projectId.toString(), false, null, false, 0, 0, null, null, null)
                .stream()
                .filter(x -> x.getEntityTypeName().equals("TestCases"))
                .collect(Collectors.toList());
    }

    @SneakyThrows
    public static List<WorkItemShortModel> getAllItems(String projectId) {

        return new ArrayList<>(
                projectsClient.getWorkItemsByProjectId(projectId, false, null, false, null, null, null, null, null));
    }

    /** Обеспечивает авторизацию в TestIT для Unirest (необходим для запросов, которые не поддерживают client api)
     **/
    public static void auth(String token) {
        try {
            String fullToken =
                    token == null || token.isEmpty() ? SysPropertyUtils.getProperty("TMS_PRIVATE_TOKEN") : token;
            boolean logoPassSucceeded = false;
            if (authFailed) {

                api = Unirest.spawnInstance();
                var mapper = getJacksonObjectMapper();
                api.config()
                        .verifySsl(false)
                        .setObjectMapper(mapper)
                        .defaultBaseUrl(getUrl())
                        .setDefaultHeader(
                                HttpHeaders.CONTENT_TYPE, kong.unirest.ContentType.APPLICATION_JSON.toString());

                api.config().setDefaultHeader(HttpHeaders.AUTHORIZATION, "PrivateToken " + token);
                logoPassSucceeded = true;
            }

            if (authFailed) {
                apiClient = createDefaultApiClient(fullToken);
                autoTestClient = new AutoTestsApi(apiClient);
                testPlanClient = new TestPlansApi(apiClient);
                workItemsApi = new WorkItemsApi(apiClient);
                projectsClient = new ProjectsApi(apiClient);
                suitesApi = new TestSuitesApi(apiClient);
                sectionsApi = new SectionsApi(apiClient);
                var testProjectConnection = projectsClient.getProjectById("300");
                log.info("Авторизация в TestIT успешна");
            }

            authFailed = projectsClient == null || logoPassSucceeded;
        } catch (NoSuchElementException ignored) {

        } catch (Exception exception) {
            log.error("Ошибка Авторизации - проверьте данные username/password", exception);
            authFailed = true;
        }
    }

    /** Резульатты suite
     **/
    private static final HashMap<UUID, List<TestPointByTestSuiteModel>> cachedSuite = new HashMap<>();

    @SneakyThrows
    public static List<TestPointByTestSuiteModel> getTestPointsById(TestSuiteV2TreeModel suite) {
        if (cachedSuite.get(suite.getId()) == null) {
            cachedSuite.put(suite.getId(), getSuitesApi().getTestPointsById(suite.getId()));
        }
        return cachedSuite.get(suite.getId());
    }

    public static void auth() {
        loadProperties();
        auth(rb.getString(PRIVATE_TOKEN));
    }

    @SneakyThrows
    private static void loadProperties() {
        if (System.getProperty("TEST_IT_PATH") == null) {
            log.debug("Local run");
            rb = ResourceBundle.getBundle(PROPERTY_FILE_PATH_SHORT);
        } else {
            log.debug("Jar run");
            File file = new File(System.getProperty("TEST_IT_PATH"));
            log.info(file.getAbsolutePath());
            try (InputStream is = new FileInputStream(file.getAbsolutePath()
                    .concat(File.separator)
                    .concat(PROPERTY_FILE_PATH_SHORT.concat(".properties")))) {
                rb = new PropertyResourceBundle(is);
            }
        }
    }

    private static char[] getAccessToken(String login, char[] password) {

        List<ProviderInfo> providerInfos = Arrays.asList(getApi().get(getUrl().concat("api/Providers"))
                .asObject(ProviderInfo[].class)
                .getBody());

        String branch = providerInfos.stream()
                .filter(x -> x.getName().equals("Branch"))
                .findFirst()
                .get()
                .getId();
        String headOffice = providerInfos.stream()
                .filter(x -> x.getName().equals("Headoffice"))
                .findFirst()
                .get()
                .getId();
        log.debug("Branch: {}, ho: {}", branch, headOffice);
        char[] token;
        try {
            token = getToken(login, password, branch);
        } catch (Exception e) {
            token = getToken(login, password, headOffice);
        }
        return token;
    }

    private static char[] getToken(String login, char[] password, String provider) {
        var passPayload = "{"
                + "\"username\":\""
                + login
                + "\",\"password\":\""
                + String.copyValueOf(password)
                + "\",\"providerId\":\""
                + provider
                + "\"}";

        return String.valueOf(getApi().post(getUrl().concat("api/account/login"))
                        .body(passPayload)
                        .asJson()
                        .getBody()
                        .getObject()
                        .get("access_token"))
                .toCharArray();
    }

    public static String getVariable(String variable) {
        return SysPropertyUtils.getProperty(variable, rb.getString(variable));
    }

    public static CustomAttributeModel getCustomAttributeModel(String customAttributeName, UUID projectId) {
        return getCustomAttributeModel(customAttributeName, projectId.toString());
    }

    public static CustomAttributeModel getCustomAttributeModel(String customAttributeName, String projectId) {
        CustomAttributeModel customAttributeModel = new CustomAttributeModel();
        try {
            customAttributeModel = projectsClient.getAttributesByProjectId(projectId.toString(), false).stream()
                    .filter(model -> model.getName().equals(customAttributeName))
                    .findFirst()
                    .orElse(new CustomAttributeModel());
        } catch (ApiException e) {
            log.error("Не удалось получить атрибут по имени {}", customAttributeName, e);
        }
        return customAttributeModel;
    }

    @SneakyThrows
    public static List<TestRunModel> getRuns(UUID projectId, int minusMonth) {
        return Arrays.asList(getApi().get(getUrl().concat(
                                "api/Projects/".concat(projectId.toString()).concat("/testRuns")))
                .queryString("mustAggregateTestResults", false)
                .queryString("skip", 0)
                .queryString("take", 10000)
                .queryString("orderBy", "startedDate desc")
                .queryString("NotStarted", "false")
                .queryString("InProgress", true)
                .queryString("Completed", true)
                .queryString(
                        "createdDateFrom",
                        OffsetDateTime.of(LocalDate.now().minusMonths(minusMonth), LocalTime.NOON, ZoneOffset.UTC)
                                .toString())
                .asObject(TestRunModel[].class)
                .getBody());
    }

    public static List<TestResultHistoryReportModel> getTestResultsHistory(WorkItemShortModel wi) {
        try {
            TypeReference<List<TestResultHistoryReportModel>> jacksonTypeReference = new TypeReference<>() {};
            String result = ClientApi.getApi()
                    .get(getUrl().concat("api/WorkItems/" + wi.getId() + "/results"))
                    .asString()
                    .getBody();
            // TODO костыль из-за собстенного адаптера на ркк
            List<TestResultHistoryReportModel> result2 = getObjectMapper()
                    .readValue(result.replaceAll("001-01-01T00:00:00Z", "2023-01-01T00:00:00Z"), jacksonTypeReference);

            return result2;
        } catch (Exception e) {
            log.warn("Ошибка при получении данных о истории результатов, считаем что никаких результатов не было", e);
            return List.of();
        }
    }

    @SneakyThrows
    public static TestRunModel getFullRunById(UUID runId) {
        return getFullRunById(runId, false);
    }

    public static TestRunModel getFullRunById(UUID runId, boolean isAggregate) {
        return getApi().get(getUrl().concat("api/TestRuns/").concat(runId.toString()))
                .queryString("mustAggregateTestResults", isAggregate)
                .asObject(TestRunModel.class)
                .getBody();
    }

    @SneakyThrows
    public static ProjectModel getProjectById(String projectId) {
        return projectsClient.getProjectById(projectId);
    }

    public static ArrayList<SectionWithInfo> getSectionByParentName(
            List<SectionWithInfo> sections, String sectionName) {
        var rootSection = sections.stream()
                .filter(sect -> sect.getName().matches(sectionName))
                .collect(toList());

        return new ArrayList<>(getRegressSectionsWithChildren(sections, rootSection));
    }

    @SneakyThrows
    public static List<TestSuiteV2TreeModel> getTestSuites(UUID planId) {
        var suites = testPlanClient.getTestSuitesById(planId.toString());
        return getChildrenSuites(suites);
    }

    @SneakyThrows
    public static List<AutoTestModel> getAutoTestsForWorkItem(UUID itemId) {
        return workItemsApi.getAutoTestsForWorkItem(itemId.toString());
    }

    @SneakyThrows
    public static AutoTestModel getAutoTestById(Long itemId) {
        return autoTestClient.getAutoTestById(String.valueOf(itemId));
    }

    @SneakyThrows
    public static List<TestPlanModel> getProjectPlans(String uuid) {
        return projectsClient.getTestPlansByProjectId(uuid, true);
    }

    @SneakyThrows
    public static List<TestPlanModel> getProjectPlans(String uuid, boolean withDeleted) {

        var aggregated = projectsClient.getTestPlansByProjectId(uuid, false);
        if (withDeleted) {
            aggregated.addAll(projectsClient.getTestPlansByProjectId(uuid, true));
        }
        return aggregated;
    }

    public static List<TestSuiteV2TreeModel> getChildrenSuites(List<TestSuiteV2TreeModel> suites) {
        return suites.stream()
                .flatMap(x -> {
                    List<TestSuiteV2TreeModel> withSelf = new ArrayList<>();
                    withSelf.add(x);
                    withSelf.addAll(getChildrenSuites(
                            Optional.ofNullable(x.getChildren()).orElse(List.of())));
                    return withSelf.stream();
                })
                .collect(Collectors.toList());
    }

    public static List<WorkItemChangeModel> getWorkItemHistoryOnDays(
            UUID wiUUID, OffsetDateTime dayFrom, OffsetDateTime dayTo) {
        return getWorkItemHistory(wiUUID).stream()
                .filter(change -> change.getCreatedDate().isAfter(dayFrom)
                        && change.getCreatedDate().isBefore(dayTo))
                .collect(toList());
    }

    @SneakyThrows
    public static void copyCustomAtAttribute(String fromProjectId, String toProjectId, String customAttributeName) {
        var project = getProjectById(fromProjectId);
        var baseCustomAtModel = ClientApi.getCustomAttributeModel(customAttributeName, project.getId());
        var putModel = new CustomAttributePutModel();

        putModel.enabled(true);
        putModel.setId(baseCustomAtModel.getId());
        putModel.setName(baseCustomAtModel.getName());
        putModel.setOptions(baseCustomAtModel.getOptions());
        putModel.setIsDeleted(baseCustomAtModel.getIsDeleted());
        putModel.setIsGlobal(baseCustomAtModel.getIsGlobal());
        putModel.setRequired(false);
        putModel.setType(baseCustomAtModel.getType());

        ClientApi.getProjectsClient().updateProjectsAttribute(String.valueOf(project.getId()), putModel);
        CustomAttributePostModel atStateAttributeModel = new CustomAttributePostModel();
        ClientApi.getProjectsClient().createProjectsAttribute(toProjectId, atStateAttributeModel);
    }

    @SneakyThrows
    public static WorkItemModel getWorkItemById(String id) {
        try {
            return workItemsApi.getWorkItemById(id, null, null);
        } catch (Exception e) {
            log.error("Не удалось ");
            throw e;
        }
    }
}
