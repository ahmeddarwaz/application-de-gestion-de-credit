package com.bcms.payment.mapper;

import com.bcms.entity.Paiement;
import com.bcms.payment.dto.PaymentResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PaiementMapper {

    @Mapping(source = "echeance.id", target = "installmentId")
    @Mapping(source = "echeance.sequenceNumber", target = "sequenceNumber")
    @Mapping(source = "echeance.dueDate", target = "dueDate")
    @Mapping(source = "echeance.echeancier.credit.id", target = "creditId")
    @Mapping(source = "chargeClientele.id", target = "advisorId")
    @Mapping(source = "chargeClientele.email", target = "advisorName")
    PaymentResponse toResponse(Paiement paiement);
}
