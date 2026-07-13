package ru.psb.testit.metrics.helpers;

import com.opencsv.CSVWriter;
import com.opencsv.bean.CsvToBean;
import com.opencsv.bean.CsvToBeanBuilder;
import com.opencsv.bean.StatefulBeanToCsvBuilder;
import com.opencsv.enums.CSVReaderNullFieldIndicator;
import java.io.*;
import java.util.List;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@UtilityClass
public class CsvHelper {

    public static final char CSV_DELIMITER = ';';

    @SneakyThrows
    public static <T> List<T> readCsv(String fileName, Class<T> clazz) {

        CustomMappingStrategy<T> mappingStrategy = new CustomMappingStrategy<T>();
        mappingStrategy.setType(clazz);
        try (Reader reader = new BufferedReader(new InputStreamReader(new FileInputStream(fileName)))) {
            CsvToBean<T> csvToBean = new CsvToBeanBuilder<T>(reader)
                    .withType(clazz)
                    .withSeparator(CSV_DELIMITER)
                    .withFieldAsNull(CSVReaderNullFieldIndicator.EMPTY_SEPARATORS)
                    .withIgnoreLeadingWhiteSpace(true)
                    .build();
            return csvToBean.parse();
        }
    }

    @SneakyThrows
    public static void beanToCSV(List annotatedClassObjs, String fileName) {
        try (FileWriter writer = new FileWriter(fileName)) {
            var builder = new StatefulBeanToCsvBuilder<>(writer)
                    .withQuotechar(CSVWriter.NO_QUOTE_CHARACTER)
                    .withSeparator(CSV_DELIMITER)
                    .build();
            builder.write(annotatedClassObjs);
        }
    }

    @SneakyThrows
    public static <T> String beanToCSV(List<T> annotatedClassObjs, String fileName, Class<T> tClass) {
        CustomMappingStrategy<T> mappingStrategy = new CustomMappingStrategy<T>();
        mappingStrategy.setType(tClass);

        try (FileWriter writer = new FileWriter(fileName)) {
            var builder = new StatefulBeanToCsvBuilder<T>(writer)
                    .withQuotechar(CSVWriter.NO_QUOTE_CHARACTER)
                    .withSeparator(CSV_DELIMITER)
                    .withMappingStrategy(mappingStrategy)
                    .build();
            builder.write(annotatedClassObjs);
        }
        return "";
    }

    @SneakyThrows
    public static <T> String beanToCSV2(List<T> annotatedClassObjs, String fileName) {
        if (!annotatedClassObjs.isEmpty()) {
            CustomMappingStrategy<T> mappingStrategy = new CustomMappingStrategy<T>();
            mappingStrategy.setType(
                    (Class<? extends T>) annotatedClassObjs.get(0).getClass());

            try (FileWriter writer = new FileWriter(fileName)) {
                var builder = new StatefulBeanToCsvBuilder<T>(writer)
                        .withQuotechar(CSVWriter.NO_QUOTE_CHARACTER)
                        .withSeparator(CSV_DELIMITER)
                        .withMappingStrategy(mappingStrategy)
                        .build();
                builder.write(annotatedClassObjs);
            }
            return "";
        }
        log.error("Нет задач в результирующем файле");
        return "";
    }
}
