package ru.psb.testit.metrics;

import java.io.File;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import ru.psb.testit.metrics.data.ProjectData;
import ru.psb.testit.metrics.helpers.Utils;

@Slf4j
public class TMSSteps {

    static File csvOutputFile = new File("build".concat(File.separator) + "metrics"
            + LocalDateTime.now().format(DateTimeFormatter.ofPattern("_dd-MM__HH-mm")) + ".csv");

    @SneakyThrows
    public static void allProjectsAutotestSteps() {
        csvOutputFile.getParentFile().mkdirs();
        csvOutputFile.createNewFile();
        try (PrintWriter pw = new PrintWriter(csvOutputFile)) {
            String csvHeader = getCsvHeader();
            pw.println(csvHeader);
            proceedAllProjects(pw);
        }
    }

    private static String getCsvHeader() {
        return Utils.toCsvString("");
    }

    private static void proceedAllProjects(PrintWriter pw) {

        ProjectData.get()
                .forEach(data -> data.getProjects().forEach(proj -> proceedProject(pw, proj, data.getManager())));
    }

    @SneakyThrows
    private static void proceedProject(PrintWriter pw, String projectId, String manager) {
        try {
            var projectSteps = Utils.getProjectSteps(projectId);
            // todo strategy

        } catch (Exception e) {
            log.error("Ошибка Проект {} ::: {}", projectId.toString(), manager, e);
        }
    }
}
