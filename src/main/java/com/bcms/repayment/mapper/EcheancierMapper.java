package com.bcms.repayment.mapper;

import com.bcms.entity.Echeance;
import com.bcms.entity.Echeancier;
import com.bcms.repayment.dto.EcheanceResponse;
import com.bcms.repayment.dto.EcheancierResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper for Echeancier/Echeance entities to response DTOs.
 *
 * componentModel = "spring" registers the generated EcheancierMapperImpl as a
 * Spring bean, injectable via constructor injection in EcheancierService.
 *
 * Echeancier.credit is LAZY — toResponse(Echeancier) flattens credit.id to creditId.
 * Echeancier.echeances is LAZY with no cascade — the list is resolved element-wise
 * via toResponse(Echeance) automatically by MapStruct's iterable support. Both
 * methods MUST be called inside a @Transactional service method so the Hibernate
 * session is open when MapStruct accesses the lazy associations (OSIV is OFF).
 *
 * All imports are MapStruct / Spring namespaces (never javax.*).
 */
@Mapper(componentModel = "spring")
public interface EcheancierMapper {

    @Mapping(source = "credit.id", target = "creditId")
    EcheancierResponse toResponse(Echeancier echeancier);

    EcheanceResponse toResponse(Echeance echeance);
}
