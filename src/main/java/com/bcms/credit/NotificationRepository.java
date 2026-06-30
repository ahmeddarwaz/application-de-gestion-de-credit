package com.bcms.credit;

import com.bcms.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for Notification entity.
 *
 * save(Notification) from JpaRepository is sufficient for Phase 4:
 * notifications are created inside DemandeCreditService.changeStatus()
 * in the same @Transactional method as the status update (NOTIF-02, DEMANDE-09).
 *
 * Atomicity guarantee: the notification.save() and the status change share
 * the same Spring-managed transaction — if the status change rolls back,
 * the notification save also rolls back.
 *
 * Phase 7 will add findByRecipientIdAndReadFalse() and related query methods
 * for the notification management endpoints.
 *
 * All imports are Spring namespaces only (never javax.*).
 */
@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    // save(Notification) from JpaRepository is sufficient for Phase 4.
    // Phase 7 will add query methods for notification listing and mark-as-read.
}
