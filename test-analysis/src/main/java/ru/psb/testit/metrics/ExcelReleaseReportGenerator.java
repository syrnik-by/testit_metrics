package ru.psb.testit.metrics;

import static java.util.stream.Collectors.toList;

import java.io.File;
import java.util.List;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.poi.ss.usermodel.*;
import ru.psb.naumen.models.FindTaskModel;
import ru.psb.testit.metrics.helpers.excel.ExcelReportGenerator;

@Slf4j
public class ExcelReleaseReportGenerator extends ExcelReportGenerator {
    public File generateNotFoundTaskReport(
            String releaseVersion,
            List<FindTaskModel> notFoundInAlm,
            List<FindTaskModel> notFoundInTms,
            List<TaskRelatedTMSModel> tmsFoundList) {

        var tableData = notFoundInAlm.stream().map(x -> x.print()).collect(toList());

        Sheet dataSheet = workbook.createSheet("В выгрузке ALM, но не в ТМС");
        fillDataSheet(dataSheet, tableData, FindTaskModel.headers(), strings -> StateColors.stateColor(strings[2]));

        //// ЛИСТ 2: задачи которые не отобрались (по фильтрам, но есть в тмс)
        Sheet sheetNot = workbook.createSheet("В выгрузке ТМС, но не в ALM");

        var data2ndSheet = joinTaskTmsReportLine(notFoundInTms, tmsFoundList);

        var headers2nd = ArrayUtils.addAll(FindTaskModel.headers(), TaskRelatedTMSModel.headers());

        fillDataSheet(sheetNot, data2ndSheet, headers2nd, null);

        return createFile(releaseVersion + File.separator + "NotFoundTasksAt");
    }

    private static List<String[]> joinTaskTmsReportLine(
            List<FindTaskModel> notFoundInTms, List<TaskRelatedTMSModel> tmsFoundList) {

        var data2ndSheet = notFoundInTms.stream()
                .map(taskModel -> ArrayUtils.addAll(
                        taskModel.print(),
                        tmsFoundList.stream()
                                .filter(x -> x.getTaskCodes().contains(taskModel.getPMcode()))
                                .findFirst()
                                .get()
                                .print()))
                .collect(toList());
        return data2ndSheet;
    }

    @SneakyThrows
    public File generateTestPlanReviewReport(String releaseVersion, List<TaskRelatedTMSModel> testCases) {
        // ЛИСТ 1: Детальные данные
        var tableData = testCases.stream().map(x -> x.print()).collect(toList());

        Sheet dataSheet = workbook.createSheet("Тест-план ревью");
        fillDataSheet(dataSheet, tableData, TaskRelatedTMSModel.headers(), strings -> {
            if (strings[1].contains("отсутствует")) return StateColors.error;
            return StateColors.normal;
        });

        return createFile(releaseVersion + File.separator + "TestCaseToPlanReview");
    }

    @SneakyThrows
    public File generateTestITTasksReport(String releaseVersion, List<TaskRelatedTMSModel> testCases) {

        // ЛИСТ 1: Детальные данные
        var tableData = testCases.stream().map(x -> x.print()).collect(toList());

        Sheet dataSheet = workbook.createSheet("Тест-план ревью");
        fillDataSheet(dataSheet, tableData, TaskRelatedTMSModel.headers(), null);

        return createFile(releaseVersion + File.separator + "TestITTasks");
    }

    public File generateFoundTaskReport(String releaseVersion, List<FindTaskModel> tasks) {

        var tableData = tasks.stream().map(x -> x.print()).collect(toList());

        Sheet dataSheet = workbook.createSheet("В выгрузке ALM, но не в ТМС");
        fillDataSheet(dataSheet, tableData, FindTaskModel.headers(), strings -> StateColors.stateColor(strings));

        return createFile(releaseVersion + File.separator + "NaumenTasksAt");
    }
}
