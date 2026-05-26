package com.personal.expensecalculator.repository;

import com.personal.expensecalculator.model.SplitRuleParticipant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SplitRuleParticipantRepository extends JpaRepository<SplitRuleParticipant, Long> {

    List<SplitRuleParticipant> findAllBySplitRuleId(Long splitRuleId);

    boolean existsBySplitRuleIdAndParticipantId(Long splitRuleId, Long participantId);

    void deleteAllBySplitRuleId(Long splitRuleId);
}