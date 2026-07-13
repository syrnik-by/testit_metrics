package ru.psb.naumen.copy_models;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.mapstruct.Mapping;

// @Mapper
public interface LinkMapper {

    @Mapping(target = "PMlinkTypeMtS", source = "PMlinkTypeMtS.UUID")
    @Mapping(target = "author", source = "author.UUID")
    NaumenTaskLinkPost linkGetToLinkPostDTO(NaumenTaskLinkGet entity);

    default List<String> map(List<NaumenSimpleItem> value) {
        return value.stream().filter(Objects::nonNull).map(x -> x.getUUID()).collect(Collectors.toList());
    }
}
