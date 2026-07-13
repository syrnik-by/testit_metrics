package ru.psb.testit.metrics;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor(force = true)
public class CheckBoxStates {
    boolean complexFlowTypeEnabled;
    boolean userStoryEnabled;
    boolean simpleFlowTypeEnabled;
}
