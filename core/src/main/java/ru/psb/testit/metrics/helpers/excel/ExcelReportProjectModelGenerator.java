package ru.psb.testit.metrics.helpers.excel;

import static java.util.stream.Collectors.toList;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoField;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import ru.psb.testit.client.model.CustomAttributeModel;
import ru.psb.testit.client.model.ProjectModel;
import ru.psb.testit.client.model.TestResultHistoryReportModel;
import ru.psb.testit.client.model.WorkItemPriorityModel;
import ru.psb.testit.metrics.helpers.WorkItemUtils;
import ru.psb.testit.metrics.models.SectionWithInfo;
import ru.psb.testit.metrics.models.WorkItemWithResults;

@Slf4j
public class ExcelReportProjectModelGenerator extends ExcelReportGenerator {

    public String[] headers() {
        return HEADERS;
    }

    private static final String[] HEADERS = {
        "Тест-кейс",
        "Секция",
        "Путь секции",
        "Id",
        "Ссылка в ТМС",
        "Число прогонов в Тест-планах",
        "Статус Автоматизации",
        "Приоритет",
        "Тип тест-кейса",
        "Дата Создания",
        "Дата последней проверки",
        "Ракета (связь с АТ)",
        "Дата автоматизации ТК",
        "Дата последней ручной проверки",
        "Последний Тест-план ФТ",
        "Дата последней АТ проверки",
        "Последний Тест-план АТ",
        "Число прохождений вручную",
        "Вручную после автоматизации",
        "Тэги"
    };

    public File generateExcelReport(
            ProjectModel project,
            List<WorkItemWithResults> filtered,
            CustomAttributeModel atAttrModel,
            CustomAttributeModel typeAttrModel,
            List<SectionWithInfo> sections,
            int limit,
            int releasesPerYear)
            throws IOException {

        // ЛИСТ 1: Детальные данные

        var tableData = filtered.stream()
                .map(x -> WorkItemUtils.getTestCasePrintInfoArray(project, x, atAttrModel, typeAttrModel, sections))
                .collect(toList());

        Sheet dataSheet = workbook.createSheet("Детальные данные");
        fillDataSheet(dataSheet, tableData, headers(), null);

        // ЛИСТ 2: Сводная статистика АТ
        Sheet summarySheet = workbook.createSheet("Сводная статистика АТ");
        createSummarySheet(summarySheet, filtered, atAttrModel, project.getName());

        // ЛИСТ 3: Сводная статистика по секциям
        Sheet sectSheet = workbook.createSheet("Сводная статистика по секциям");
        createSectionSheet(sectSheet, filtered, releasesPerYear, project, sections);

        return createFile("build" + File.separator + "projectModel_" + project.getName() + "_" + project.getGlobalId());
    }

    /**
     * Создаёт лист со сводной статистикой
     */
    private void createSummarySheet(
            Sheet sheet, List<WorkItemWithResults> filtered, CustomAttributeModel atAttrModel, String projectName) {

        int currentRow = 0;

        // Заголовок
        Row titleRow = sheet.createRow(currentRow++);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("Сводная статистика по регрессионной модели (по отобранным т-к) " + projectName);
        titleCell.setCellStyle(styles.getTitleStyle());
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 3));

        currentRow++; // Пустая строка
        // Заголовки таблицы
        Row headerRow = sheet.createRow(currentRow++);
        createSummaryHeader(headerRow, styles.getSummaryHeaderStyle(), new String[] {
            "Показатель", "Всего, шт", "% от РМ", "Требует автоматизации, шт"
        });

        // Собираем статистику
        int targetYear = LocalDateTime.now().getYear();
        StatisticsCollector.StatisticsResult stats =
                StatisticsCollector.collectStatistics(filtered, atAttrModel, targetYear);

        // Строка "ТК в РМ автоматизированных"
        addSummaryRow(
                sheet,
                currentRow++,
                styles,
                "ТК в РМ автоматизированных",
                stats.getTotalAutomated(),
                calculatePercent(stats.getTotalAutomated(), stats.getTotalCount()));
        var currentYear = OffsetDateTime.now().get(ChronoField.YEAR);
        // Статистика по годам (2023, 2024, 2025, 2026)
        List<Integer> years =
                IntStream.rangeClosed(currentYear - 3, currentYear).boxed().collect(toList());

        for (int year : years) {
            StatisticsCollector.YearStats yearStats = StatisticsCollector.getStatsForYear(stats, year);
            addSummaryYearRow(
                    sheet,
                    currentRow++,
                    styles,
                    "ТК в РМ, которые последний раз прогонялись в " + year + " г:",
                    yearStats.getTotalCount(),
                    yearStats.getRequiresAutomationCount(),
                    calculatePercent(yearStats.getTotalCount(), stats.getTotalCount()));
        }

        // ТК, которые не прогонялись и созданы до целевого года
        addSummaryYearRow(
                sheet,
                currentRow++,
                styles,
                "ТК в РМ, которые не прогонялись и созданы до " + targetYear + " г:",
                stats.getNeverRunBeforeYear().getTotalCount(),
                stats.getNeverRunBeforeYear().getRequiresAutomationCount(),
                calculatePercent(stats.getNeverRunBeforeYear().getTotalCount(), stats.getTotalCount()));

        // ТК, которые не прогонялись и созданы в целевом году
        addSummaryYearRow(
                sheet,
                currentRow++,
                styles,
                "ТК в РМ, которые не прогонялись и созданы в " + targetYear + " г:",
                stats.getNeverRunInYear().getTotalCount(),
                stats.getNeverRunInYear().getRequiresAutomationCount(),
                calculatePercent(stats.getNeverRunInYear().getTotalCount(), stats.getTotalCount()));

        currentRow++; // Пустая строка

        // Итоговая строка
        addSummaryTotal(sheet, currentRow++, styles, stats.getTotalCount(), stats.getTotalRequiresAutomation());

        // Автоподбор ширины колонок
        for (int i = 0; i < 4; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private SectionStats calculateSectionStats(
            List<SectionWithInfo> sections, UUID sectionId, List<WorkItemWithResults> wir, int releasesPerYear) {
        var section = sections.stream()
                .filter(x -> x.getId().equals(sectionId))
                .findFirst()
                .get();
        var aut = wir.stream().filter(x -> x.getWorkItem().getIsAutomated()).count();

        double density = wir.stream()
                .mapToDouble(x -> wiRegressDensity(x.getResults(), releasesPerYear))
                .average()
                .getAsDouble();

        long avgPriority = Math.round(wir.stream()
                .mapToInt(x -> x.getWorkItem().getPriority().ordinal())
                .average()
                .getAsDouble());

        int maxPriority = wir.stream()
                .mapToInt(x -> x.getWorkItem().getPriority().ordinal())
                .max()
                .getAsInt();
        String maxPr = WorkItemUtils.getPriorityName(WorkItemPriorityModel.values()[maxPriority]);
        String avgPr = WorkItemUtils.getPriorityName(WorkItemPriorityModel.values()[Math.toIntExact(avgPriority)]);
        return new SectionStats(section, aut, wir.size(), density, (double) aut / wir.size(), maxPr, avgPr);
    }

    private static SectionWithInfo findWithInclusion(List<SectionWithInfo> sections, UUID sectionId) {

        SectionWithInfo found = null;
        var currentId = sectionId;
        try {
            do {
                UUID finalCurrentId = currentId;
                found = sections.stream()
                        .filter(x -> x.getId().equals(finalCurrentId))
                        .findFirst()
                        .get();
                currentId = found.getIncludedIn();
            } while (found.getIncludedIn() != null);
        } catch (Exception e) {
            log.info("Не удалось найти секцию {}, {}", currentId, found);
            return found;
        }
        return found;
    }

    /**
     * Плотонсть регресса за последние релизы, плотность покрытия (хотя бы n-1 запусков должно быть за n кварталов
     */
    private double wiRegressDensity(List<TestResultHistoryReportModel> result, int releasesPerYear) {
        OffsetDateTime current = OffsetDateTime.now();
        int intervalsTested = 0;

        int intervalsToTest = closest(releasesPerYear / 2, List.of(2, 3, 4, 6));

        for (int i = 0; i < intervalsToTest; i++) {
            OffsetDateTime fromDate = current.minusMonths(12 / intervalsToTest * i);
            OffsetDateTime finalCurrent = current;
            var presented = result.stream()
                    .anyMatch(x -> x.getCreatedDate().isAfter(fromDate)
                            && x.getCreatedDate().isBefore(finalCurrent));
            if (presented) intervalsTested++;
            current = fromDate;
        }

        return Math.min(1.0, (double) intervalsTested / (intervalsToTest - 1));
    }

    public int closest(int of, List<Integer> in) {
        int min = Integer.MAX_VALUE;
        int closest = of;

        for (int v : in) {
            final int diff = Math.abs(v - of);

            if (diff < min) {
                min = diff;
                closest = v;
            }
        }

        return closest;
    }

    /**
     * Создаёт лист со сводной статистикой
     */

    // TODO разобрать при необходимости если нужно будет несколько сводных таблиц делать
    private void createSectionSheet(
            Sheet sheet,
            List<WorkItemWithResults> filtered,
            int releasesPerYear,
            ProjectModel project,
            List<SectionWithInfo> sections) {

        var sectionWiResults = filtered.stream().collect(Collectors.groupingBy(x -> findWithInclusion(
                        sections, x.getWorkItem().getSectionId())
                .getId()));

        var stats = sectionWiResults.entrySet().stream()
                .map((x) -> calculateSectionStats(sections, x.getKey(), x.getValue(), releasesPerYear))
                .collect(Collectors.toUnmodifiableList());

        var tableData = stats.stream()
                .map(x -> x.print(sections, String.valueOf(project.getGlobalId())))
                .collect(Collectors.toUnmodifiableList());

        fillDataSheet(
                sheet,
                tableData,
                new String[] {
                    "Секция",
                    "Макс Приоритет",
                    "Ср. Приоритет",
                    "Путь до секции",
                    "Ссылка",
                    "Число тест-кейсов",
                    "Число автоматизированных т-к",
                    "Покрытие АТ",
                    "Плотность регрессов за год"
                },
                null);

        sheet.autoSizeColumn(0);
    }

    // ========== Методы для сводной таблицы ==========

    private static void createSummaryHeader(Row row, CellStyle headerStyle, String[] headers) {

        for (int i = 0; i < headers.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
    }

    private static void addSummaryRow(
            Sheet sheet, int rowNum, ExcelStyles styles, String description, int total, String percent) {
        Row row = sheet.createRow(rowNum);

        Cell descCell = row.createCell(0);
        descCell.setCellValue(description);
        descCell.setCellStyle(styles.getNormalStyle());

        Cell totalCell = row.createCell(1);
        totalCell.setCellValue(total);
        totalCell.setCellStyle(styles.getNumberStyle());

        Cell percentCell = row.createCell(2);
        percentCell.setCellValue(percent);
        percentCell.setCellStyle(styles.getPercentStyle());
    }

    private static void addSummaryYearRow(
            Sheet sheet,
            int rowNum,
            ExcelStyles styles,
            String description,
            int total,
            int requiresAutomated,
            String percent) {
        Row row = sheet.createRow(rowNum);

        Cell descCell = row.createCell(0);
        descCell.setCellValue(description);
        descCell.setCellStyle(styles.getNormalStyle());

        Cell requiresAutoCell = row.createCell(3);
        requiresAutoCell.setCellValue(requiresAutomated);
        requiresAutoCell.setCellStyle(styles.getNumberStyle());

        Cell totalCell = row.createCell(1);
        totalCell.setCellValue(total);
        totalCell.setCellStyle(styles.getNumberStyle());

        Cell percentCell = row.createCell(2);
        percentCell.setCellValue(percent);
        percentCell.setCellStyle(styles.getPercentStyle());
    }

    private static void addSummaryTotal(Sheet sheet, int rowNum, ExcelStyles styles, int total, int requiresAutomated) {
        Row row = sheet.createRow(rowNum);

        Cell descCell = row.createCell(0);
        descCell.setCellValue("ТК в РМ, всего");
        descCell.setCellStyle(styles.getNormalStyle());

        Cell requiresAutomatedCell = row.createCell(3);
        requiresAutomatedCell.setCellValue(requiresAutomated);
        requiresAutomatedCell.setCellStyle(styles.getNumberStyle());

        Cell totalCell = row.createCell(1);
        totalCell.setCellValue(total);
        totalCell.setCellStyle(styles.getNumberStyle());
    }
}
