package ru.psb.testit.metrics;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor(force = true)
public class PriorityStates {
    boolean low;
    boolean veryLow;
    boolean average;
    boolean high;
    boolean veryHigh;
}
