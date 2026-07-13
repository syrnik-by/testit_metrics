package ru.psb.naumen.service;

import com.jayway.jsonpath.JsonPath;
import java.util.*;
import kong.unirest.*;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpHeaders;
import org.jsoup.Jsoup;
import ru.psb.naumen.configuration.Constants;

@Slf4j
public class NaumenApiService {
    private static final String COMMENT_FIELD = "@comment";
    public static final String BASE_URL = "https://alm/sd";
    public static final String NPR_API_URL = BASE_URL + "/services/rest";

    // TODO
    public static char[] pass;
    public static String userName;

    public static String getUUIDLink(String uuid) {
        return "https://alm.headoffice.psbank.local/sd/operator/#uuid:".concat(uuid);
    }

    private static String stickyId = null;

    public static final String TASKS_ATTRS =
            "UUID,title,PMsubject,state,PMcode,PMpsbTasktype,PMtags,PMcomponents,PMfixRelease,GMdescription";

    UnirestInstance api = Unirest.spawnInstance();

    private final String token;
    public static final String NPR_ACCESS_KEY_PROP = "NPR_ACCESS_KEY";

    static NaumenApiService instance = new NaumenApiService();

    public static NaumenApiService instance() {
        return instance;
    }

    private NaumenApiService() {
        token = Constants.NPR_ACCESS_KEY;
        api = Unirest.spawnInstance();
        api.config()
                .reset()
                .verifySsl(false)
                .followRedirects(true)
                .setDefaultHeader(HttpHeaders.CONTENT_TYPE, ContentType.APPLICATION_FORM_URLENCODED.getMimeType())
                .connectTimeout(120000)
                .socketTimeout(120000);
    }

    private static void logNaumenErr(String responseString) {
        log.error("Ошибка обращения в API Naumen {} :: {}", responseString, new Throwable().getStackTrace());
    }

    public String getByUuid(String objectUUID) {

        return getByUuid(objectUUID, null);
    }

    // TODO cache, чтобы не нагружать систему.
    public String getByUuid(String objectUUID, String attrs) {

        String url = NPR_API_URL + "/get/{uuid}";
        Map<String, String> params = new HashMap<String, String>();
        params.put("uuid", String.valueOf(objectUUID));
        var request = api.get(url)
                .routeParam(Collections.unmodifiableMap(params))
                .queryString("accessKey", token)
                .queryString("mode", "all");

        if (attrs != null) {
            request = request.queryString("attrs", attrs);
        }

        var response = processRequest(request);
        if (response.getStatus() > 350 || log.isDebugEnabled()) {
            log.debug("Получение объекта {}", objectUUID);
            logNaumenErr(response.getBody());
        }
        return response.getBody();
    }

    // m2m доступно только с токеном
    public String create(String fqn, String body) {
        try {
            return create(fqn, body, "-m2m");
        } catch (Exception exception) {
            log.info("fqn {}, body:\n{}", fqn, body);
            throw exception;
        }
    }

    public String create(String fqn, String body, String m2m) {

        String url = (NPR_API_URL + "/create").concat(m2m).concat("/").concat(fqn);
        Map<String, Object> params = new HashMap<>();
        params.put("fqn", fqn);
        params.put("m2m", m2m);

        var request = tokenize(
                        api.post(url)
                        // .queryString(params).routeParam(params))
                        )
                .body(body)
                .headerReplace(HttpHeaders.CONTENT_TYPE, ContentType.APPLICATION_JSON.getMimeType());

        var response = processRequest(request);
        if (response.getStatus() > 350 || log.isDebugEnabled()) {
            log.error("body: {}, fqn: {}", body, fqn);
            logNaumenErr(response.getBody());
        }
        return response.getBody();
    }

    public HttpRequestWithBody tokenize(HttpRequestWithBody body) {
        if (token != null) {
            return body.queryString("accessKey", token);
        } else return body;
    }

    @SneakyThrows
    public String getTaskResolution(String taskUUID) {
        String response = getByUuid(taskUUID);
        return JsonPath.parse(response).read("PMresolution.title");
    }

    public String findTask(String fqn, Map<String, Object> bodyAttributes) {

        return find(fqn, bodyAttributes, TASKS_ATTRS, 0);
    }

    public String find(String fqn, Map<String, Object> bodyAttributes, String attrs, int limit) {

        String url = NPR_API_URL + "/find/{fqn}";
        Map<String, String> params = new HashMap<>();
        params.put("fqn", fqn);
        HttpRequestWithBody builder = tokenize(api.post(url)).routeParam(Collections.unmodifiableMap(params));
        if (attrs != null) {
            builder = builder.queryString("attrs", attrs);
        }
        if (limit > 0) {
            builder.queryString("limit", limit);
        }
        MultipartBody request = builder.fields(bodyAttributes);

        var response = processRequest(request);

        if (response.getStatus() > 350 || log.isDebugEnabled()) {
            logNaumenErr(response.getBody());
        }

        return response.getBody();
    }

    @SneakyThrows
    public void auth(String login, char[] password) {

        api.config()
                .reset()
                .verifySsl(false)
                .followRedirects(true)
                .setDefaultHeader(HttpHeaders.CONTENT_TYPE, ContentType.APPLICATION_FORM_URLENCODED.getMimeType());

        var loginPage = api.get(BASE_URL + "/index.jsp").asString();
        var csrf = Jsoup.parse(loginPage.getBody())
                .select("html")
                .select("meta")
                .select("meta[name=_csrf]")
                .first()
                .attr("content");
        Thread.sleep(1000);
        if (loginPage.getCookies() != null
                && !loginPage.getCookies().isEmpty()
                && loginPage.getCookies().getNamed("JSESSIONID") != null) {

            var stickyCookie = loginPage.getCookies().getNamed("sticky_id");

            stickyId = stickyCookie == null ? stickyId : stickyCookie.getValue();
            var cookie = loginPage.getCookies().getNamed("JSESSIONID");
            String jsessionIdValue = cookie.getValue();

            var auth = api.post(BASE_URL + "/login")
                    .cookie("JSESSIONID", jsessionIdValue)
                    .cookie("sticky_id", stickyId)
                    // TODO headoffice / branch
                    .field("username", login.concat("@headoffice"))
                    .field("password", String.copyValueOf(password))
                    .field("_csrf", csrf)
                    .header("referer", BASE_URL + "/index.jsp")
                    .header("origin", "https://alm")
                    .accept("*/*")
                    .asString();
            if (auth.getHeaders().containsKey(HttpHeaders.WWW_AUTHENTICATE)) {
                throw new RuntimeException("Не удалось авторизоваться с введенными данными, проверьте значения");
            }
            api.config()
                    .reset()
                    .verifySsl(false)
                    .followRedirects(true)
                    .setDefaultHeader(HttpHeaders.CONTENT_TYPE, ContentType.APPLICATION_FORM_URLENCODED.getMimeType())
                    .connectTimeout(60000)
                    .socketTimeout(60000)
                    // .addDefaultCookie(cookie)
                    .addDefaultCookie("JSESSIONID", jsessionIdValue)
                    .addDefaultCookie("sticky_id", stickyId)
                    .setDefaultHeader("x-csrf-token", csrf);
            pass = password;
            userName = login;
            log.info("Авторизация в Naumen успешна");
        } else {
            log.info(
                    "При попытке авторизоваться в Naumen, не удалось получить необходимые данные, будут использоваться данные последнего успешного логика текущей сессии. Если выходит ошибка доступа, необходимо перезапустить утилиту");
        }
    }

    public String editObject(String objectUUID, String body) {

        String url = (NPR_API_URL + "/edit/").concat(objectUUID);
        Map<String, Object> params = new HashMap<>();

        var request = tokenize(
                        api.post(url)
                        // .queryString(params).routeParam(params))
                        )
                .body(body)
                .headerReplace(HttpHeaders.CONTENT_TYPE, ContentType.APPLICATION_JSON.getMimeType());

        var response = processRequest(request);
        if (response.getStatus() > 350 || log.isDebugEnabled()) {
            log.error("body: {}, uuid: {}", body, objectUUID);
            logNaumenErr(response.getBody());
        }
        return response.getBody();
    }

    public kong.unirest.HttpResponse<String> processRequest(kong.unirest.HttpRequest request) {
        HttpResponse<String> response = request.asString();
        if (response.getBody().contains("X-CSRF")) {
            log.error("Проблема с отправкой запроса в alm: \n{}", response);
            // todo переавторизация так как что-то не то с токеном
            auth(userName, pass);
            response = request.asString();
        }
        return response;
    }
}
