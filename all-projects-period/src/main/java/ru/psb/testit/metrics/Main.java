package ru.psb.testit.metrics;

import static ru.psb.testit.metrics.TMSPeriodMetricsReverse.*;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.time.Period;
import java.util.Arrays;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class Main {

    private static final String usageExample = getResourceFileAsString("exampleUsage.txt");

    public static void main(String[] args) {
        if (args.length > 0) {
            log.info("args: {}", String.join("::", args));
            try {
                var periodData =
                        Arrays.stream(args[2].split("-")).map(Integer::valueOf).collect(Collectors.toList());
                testItMetricsDashboardPeriodCSV(
                        args[0], args[1], Period.of(periodData.get(0), periodData.get(1), periodData.get(2)), args[3]);
            } catch (Exception ex) {
                log.error("Ошибка запуска утилиты", ex);
                log.info(usageExample);
            }
        }
    }

    @SneakyThrows
    static String getResourceFileAsString(String fileName) {
        ClassLoader classLoader = ClassLoader.getSystemClassLoader();
        try (InputStream is = classLoader.getResourceAsStream(fileName)) {
            if (is == null) return null;
            try (InputStreamReader isr = new InputStreamReader(is);
                    BufferedReader reader = new BufferedReader(isr)) {
                return reader.lines().collect(Collectors.joining(System.lineSeparator()));
            }
        }
    }
}
