package ru.psb.naumen.copy_models;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface TaskMapper {

    @Mapping(target = "responsible", source = "responsible.UUID")
    @Mapping(target = "responsibleEmployee", source = "responsibleEmployee.UUID")
    @Mapping(target = "author", source = "author.UUID")
    @Mapping(target = "PMpriority", source = "PMpriority.UUID")
    @Mapping(target = "PMheadProj", source = "PMheadProj.UUID")
    @Mapping(target = "responsibleTeam", source = "responsibleTeam.UUID")
    @Mapping(target = "PMreporterJira", source = "PMreporterJira.UUID")
    @Mapping(target = "PMpsbTasktype", source = "PMpsbTasktype.UUID")
    @Mapping(target = "PMparent", source = "PMparent.UUID")
    @Mapping(target = "PMtempoTeam", source = "PMtempoTeam.UUID")
    @Mapping(target = "PMdriverComp", source = "PMdriverComp.UUID")
    @Mapping(target = "PMfunctionNDM", source = "PMfunctionNDM.UUID")
    NaumenFullTaskPost taskGetToTaskPostDTO(NaumenFullTaskGet entity);

    default List<String> map(List<NaumenSimpleItem> value) {
        return value.stream().filter(Objects::nonNull).map(x -> x.getUUID()).collect(Collectors.toList());
    }
}
