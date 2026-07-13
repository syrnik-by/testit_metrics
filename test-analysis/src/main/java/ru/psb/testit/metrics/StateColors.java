package ru.psb.testit.metrics;

import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.IndexedColors;
import ru.psb.naumen.models.TaskState;

@Slf4j
public class StateColors {

    static IndexedColors error = IndexedColors.CORAL;
    static IndexedColors normal = IndexedColors.WHITE;
    static IndexedColors warn = IndexedColors.TAN;

    // TODO вынести??
    public static IndexedColors stateColor(TaskState state) {
        if (List.of(TaskState.PMqa, TaskState.BTFormation, TaskState.implementReady, TaskState.closed)
                .contains(state)) {
            return error;
        }
        if (List.of(TaskState.development, TaskState.readyTesting).contains(state)) {
            return warn;
        }
        return normal;
    }

    public static IndexedColors stateColor(String stateValue) {
        return stateColor(TaskState.valueOf(stateValue));
    }

    public static IndexedColors stateColor(String[] allString) {
        try {
            return stateColor(allString[2]);
        } catch (Exception e) {
            log.error("ошибка на строка {}", allString);
            return normal;
        }
    }
}
