package com.personal.expensecalculator.service.ai.guard;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.Event;
import com.personal.generated.model.EventStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AiEventGuardService {

    public void validateEventCanUseAssistant(Event event) {
        if (event == null) {
            throw new BusinessException("Event is required.");
        }

        if (event.getStatus() != EventStatus.DRAFT) {
            throw new BusinessException(
                    "AI assistant can only modify events in DRAFT status. Current status: "
                            + event.getStatus()
            );
        }
    }
}