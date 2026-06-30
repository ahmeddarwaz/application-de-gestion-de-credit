package com.bcms.loantype;

import com.bcms.loantype.dto.LoanTypeResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service for loan type reference data (D-04).
 *
 * Single responsibility: list all seeded loan types and map them to LoanTypeResponse DTOs.
 * No write operations — loan types are seeded via Flyway V2 migration and never mutated via API.
 *
 * LoanTypeRepository is injected here (not in the controller) to preserve the mandatory
 * layered architecture (Controller → Service → Repository — CLAUDE.md non-negotiable).
 *
 * Inline stream mapping is used rather than MapStruct because loan types have no LAZY
 * associations — all fields are eagerly loaded scalar columns, making MapStruct overhead
 * unnecessary for this simple projection.
 *
 * Constructor injection only (no @Autowired field injection — CLAUDE.md).
 * All imports are Spring/Jakarta namespaces only (never javax.*).
 */
@Service
public class LoanTypeService {

    private final LoanTypeRepository loanTypeRepository;

    public LoanTypeService(LoanTypeRepository loanTypeRepository) {
        this.loanTypeRepository = loanTypeRepository;
    }

    /**
     * Return all seeded loan types mapped to LoanTypeResponse DTOs (D-04).
     *
     * @return list of all loan types in insertion order (Flyway V2 seed order)
     */
    @Transactional(readOnly = true)
    public List<LoanTypeResponse> listAll() {
        return loanTypeRepository.findAll().stream()
                .map(loanType -> LoanTypeResponse.builder()
                        .id(loanType.getId())
                        .code(loanType.getCode())
                        .label(loanType.getLabel())
                        .defaultRate(loanType.getDefaultRate())
                        .minAmount(loanType.getMinAmount())
                        .maxAmount(loanType.getMaxAmount())
                        .maxDurationMonths(loanType.getMaxDurationMonths())
                        .build())
                .toList();
    }
}
