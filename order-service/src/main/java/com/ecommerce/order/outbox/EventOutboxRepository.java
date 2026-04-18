package com.ecommerce.order.outbox;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface EventOutboxRepository extends JpaRepository<EventOutbox, Long> {

    @Query("SELECT e FROM EventOutbox e WHERE e.published = false ORDER BY e.createdAt ASC")
    List<EventOutbox> findUnpublished(Pageable pageable);
}
