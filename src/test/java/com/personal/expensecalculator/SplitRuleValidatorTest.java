package com.personal.expensecalculator;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.util.SplitRuleValidator;
import com.personal.generated.model.SplitMethod;
import com.personal.generated.model.SplitRuleCreateDTO;
import com.personal.generated.model.SplitRuleParticipantDTO;
import com.personal.generated.model.SplitRuleType;
import com.personal.generated.model.SplitTargetType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;

class SplitRuleValidatorTest {

    private final SplitRuleValidator validator = new SplitRuleValidator();

    @Test
    void validateCreateRequest_shouldFail_whenEqualSplitHasParticipantValue() {
        SplitRuleCreateDTO request = baseRequest(SplitMethod.EQUAL);
        request.setParticipants(List.of(participant(1L, "50")));

        assertThrows(
                BusinessException.class,
                () -> validator.validateCreateRequest(request)
        );
    }

    @Test
    void validateCreateRequest_shouldFail_whenPercentageSplitHasMissingValue() {
        SplitRuleCreateDTO request = baseRequest(SplitMethod.PERCENTAGE);
        request.setParticipants(List.of(participant(1L, null), participant(2L, "50")));

        assertThrows(
                BusinessException.class,
                () -> validator.validateCreateRequest(request)
        );
    }

    @Test
    void validateCreateRequest_shouldFail_whenPercentageSplitTotalIsNot100() {
        SplitRuleCreateDTO request = baseRequest(SplitMethod.PERCENTAGE);
        request.setParticipants(List.of(
                participant(1L, "50"),
                participant(2L, "40")
        ));

        assertThrows(
                BusinessException.class,
                () -> validator.validateCreateRequest(request)
        );
    }

    @Test
    void validateCreateRequest_shouldFail_whenSharesSplitHasMissingValue() {
        SplitRuleCreateDTO request = baseRequest(SplitMethod.SHARES);
        request.setParticipants(List.of(
                participant(1L, null),
                participant(2L, "1")
        ));

        assertThrows(
                BusinessException.class,
                () -> validator.validateCreateRequest(request)
        );
    }

    @Test
    void validateCreateRequest_shouldFail_whenSharesSplitHasZeroValue() {
        SplitRuleCreateDTO request = baseRequest(SplitMethod.SHARES);
        request.setParticipants(List.of(
                participant(1L, "0"),
                participant(2L, "1")
        ));

        assertThrows(
                BusinessException.class,
                () -> validator.validateCreateRequest(request)
        );
    }

    @Test
    void validateCreateRequest_shouldPass_whenSharesSplitHasPositiveValues() {
        SplitRuleCreateDTO request = baseRequest(SplitMethod.SHARES);
        request.setParticipants(List.of(
                participant(1L, "2"),
                participant(2L, "1")
        ));

        validator.validateCreateRequest(request);
    }

    private SplitRuleCreateDTO baseRequest(SplitMethod splitMethod) {
        SplitRuleCreateDTO request = new SplitRuleCreateDTO();
        request.setEventId(1L);
        request.setRuleType(SplitRuleType.EXPENSE_SPLIT);
        request.setTargetType(SplitTargetType.EXPENSE);
        request.setTargetExpenseId(10L);
        request.setSplitMethod(splitMethod);
        return request;
    }

    private SplitRuleParticipantDTO participant(Long participantId, String value) {
        SplitRuleParticipantDTO dto = new SplitRuleParticipantDTO();
        dto.setParticipantId(participantId);

        if (value != null) {
            dto.setValue(new BigDecimal(value));
        }

        return dto;
    }
}