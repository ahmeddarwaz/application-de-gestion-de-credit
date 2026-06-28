package com.bcms.client.mapper;

import com.bcms.client.dto.ClientProfileResponse;
import com.bcms.client.dto.ClientSummaryResponse;
import com.bcms.client.dto.PatchFinancialRequest;
import com.bcms.client.dto.PatchPersonalRequest;
import com.bcms.entity.Client;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

/**
 * MapStruct mapper for Client entity to/from DTOs (RESEARCH Q3).
 *
 * componentModel = "spring" registers the generated ClientMapperImpl as a
 * Spring bean, injectable via constructor injection in ClientService.
 *
 * Annotation processor order in pom.xml is already correct:
 * Lombok → lombok-mapstruct-binding → mapstruct-processor.
 * Do NOT change this order (RESEARCH Pitfall 4).
 *
 * chargeClientele is LAZY — all mapper calls must happen inside @Transactional
 * service methods (OSIV is OFF, spring.jpa.open-in-view=false).
 * ClientService methods are @Transactional, so lazy access is safe (PATTERNS.md).
 */
@Mapper(componentModel = "spring")
public interface ClientMapper {

    /**
     * Map Client entity to the full profile response (D-07).
     *
     * chargeClientele.id → advisorId: null when client is unassigned (D-11).
     * chargeClientele.email → advisorEmail: ChargeClientele has no fullName;
     * email is used as the advisor display identifier (RESEARCH Q3 open question).
     * MapStruct handles null chargeClientele gracefully — maps to null advisorId/advisorEmail.
     */
    @Mapping(source = "chargeClientele.id", target = "advisorId")
    @Mapping(source = "chargeClientele.email", target = "advisorEmail")
    ClientProfileResponse toProfileResponse(Client client);

    /**
     * Map Client entity to the compact summary response.
     *
     * id → clientId: the plan specifies clientId (not id) as the summary field name.
     * chargeClientele.id → assignedAdvisorId: null when unassigned.
     */
    @Mapping(source = "id", target = "clientId")
    @Mapping(source = "chargeClientele.id", target = "assignedAdvisorId")
    ClientSummaryResponse toSummary(Client client);

    /**
     * Apply non-null personal fields from the PATCH request onto the managed entity.
     *
     * NullValuePropertyMappingStrategy.IGNORE: if a field in PatchPersonalRequest
     * is null, MapStruct does NOT invoke the corresponding setter on Client —
     * the existing entity value is preserved. This is the correct PATCH semantics
     * (a client sending {"phone": "..."} does not wipe out their name).
     *
     * No explicit save() needed in the service — the entity is managed inside
     * @Transactional and Hibernate dirty-checks at commit (RESEARCH Q3).
     */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updatePersonal(PatchPersonalRequest request, @MappingTarget Client client);

    /**
     * Apply non-null financial fields from the PATCH request onto the managed entity.
     *
     * Same NullValuePropertyMappingStrategy.IGNORE semantics as updatePersonal.
     */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateFinancial(PatchFinancialRequest request, @MappingTarget Client client);
}
