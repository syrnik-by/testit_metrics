package ru.psb.testit.metrics.models;

import static ru.psb.testit.metrics.helpers.Utils.FIELD_DELIMITER;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;
import lombok.Data;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.time.DurationFormatUtils;
import ru.psb.testit.client.model.*;
import ru.psb.testit.metrics.ClientApi;
import ru.psb.testit.metrics.enums.ResultStatus;
import ru.psb.testit.metrics.helpers.Utils;

@Data
public class PlanAtInfo {
    UUID uuid;
    TestPlanModel testPlanModel;
    Set<TestRunModel> runs;
    ProjectInfo projectInfo;
    OffsetDateTime startedDate;

    String link;
    String name;

    Long atOnStart;
    Long tcOnStart;
    Long atTcOnStart;

    TestPlanWithAnalyticModel analyticModel;

    Long totalAttemptsCount = 0L;
    Long totalFailuresCount = 0L;

    Long usefulAttempts = 0L;

    Long usefulTimeSpent = 0L;
    Long durationTotal = 0L;
    Long atCountM = 0L;
    Long oneAtMaxDuration = 0L;

    Long failed = 0L;
    Long succeed = 0L;
    Long skipped = 0L;

    public String printInfo() {

        var uniqueCounted = aggregateUniqueAts().size();
        getStabilityOfFirstTry();
        return Utils.toCsvString(
                Optional.ofNullable(testPlanModel)
                        .map(x -> x.getStartDate())
                        .orElse(getRuns().stream().findFirst().get().getStartedDate()),
                getLink(),
                getName(),
                uniqueCounted,
                String.format(
                        "%.3f",
                        ((double) uniqueCounted / projectInfo.getProjectModel().getAutoTestsCount() * 100)),
                aggregatePlanDefects().size(),
                getAtOnStart(),
                getTcOnStart(),
                getAtTcOnStart(),
                DurationFormatUtils.formatDuration(getDurationTotal(), "HH:mm:ss"),
                DurationFormatUtils.formatDuration(getOneAtMaxDuration(), "HH:mm:ss"),
                DurationFormatUtils.formatDuration(getUsefulTimeSpent(), "HH:mm:ss"),
                getTotalAttemptsCount(),
                getTotalFailuresCount(),
                getUsefulAttempts(),
                atErrorCategories());
    }

    public static String[] csvHeaders = {
        "Инфа по планам",
        "Дата Старта ",
        "Ссылка на план / тестран",
        "Имя прогона",
        "Элементов АТ в тест-плане",
        "% От всех элементов АТ",
        "Прилинкованные ошибки(LinkType.DEFECT)",
        "АТ в ТМС на момент прогона (дата прогона > Дата создания АТ)",
        "ТК в ТМС на момент прогона (дата прогона > Дата создания ТК)",
        "ТК с ракетой в ТМС на момент прогона",
        "Длительность всех попыток всех АТ (Для Web паралл - макс. длит (для одной итерации))",
        "Макс. длительность одного АТ",
        "Значимая длительность АТ ??(приведших к различному результату)",
        "Количество Попыток АТ с перезапусками",
        "Количество падений АТ с перезапусками",
        "Значимых попыток АТ?? (различный результат) (Если предыдущий столбец значительно превышает"
                + " этот показатель - проблема:)",
        "Категории ошибок (могут быть больше 1 на одном тесте",
        "Сводная по Тест-плану ->",
        "Успешно проставлено вручную для автоматизированных ТК",
        ResultStatus.Skipped.getName(),
        ResultStatus.Passed.getName(),
        ResultStatus.InProgress.getName(),
        ResultStatus.NoResults.getName(),
        ResultStatus.Skipped.getName(),
        "Число тестранов в плане"
    };

    public String atErrorCategories() {
        return getRuns().stream().findAny().get().getAnalytic().getCountGroupByFailureClass().stream()
                .map(x -> ObjectUtils.firstNonNull(x.getFailureCategory(), "Без анализа") + ":" + x.getValue())
                .collect(Collectors.joining(" -- "));
    }

    private Set<String> aggregatePlanDefects() {
        return getRuns().stream()
                .filter(x -> x.getTestResults() != null)
                .flatMap(run -> run.getTestResults().stream().flatMap(x -> x.getLinks().stream()))
                .filter(lnk -> lnk.getType().equals(LinkType.DEFECT))
                .map(x -> x.getUrl())
                .collect(Collectors.toSet());
    }

    private Set<UUID> aggregateUniqueAts() {
        return runs.stream()
                .filter(x -> x.getTestResults() != null)
                .flatMap(run -> run.getTestResults().stream().map(x -> x.getAutoTestId()))
                .collect(Collectors.toSet());
    }

    public PlanAtInfo proceedPlanAtInfo() {
        if (getRuns().isEmpty()) {
            throw new RuntimeException("План пустой, в нем только плохие раны");
        }
        var date = Optional.ofNullable(getStartedDate())
                .orElse(Optional.ofNullable(getRuns().stream().findFirst())
                        .map(x -> x.get())
                        .map(z -> z.getStartedDate())
                        .orElse(OffsetDateTime.now())
                        .plusHours(2));

        long countAtOnTime = getProjectInfo().getAutotests().stream()
                .filter(x -> Objects.requireNonNull(x.getCreatedDate()).compareTo(date) < 0)
                .count();

        long countTCOnTime = getProjectInfo().getCases().stream()
                .filter(x -> Objects.requireNonNull(x.getCreatedDate()).compareTo(date) < 0)
                .count();

        long countAutoTCOnTime = getProjectInfo().getCases().stream()
                .filter(x -> Objects.requireNonNull(x.getCreatedDate()).compareTo(date) < 0 && x.getIsAutomated())
                .count();

        setAtTcOnStart(countAutoTCOnTime);
        setTcOnStart(countTCOnTime);
        setAtOnStart(countAtOnTime);

        // TODO Stream to aggregAnalytics
        getRuns().forEach(fullRunInfo -> {
            var aggregatedRunInfo = ClientApi.getFullRunById(fullRunInfo.getId(), true);

            var longevity = fullRunInfo.getTestResults().stream()
                    .map(x -> Optional.ofNullable(x.getDurationInMs()).orElse(0L))
                    .reduce(0L, Long::sum);

            var maxDuration = fullRunInfo.getTestResults().stream()
                    .map(x -> Optional.ofNullable(x.getDurationInMs()).orElse(0L))
                    .reduce(0L, Long::max);

            var longevityAggregated = aggregatedRunInfo.getTestResults().stream()
                    .map(x -> Optional.ofNullable(x.getDurationInMs()).orElse(0L))
                    .reduce(0L, Long::sum);

            var atAttempts = fullRunInfo.getAutoTestsCount();
            var atMeaningfulAttempts = aggregatedRunInfo.getTestResults().size();
            var runAnalytic = fullRunInfo.getAnalytic();
            var failed = getTotalOnAnalyticResult(runAnalytic, ResultStatus.Failed.name());

            setTotalFailuresCount(failed + getTotalFailuresCount());
            setOneAtMaxDuration(Math.max(getOneAtMaxDuration(), maxDuration));
            setTotalAttemptsCount(atAttempts + getTotalAttemptsCount());
            setUsefulAttempts(atMeaningfulAttempts + getUsefulAttempts());
            setUsefulTimeSpent(longevityAggregated + getUsefulTimeSpent());
            setDurationTotal(longevity + getDurationTotal());
        });
        return this;
    }

    public String getPlanAnalyticInfo() {
        var jp = ClientApi.getPlanAnalytic(this.getUuid());

        var totalFailed = getTotalOnAnalyticResult(jp, ResultStatus.Failed.name());
        var atInProgress = getTotalOnAnalyticResult(jp, ResultStatus.InProgress.name());
        var totalPassed = getTotalOnAnalyticResult(jp, ResultStatus.Passed.name());
        var atNoResults = getTotalOnAnalyticResult(jp, ResultStatus.NoResults.name());
        var totalSkipped = getTotalOnAnalyticResult(jp, ResultStatus.Skipped.name());

        var resultsByHand = ClientApi.countChangesByHandBad(this);
        HashMap<String, Integer> map;

        return Utils.toCsvString(
                FIELD_DELIMITER,
                resultsByHand,
                totalFailed,
                totalPassed,
                atInProgress,
                atNoResults,
                totalSkipped,
                getRuns().size());
    }

    private static Integer getTotalOnAnalyticResult(TestPointAnalyticResult jp, String status) {
        return jp.getCountGroupByStatus().stream()
                .filter(x -> x.getStatus().equals(status))
                .findFirst()
                .map(x -> x.getValue())
                .orElse(0);
    }

    private static Integer getTotalOnAnalyticResult(TestRunAnalyticResultModel jp, String status) {
        return jp.getCountGroupByStatus().stream()
                .filter(x -> x.getStatus().equals(status))
                .findFirst()
                .map(x -> x.getValue())
                .orElse(0);
    }

    private Double getStabilityOfFirstTry() {
        List<TestResultModel> testRes = getRuns().stream()
                .flatMap(x -> x.getTestResults().stream())
                .peek(x -> System.out.println(x.getOutcome() + x.getTestPoint()))
                .filter(x -> !Objects.equals(x.getOutcome(), ResultStatus.Skipped.name())
                        || !x.getOutcome().equals(ResultStatus.InProgress.name()))
                .collect(Collectors.toList());

        var groupingMapOnAt = testRes.stream().collect(Collectors.groupingBy(x -> x.getAutoTestId()));
        var groupingMapOnTc = testRes.stream().collect(Collectors.groupingBy(x -> x.getWorkItemVersionId()));
        var valueAt = calculateForFirstTry(groupingMapOnTc);
        var valueTc = calculateForFirstTry(groupingMapOnAt);
        return valueAt;
    }

    private static Double calculateForFirstTry(Map<UUID, List<TestResultModel>> groupingMap) {
        List<TestResultModel> uniqTestResults = groupingMap.entrySet().stream()
                .parallel()
                .map(x -> x.getValue().stream()
                        .sorted(Comparator.comparing(TestResultModel::getCreatedDate))
                        .findFirst()
                        .get())
                .collect(Collectors.toList());

        long passedSuccess = uniqTestResults.parallelStream()
                .map(x -> x.getOutcome().equals(ResultStatus.Passed.name()))
                .filter(x -> x)
                .count();

        return Double.valueOf(passedSuccess) / uniqTestResults.size();
    }
}
