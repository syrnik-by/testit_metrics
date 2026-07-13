package ru.psb.testit.metrics.helpers.excel;

import static ru.psb.testit.metrics.helpers.WorkItemUtils.getAttributeValue;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import ru.psb.testit.client.model.CustomAttributeModel;
import ru.psb.testit.metrics.enums.AutomationStatuses;
import ru.psb.testit.metrics.models.WorkItemWithResults;

@Slf4j
public class StatisticsCollector {

    /**
     * Результат сбора статистики
     */
    @Data
    @AllArgsConstructor
    public static class StatisticsResult {
        private int totalCount; // Всего ТК в РМ
        private int totalAutomated; // Всего автоматизированных
        private int totalRequiresAutomation; // Всего требует автоматизации
        private Map<String, YearStats> statsByYear; // Статистика по годам
        private YearStats neverRunBeforeYear; // Не прогонялись, созданы до года
        private YearStats neverRunInYear; // Не прогонялись, созданы в году
        private int targetYear; // Целевой год для статистики
    }

    /**
     * Статистика по году
     */
    @Data
    @AllArgsConstructor
    public static class YearStats {
        private int totalCount; // Всего ТК в этой группе
        private int automatedCount; // Из них "Автоматизирован"
        private int requiresAutomationCount; // Из них "Требует автоматизации"

        public YearStats() {
            this(0, 0, 0);
        }

        public YearStats addTotal(int count) {
            this.totalCount += count;
            return this;
        }

        public YearStats addAutomation(int count) {
            this.automatedCount += count;
            return this;
        }

        public YearStats addRequiresAutomation(int count) {
            this.requiresAutomationCount += count;
            return this;
        }
    }

    /**
     * Собирает полную статистику по списку ТК
     *
     * @param filtered    список ТК с результатами
     * @param atAttrModel модель атрибута автоматизации
     * @param targetYear  целевой год для статистики (например, 2026)
     */
    public static StatisticsResult collectStatistics(
            List<WorkItemWithResults> filtered, CustomAttributeModel atAttrModel, int targetYear) {

        // Статистика по годам (только для ТК с прогонами)
        Map<String, YearStats> statsByYear = new HashMap<>();

        // Статистика для ТК без прогонов
        YearStats neverRunBeforeYear = new YearStats(); // созданы до targetYear
        YearStats neverRunInYear = new YearStats(); // созданы в targetYear

        int totalCount = filtered.size();
        int totalAutomated = 0;
        int totalRequiresAutomation = 0;

        for (WorkItemWithResults wrapper : filtered) {
            OffsetDateTime lastTryDate = wrapper.getLastTryDate();
            OffsetDateTime createdDate = wrapper.getWorkItem().getCreatedDate();
            String autoStatus = getAttributeValue(wrapper.getWorkItem(), atAttrModel);

            boolean isAutomated = AutomationStatuses.AUTOMATED.getName().equals(autoStatus);
            boolean isRequiresAutomation = AutomationStatuses.NEED.getName().equals(autoStatus);

            if (isAutomated) {
                totalAutomated++;
            }

            if (isRequiresAutomation) {
                totalRequiresAutomation++;
            }

            // Определяем, есть ли прогоны
            boolean hasRuns = lastTryDate != null && !lastTryDate.equals(OffsetDateTime.MAX);

            if (hasRuns) {
                // Есть прогоны - группируем по году последнего прогона
                String yearKey = String.valueOf(lastTryDate.getYear());
                YearStats stats = statsByYear.computeIfAbsent(yearKey, k -> new YearStats());
                stats.addTotal(1)
                        .addAutomation(isAutomated ? 1 : 0)
                        .addRequiresAutomation(isRequiresAutomation ? 1 : 0);
            } else {
                // Нет прогонов - группируем по году создания
                int createdYear = createdDate.getYear();
                if (createdYear < targetYear) {
                    neverRunBeforeYear
                            .addTotal(1)
                            .addRequiresAutomation(isRequiresAutomation ? 1 : 0)
                            .addAutomation(isAutomated ? 1 : 0);
                } else if (createdYear == targetYear) {
                    neverRunInYear
                            .addTotal(1)
                            .addRequiresAutomation(isRequiresAutomation ? 1 : 0)
                            .addAutomation(isAutomated ? 1 : 0);
                }
            }
        }

        return new StatisticsResult(
                totalCount,
                totalAutomated,
                totalRequiresAutomation,
                statsByYear,
                neverRunBeforeYear,
                neverRunInYear,
                targetYear);
    }

    /**
     * Получить статистику для конкретного года
     */
    public static YearStats getStatsForYear(StatisticsResult result, int year) {
        return result.getStatsByYear().getOrDefault(String.valueOf(year), new YearStats());
    }
}
