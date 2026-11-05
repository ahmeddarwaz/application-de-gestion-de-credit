package com.bcms.payment.mapper;

import com.bcms.entity.Rappel;
import com.bcms.payment.dto.ReminderResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface RappelMapper {

    @Mapping(source = "echeance.id", target = "installmentId")
    @Mapping(source = "chargeClientele.id", target = "advisorId")
    @Mapping(source = "chargeClientele.email", target = "advisorName")
    ReminderResponse toResponse(Rappel rappel);
}
