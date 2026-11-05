package com.bcms.payment.repository;

import com.bcms.entity.Rappel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface RappelRepository extends JpaRepository<Rappel, Long> {

    List<Rappel> findByEcheanceIdOrderByCreatedAtDesc(Long echeanceId);

    List<Rappel> findByEcheanceIdInOrderByCreatedAtDesc(Collection<Long> echeanceIds);
}
