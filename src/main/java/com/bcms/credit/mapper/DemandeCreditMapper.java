package com.bcms.credit.mapper;

import com.bcms.credit.dto.DemandeCreditResponse;
import com.bcms.credit.dto.DemandeCreditSummaryResponse;
import com.bcms.entity.DemandeCredit;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper for DemandeCredit entity to response DTOs.
 *
 * componentModel = "spring" registers the generated DemandeCreditMapperImpl as a
 * Spring bean, injectable via constructor injection in DemandeCreditService.
 *
 * Both toResponse() and toSummary() flatten nested LAZY associations (client, loanType)
 * to scalar values. These methods MUST be called inside a @Transactional service method
 * so that the Hibernate session is open when MapStruct accesses the lazy associations
 * (OSIV is OFF — spring.jpa.open-in-view=false, RESEARCH Pitfall 2).
 *
 * Annotation processor order in pom.xml is already correct:
 * Lombok → lombok-mapstruct-binding → mapstruct-processor.
 * Do NOT change this order (CLAUDE.md §Recommended Stack).
 *
 * All imports are MapStruct / Spring namespaces (never javax.*).
 */
@Mapper(componentModel = "spring")
public interface DemandeCreditMapper {

    /**
     * Map DemandeCredit entity to the full detail response (DEMANDE-04).
     *
     * Explicit @Mapping for all nested-path → flat-field conversions:
     *  client.id           → clientId
     *  client.fullName     → clientFullName
     *  loanType.code       → loanTypeCode
     *  loanType.label      → loanTypeLabel
     *
     * Same-named scalar fields (id, amount, durationMonths, purpose, status, createdAt)
     * are auto-mapped by MapStruct without explicit @Mapping.
     */
    @Mapping(source = "client.id",        target = "clientId")
    @Mapping(source = "client.fullName",   target = "clientFullName")
    @Mapping(source = "loanType.code",     target = "loanTypeCode")
    @Mapping(source = "loanType.label",    target = "loanTypeLabel")
    DemandeCreditResponse toResponse(DemandeCredit d);

    /**
     * Map DemandeCredit entity to the compact summary response (DEMANDE-03, DEMANDE-05).
     *
     * Omits loanTypeCode and purpose compared to toResponse().
     * Explicit @Mapping for nested-path → flat-field conversions:
     *  client.id           → clientId
     *  client.fullName     → clientFullName
     *  loanType.label      → loanTypeLabel
     *
     * Same-named scalar fields (id, amount, status, createdAt) are auto-mapped.
     */
    @Mapping(source = "client.id",        target = "clientId")
    @Mapping(source = "client.fullName",   target = "clientFullName")
    @Mapping(source = "loanType.label",    target = "loanTypeLabel")
    DemandeCreditSummaryResponse toSummary(DemandeCredit d);
}
