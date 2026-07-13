package ru.psb.testit.metrics;

import com.opencsv.bean.CsvBindByName;
import java.util.List;
import lombok.*;

@Data
@Builder(toBuilder = true)
public class TaskRelatedTMSModel {

    public Number projectGlobalId;
    public boolean isRM;
    String UUID;

    public void setName(String name) {
        this.name = name.replaceAll("\n", " ");
    }

    @Setter(AccessLevel.NONE)
    @CsvBindByName
    String name;

    @CsvBindByName
    String state;

    List<String> taskCodes;

    public String getTaskCodeAgg() {
        return String.join(" --- ", taskCodes);
    }

    @CsvBindByName(column = "Коды задач")
    @Getter(AccessLevel.NONE)
    String taskCodeAgg;

    List<String> refLinks;

    @CsvBindByName(column = "Ссылка")
    @Getter(AccessLevel.NONE)
    String link;

    public String getLink() {
        // TODO через IF для тест-плана
        if (!isRM) return link;
        return ClientApi.getUrl() + "projects/" + projectGlobalId + "/tests?isolatedSection=" + getUUID();
    }

    public String getSectionLink() {
        return ClientApi.getUrl() + "projects/" + projectGlobalId + "/tests?isolatedSection=" + sectionUUID;
    }

    String sectionUUID;

    public String[] print() {
        return new String[] {name, state, getTaskCodeAgg(), getLink()};
    }

    public static String[] headers() {
        return new String[] {"Наименование ТК", "Статус", "Коды задач", "Ссылка"};
    }
}
