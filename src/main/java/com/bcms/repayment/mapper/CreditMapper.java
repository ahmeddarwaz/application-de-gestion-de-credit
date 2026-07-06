package com.bcms.repayment.mapper;

import com.bcms.entity.Credit;
import com.bcms.repayment.dto.CreditResponse;
import com.bcms.repayment.dto.CreditSummaryResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper for Credit entity to response DTOs.
 *
 * componentModel = "spring" registers the generated CreditMapperImpl as a
 * Spring bean, injectable via constructor injection in CreditService.
 *
 * Credit.demandeCredit is LAZY — both toResponse() and toSummary() flatten
 * demandeCredit.id, demandeCredit.client.id, demandeCredit.client.fullName
 * to scalar values. These methods MUST be called inside a @Transactional
 * service method so the Hibernate session is open when MapStruct accesses
 * the lazy associations (OSIV is OFF — spring.jpa.open-in-view=false).
 *
 * All imports are MapStruct / Spring namespaces (never javax.*).
 */
@Mapper(componentModel = "spring")
public interface CreditMapper {

    @Mapping(source = "demandeCredit.id", target = "demandeCreditId")
    @Mapping(source = "demandeCredit.client.id", target = "clientId")
    @Mapping(source = "demandeCredit.client.fullName", target = "clientFullName")
    CreditResponse toResponse(Credit credit);

    @Mapping(source = "demandeCredit.id", target = "demandeCreditId")
    @Mapping(source = "demandeCredit.client.id", target = "clientId")
    @Mapping(source = "demandeCredit.client.fullName", target = "clientFullName")
    CreditSummaryResponse toSummary(Credit credit);
}
