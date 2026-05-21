package com.personal.expensecalculator.repository;

import com.personal.generated.model.EventStatus;
import com.personal.expensecalculator.model.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface EventRepository extends JpaRepository<Event, Long>, JpaSpecificationExecutor<Event> {

    boolean existsByNameIgnoreCase(String name);

    long countByStatus(EventStatus status);
}