package ru.psb.naumen.models;

import com.opencsv.bean.CsvBindByName;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.*;
import ru.psb.naumen.copy_models.NaumenCodeItem;
import ru.psb.naumen.copy_models.NaumenSimpleItem;

@Data
@Builder(toBuilder = true)
@AllArgsConstructor
@NoArgsConstructor
public class FindTaskModel {

    @CsvBindByName
    String UUID, title, PMsubject, state, PMcode;

    @CsvBindByName(column = "Ссылка на задачу")
    @Getter(AccessLevel.NONE)
    String link;

    public String getLink() {
        return "https://alm.headoffice.psbank.local/sd/operator/#uuid:"
                .concat(Optional.ofNullable(getUUID()).orElse("GMtask$36151117"));
    }

    @CsvBindByName(column = "Метки")
    @Getter(AccessLevel.NONE)
    String tags;

    public String getTags() {
        if (PMtags == null || PMtags.isEmpty()) return "";
        return PMtags.stream().map(x -> x.getTitle()).collect(Collectors.joining("---"));
    }

    @CsvBindByName(column = "Компоненты")
    @Getter(AccessLevel.NONE)
    String comps;

    public String getComps() {
        if (PMcomponents == null || PMcomponents.isEmpty()) return "";

        return PMcomponents.stream().map(x -> x.getTitle()).collect(Collectors.joining("---"));
    }

    NaumenCodeItem PMpsbTasktype;
    List<NaumenSimpleItem> PMcomponents;
    List<NaumenSimpleItem> PMtags;
    List<NaumenSimpleItem> PMfixRelease;
    String GMdescription;

    public String[] print() {
        return new String[] {title, PMsubject, state, PMcode, getLink(), getTags(), getComps()};
    }

    public static String[] headers() {
        return new String[] {"Имя", "Тема", "Статус", "Код", "Ссылка", "Метки", "Компоненты"};
    }
}
