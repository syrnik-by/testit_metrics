package ru.psb.naumen.models;

import java.util.Arrays;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum PriorityNaumen {
    Medium("PMtaskPrio$268405", "Средний"),
    High("PMtaskPrio$268404", "Высокий"),
    Low("PMtaskPrio$268406", "Низкий");

    final String uuid;
    final String name;

    public static PriorityNaumen filterByName(String name) {
        return Arrays.stream(values())
                .filter(x -> x.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(Medium);
    }
}
