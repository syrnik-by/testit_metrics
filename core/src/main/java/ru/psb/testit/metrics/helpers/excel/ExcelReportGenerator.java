package ru.psb.testit.metrics.helpers.excel;

import static ru.psb.testit.metrics.helpers.excel.ExcelStyles.dynamicStyle;

import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.NotImplementedException;
import org.apache.poi.common.usermodel.HyperlinkType;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import ru.psb.testit.client.model.ProjectModel;

@Slf4j
public abstract class ExcelReportGenerator {

    public String[] headers() {
        throw new NotImplementedException();
    }

    protected Workbook workbook = new XSSFWorkbook();
    protected File excelFile;

    // Создаём все стили один раз
    protected ExcelStyles styles = ExcelStyles.create(workbook);

    public File generateExcelReport(String reportPrefixName, ProjectModel project, List<String[]> tableData) {
        // ЛИСТ 1: Детальные данные
        Sheet dataSheet = workbook.createSheet("Детальные данные");
        fillDataSheet(dataSheet, tableData, headers(), null);

        return createFile(reportPrefixName);
    }

    @SneakyThrows
    protected File createFile(String reportPrefixName) {
        String fileName =
                reportPrefixName + LocalDateTime.now().format(DateTimeFormatter.ofPattern("__dd-MM__HH-mm")) + ".xlsx";

        excelFile = new File(fileName);
        excelFile.getParentFile().mkdirs();

        // Записываем файл
        try (FileOutputStream fos = new FileOutputStream(excelFile)) {
            workbook.write(fos);
        }

        log.info("Excel отчёт создан: {}", excelFile.getAbsolutePath());
        return excelFile;
    }

    /**
     * Создаёт лист с детальными данными
     */
    protected void fillDataSheet(
            Sheet sheet, List<String[]> tableData, String[] headers, Function<String[], IndexedColors> styleRules) {

        // Создаем заголовки
        createHeaderRow(sheet, styles.getHeaderStyle(), headers);

        // Заполняем данными
        fillDataRows(sheet, styles.getHlinkStyle(), tableData, styleRules);

        // Автоматическая фильтрация по первой строке
        sheet.setAutoFilter(new CellRangeAddress(0, 0, 0, headers.length - 1));

        // Закрепляем первую строку
        sheet.createFreezePane(0, 1);

        // Автоподбор ширины колонок
        for (int i = 0; i < headers.length; i++) {
            sheet.setColumnWidth(i, 20 * 256);
        }
    }

    private void createHeaderRow(Sheet sheet, CellStyle headerStyle, String[] headers) {
        Row headerRow = sheet.createRow(0);
        IntStream.range(0, headers.length).forEach(i -> {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        });
    }

    private void fillDataRows(
            Sheet sheet, CellStyle hlinkStyle, List<String[]> table, Function<String[], IndexedColors> styleRules) {

        int rowNum = 1;
        for (String[] rowData : table) {
            Row row = sheet.createRow(rowNum++);

            for (int i = 0; i < rowData.length; i++) {
                Cell cell = row.createCell(i);
                String value = rowData[i];

                cell.setCellValue(value);
                if (styleRules != null) {
                    var style = dynamicStyle(workbook, styleRules.apply(rowData));
                    cell.setCellStyle(style);
                } else {
                    cell.setCellStyle(styles.getDataStyle());
                }

                if (value != null && value.startsWith("https://")) {
                    Hyperlink link = workbook.getCreationHelper().createHyperlink(HyperlinkType.URL);
                    link.setAddress(value);
                    cell.setHyperlink(link);
                    cell.setCellStyle(hlinkStyle);
                }
            }
        }
    }

    protected static String calculatePercent(int part, int total) {
        if (total == 0) return "0%";
        return Math.round((part * 100.0) / total) + "%";
    }
}
