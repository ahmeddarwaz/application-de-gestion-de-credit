package com.bcms.payment.service;

import com.bcms.advisor.ChargeClienteleRepository;
import com.bcms.credit.NotificationRepository;
import com.bcms.entity.ChargeClientele;
import com.bcms.entity.Client;
import com.bcms.entity.Echeance;
import com.bcms.entity.Notification;
import com.bcms.entity.Paiement;
import com.bcms.exception.ResourceNotFoundException;
import com.bcms.exception.UnprocessableEntityException;
import com.bcms.payment.dto.PaymentRegistrationRequest;
import com.bcms.payment.dto.PaymentResponse;
import com.bcms.payment.mapper.PaiementMapper;
import com.bcms.payment.repository.PaiementRepository;
import com.bcms.repayment.EcheanceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Service
public class PaiementService {

    private final PaiementRepository paiementRepository;
    private final EcheanceRepository echeanceRepository;
    private final ChargeClienteleRepository chargeClienteleRepository;
    private final NotificationRepository notificationRepository;
    private final PaiementMapper paiementMapper;

    public PaiementService(PaiementRepository paiementRepository,
                           EcheanceRepository echeanceRepository,
                           ChargeClienteleRepository chargeClienteleRepository,
                           NotificationRepository notificationRepository,
                           PaiementMapper paiementMapper) {
        this.paiementRepository = paiementRepository;
        this.echeanceRepository = echeanceRepository;
        this.chargeClienteleRepository = chargeClienteleRepository;
        this.notificationRepository = notificationRepository;
        this.paiementMapper = paiementMapper;
    }

    @Transactional
    public PaymentResponse registerPayment(Long advisorId, PaymentRegistrationRequest req) {
        // Scope & pessimistic lock (D-05, anti-enumeration 404, T-06-01, T-06-02)
        Echeance echeance = echeanceRepository.findByIdAndAdvisorIdWithLock(req.getInstallmentId(), advisorId)
                .orElseThrow(() -> new ResourceNotFoundException("Installment not found: " + req.getInstallmentId()));

        // Idempotency guard (D-02, PAIEMENT-02)
        if (echeance.getStatus() == Echeance.Status.PAYEE) {
            throw new UnprocessableEntityException("Cette échéance est déjà payée");
        }

        // Status validation (D-03)
        if (echeance.getStatus() != Echeance.Status.EN_ATTENTE && echeance.getStatus() != Echeance.Status.EN_RETARD) {
            throw new UnprocessableEntityException("Impossible d'enregistrer un paiement pour une échéance avec le statut: " + echeance.getStatus());
        }

        // Financial exact amount check (D-01)
        if (req.getAmount().compareTo(echeance.getTotalPayment()) != 0) {
            throw new UnprocessableEntityException(String.format(
                    "Le montant payé (%s) ne correspond pas au montant total de l'échéance (%s)",
                    req.getAmount(), echeance.getTotalPayment()));
        }

        // Transition status
        echeance.setStatus(Echeance.Status.PAYEE);

        ChargeClientele advisor = chargeClienteleRepository.getReferenceById(advisorId);
        Paiement paiement = new Paiement();
        paiement.setEcheance(echeance);
        paiement.setAmount(echeance.getTotalPayment());
        paiement.setPaymentDate(OffsetDateTime.now(ZoneOffset.UTC));
        paiement.setPaymentMethod(req.getPaymentMethod());
        paiement.setChargeClientele(advisor);
        Paiement savedPayment = paiementRepository.save(paiement);

        // Same-transaction client notification (D-14, NOTIF-02)
        createPaymentNotification(echeance, savedPayment);

        return paiementMapper.toResponse(savedPayment);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> getMyPayments(Long clientId, Pageable pageable) {
        return paiementRepository.findByClientId(clientId, pageable)
                .map(paiementMapper::toResponse);
    }

    private void createPaymentNotification(Echeance echeance, Paiement paiement) {
        Client client = echeance.getEcheancier().getCredit().getDemandeCredit().getClient();
        Notification notification = new Notification();
        notification.setRecipient(client);
        notification.setMessage(String.format(
                "Un paiement de %s DZD a été enregistré pour l'échéance N°%d de votre crédit #%d.",
                paiement.getAmount(), echeance.getSequenceNumber(),
                echeance.getEcheancier().getCredit().getId()));
        notification.setType("PAYMENT");
        notification.setRead(false);
        notificationRepository.save(notification);
    }
}
