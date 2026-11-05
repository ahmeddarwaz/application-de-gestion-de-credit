package com.bcms.payment.service;

import com.bcms.advisor.ChargeClienteleRepository;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Echeance;
import com.bcms.entity.Rappel;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.exception.UnprocessableEntityException;
import com.bcms.payment.dto.CreateReminderRequest;
import com.bcms.payment.dto.OverdueInstallmentResponse;
import com.bcms.payment.dto.ReminderResponse;
import com.bcms.payment.mapper.RappelMapper;
import com.bcms.payment.repository.RappelRepository;
import com.bcms.repayment.EcheanceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RappelService {

    private static final ZoneId BANK_ZONE = ZoneId.of("Africa/Algiers");
    private final EcheanceRepository echeanceRepository;
    private final RappelRepository rappelRepository;
    private final ChargeClienteleRepository chargeClienteleRepository;
    private final RappelMapper rappelMapper;

    public RappelService(EcheanceRepository echeanceRepository,
                         RappelRepository rappelRepository,
                         ChargeClienteleRepository chargeClienteleRepository,
                         RappelMapper rappelMapper) {
        this.echeanceRepository = echeanceRepository;
        this.rappelRepository = rappelRepository;
        this.chargeClienteleRepository = chargeClienteleRepository;
        this.rappelMapper = rappelMapper;
    }

    @Transactional(readOnly = true)
    public Page<OverdueInstallmentResponse> getAdvisorOverdueInstallments(
            Long advisorId, Long creditId, Long clientId, Pageable pageable) {

        Page<Echeance> echeances = echeanceRepository.findOverdueByAdvisorFiltered(
                advisorId, creditId, clientId, pageable);

        if (echeances.isEmpty()) {
            return Page.empty(pageable);
        }

        List<Long> echeanceIds = echeances.stream().map(Echeance::getId).toList();
        List<Rappel> rappels = rappelRepository.findByEcheanceIdInOrderByCreatedAtDesc(echeanceIds);

        Map<Long, List<ReminderResponse>> remindersByEcheanceId = rappels.stream()
                .collect(Collectors.groupingBy(
                        r -> r.getEcheance().getId(),
                        Collectors.mapping(rappelMapper::toResponse, Collectors.toList())
                ));

        LocalDate todayAlgiers = LocalDate.now(BANK_ZONE);

        return echeances.map(e -> {
            long daysOverdue = Math.max(0, ChronoUnit.DAYS.between(
                    e.getDueDate().atZoneSameInstant(BANK_ZONE).toLocalDate(),
                    todayAlgiers));

            return OverdueInstallmentResponse.builder()
                    .installmentId(e.getId())
                    .creditId(e.getEcheancier().getCredit().getId())
                    .clientId(e.getEcheancier().getCredit().getDemandeCredit().getClient().getId())
                    .clientName(e.getEcheancier().getCredit().getDemandeCredit().getClient().getFullName())
                    .clientEmail(e.getEcheancier().getCredit().getDemandeCredit().getClient().getEmail())
                    .sequenceNumber(e.getSequenceNumber())
                    .dueDate(e.getDueDate())
                    .totalPayment(e.getTotalPayment())
                    .daysOverdue(daysOverdue)
                    .reminders(remindersByEcheanceId.getOrDefault(e.getId(), List.of()))
                    .build();
        });
    }

    @Transactional
    public ReminderResponse createReminder(Long advisorId, Long installmentId, CreateReminderRequest req) {
        Echeance echeance = echeanceRepository.findById(installmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Installment not found: " + installmentId));

        // 404-not-403 anti-enumeration check
        if (!echeance.getEcheancier().getCredit().getDemandeCredit().getClient()
                .getChargeClientele().getId().equals(advisorId)) {
            throw new ResourceNotFoundException("Installment not found: " + installmentId);
        }

        if (echeance.getStatus() != Echeance.Status.EN_RETARD) {
            throw new UnprocessableEntityException("Cannot create reminder on non-overdue installment");
        }

        ChargeClientele advisor = chargeClienteleRepository.getReferenceById(advisorId);
        Rappel rappel = new Rappel();
        rappel.setEcheance(echeance);
        rappel.setNote(req.getNote());
        rappel.setChargeClientele(advisor);

        Rappel saved = rappelRepository.save(rappel);
        return rappelMapper.toResponse(saved);
    }
}
