package ru.psb.testit.metrics;

import lombok.AllArgsConstructor;
import lombok.Data;
import ru.psb.testit.client.model.TestSuiteV2TreeModel;

@Data
@AllArgsConstructor
public class SuiteData {
    TestSuiteV2TreeModel suite;
    String name;
    long passed;
    long blocked;
    long errors;
    long noResults;

    public long getTotal() {
        return passed + blocked + errors + noResults;
    }
}
