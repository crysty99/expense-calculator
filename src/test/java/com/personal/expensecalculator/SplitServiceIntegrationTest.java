package com.personal.expensecalculator;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.*;
import com.personal.expensecalculator.repository.EventRepository;
import com.personal.expensecalculator.repository.ExpenseItemRepository;
import com.personal.expensecalculator.repository.ExpensePaymentRepository;
import com.personal.expensecalculator.repository.ExpenseRepository;
import com.personal.expensecalculator.repository.ParticipantRepository;
import com.personal.expensecalculator.repository.SplitRuleRepository;
import com.personal.expensecalculator.service.SplitService;
import com.personal.generated.model.EventStatus;
import com.personal.generated.model.ExpenseCategory;
import com.personal.generated.model.PersonBalanceDTO;
import com.personal.generated.model.SettlementTransactionDTO;
import com.personal.generated.model.SettlementViewDTO;
import com.personal.generated.model.SplitMethod;
import com.personal.generated.model.SplitPreviewDTO;
import com.personal.generated.model.SplitRuleType;
import com.personal.generated.model.SplitTargetType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class SplitServiceIntegrationTest {

    @Autowired
    private SplitService splitService;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private ParticipantRepository participantRepository;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private ExpenseItemRepository expenseItemRepository;

    @Autowired
    private ExpensePaymentRepository expensePaymentRepository;

    @Autowired
    private SplitRuleRepository splitRuleRepository;

    @BeforeEach
    void setUp() {
        splitRuleRepository.deleteAll();
        expensePaymentRepository.deleteAll();
        expenseItemRepository.deleteAll();
        expenseRepository.deleteAll();
        participantRepository.deleteAll();
        eventRepository.deleteAll();
    }

    @Test
    void previewSplit_shouldCalculateEqualSplitBalances_whenMultipleParticipantsPaidDifferentExpenses() {
        Event event = createEvent("Weekend Brasov");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);
        Participant mihai = createParticipant(event, "Mihai", true);

        Expense lidl = createExpense(event, "Lidl", "300.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "300.00");

        Expense taxi = createExpense(event, "Taxi", "120.00", ExpenseCategory.TRANSPORT);
        addExpensePayment(taxi, ana, "120.00");

        Expense pizza = createExpense(event, "Pizza", "240.00", ExpenseCategory.FOOD);
        addExpensePayment(pizza, vlad, "240.00");

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        assertNotNull(result);
        assertEquals(event.getId(), result.getEventId());
        assertEquals(4, result.getBalances().size());

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "300.00", "165.00", "135.00");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "120.00", "165.00", "-45.00");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "240.00", "165.00", "75.00");
        assertBalance(balancesByName.get("Mihai"), mihai.getId(), "Mihai", "0.00", "165.00", "-165.00");
    }

    @Test
    void previewSplit_shouldSupportMultiplePaymentsForSameExpense() {
        Event event = createEvent("Shared payment event");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);
        Participant mihai = createParticipant(event, "Mihai", true);

        Expense lidl = createExpense(event, "Lidl", "240.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "100.00");
        addExpensePayment(lidl, ana, "140.00");

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "100.00", "60.00", "40.00");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "140.00", "60.00", "80.00");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "60.00", "-60.00");
        assertBalance(balancesByName.get("Mihai"), mihai.getId(), "Mihai", "0.00", "60.00", "-60.00");
    }

    @Test
    void getSettlementTransactions_shouldGenerateTransactionsThatSettleAllBalances() {
        Event event = createEvent("Weekend Brasov");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);
        Participant mihai = createParticipant(event, "Mihai", true);

        Expense lidl = createExpense(event, "Lidl", "300.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "300.00");

        Expense taxi = createExpense(event, "Taxi", "120.00", ExpenseCategory.TRANSPORT);
        addExpensePayment(taxi, ana, "120.00");

        Expense pizza = createExpense(event, "Pizza", "240.00", ExpenseCategory.FOOD);
        addExpensePayment(pizza, vlad, "240.00");

        SettlementViewDTO settlement = splitService.getSettlementTransactions(event.getId());

        assertNotNull(settlement);
        assertEquals(event.getId(), settlement.getEventId());
        assertMoney("210.00", sumTransactions(settlement.getTransactions()));

        Map<String, BigDecimal> paidByDebtor = paidByDebtor(settlement);
        Map<String, BigDecimal> receivedByCreditor = receivedByCreditor(settlement);

        assertMoney("165.00", paidByDebtor.get("Mihai"));
        assertMoney("45.00", paidByDebtor.get("Ana"));

        assertMoney("135.00", receivedByCreditor.get("Sorin"));
        assertMoney("75.00", receivedByCreditor.get("Vlad"));
    }

    @Test
    void previewSplit_shouldKeepTotalAllocatedAmountEqualToExpenseAmount_whenAmountDoesNotDivideExactly() {
        Event event = createEvent("Rounding test");

        Participant sorin = createParticipant(event, "Sorin", true);
        createParticipant(event, "Ana", true);
        createParticipant(event, "Vlad", true);

        Expense snacks = createExpense(event, "Snacks", "100.00", ExpenseCategory.FOOD);
        addExpensePayment(snacks, sorin, "100.00");

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        BigDecimal totalOwed = result.getBalances().stream()
                .map(PersonBalanceDTO::getOwedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertMoney("100.00", totalOwed);

        List<BigDecimal> owedAmounts = result.getBalances().stream()
                .map(PersonBalanceDTO::getOwedAmount)
                .sorted(Comparator.naturalOrder())
                .toList();

        assertEquals(List.of(
                new BigDecimal("33.33"),
                new BigDecimal("33.33"),
                new BigDecimal("33.34")
        ), owedAmounts);
    }

    @Test
    void previewSplit_shouldExcludeInactiveParticipants() {
        Event event = createEvent("Inactive participant test");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        createParticipant(event, "Vlad", false);

        Expense dinner = createExpense(event, "Dinner", "100.00", ExpenseCategory.FOOD);
        addExpensePayment(dinner, sorin, "100.00");

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        assertEquals(2, result.getBalances().size());

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertTrue(balancesByName.containsKey("Sorin"));
        assertTrue(balancesByName.containsKey("Ana"));

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "100.00", "50.00", "50.00");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "50.00", "-50.00");
    }

    @Test
    void previewSplit_shouldUseExpenseSpecificSplitRule_whenExpenseRuleExists() {
        Event event = createEvent("Weekend Brasov");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);
        Participant mihai = createParticipant(event, "Mihai", true);

        Expense lidl = createExpense(event, "Lidl", "300.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "300.00");

        Expense taxi = createExpense(event, "Taxi", "120.00", ExpenseCategory.TRANSPORT);
        addExpensePayment(taxi, ana, "120.00");

        Expense pizza = createExpense(event, "Pizza", "240.00", ExpenseCategory.FOOD);
        addExpensePayment(pizza, vlad, "240.00");

        createExpenseSplitRule(event, taxi, List.of(sorin, ana, vlad));

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "300.00", "175.00", "125.00");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "120.00", "175.00", "-55.00");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "240.00", "175.00", "65.00");
        assertBalance(balancesByName.get("Mihai"), mihai.getId(), "Mihai", "0.00", "135.00", "-135.00");
    }

    @Test
    void getSettlementTransactions_shouldUseExpenseSpecificSplitRule_whenExpenseRuleExists() {
        Event event = createEvent("Weekend Brasov");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);
        Participant mihai = createParticipant(event, "Mihai", true);

        Expense lidl = createExpense(event, "Lidl", "300.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "300.00");

        Expense taxi = createExpense(event, "Taxi", "120.00", ExpenseCategory.TRANSPORT);
        addExpensePayment(taxi, ana, "120.00");

        Expense pizza = createExpense(event, "Pizza", "240.00", ExpenseCategory.FOOD);
        addExpensePayment(pizza, vlad, "240.00");

        createExpenseSplitRule(event, taxi, List.of(sorin, ana, vlad));

        SettlementViewDTO settlement = splitService.getSettlementTransactions(event.getId());

        assertNotNull(settlement);
        assertEquals(event.getId(), settlement.getEventId());
        assertMoney("190.00", sumTransactions(settlement.getTransactions()));

        Map<String, BigDecimal> paidByDebtor = paidByDebtor(settlement);
        Map<String, BigDecimal> receivedByCreditor = receivedByCreditor(settlement);

        assertMoney("135.00", paidByDebtor.get("Mihai"));
        assertMoney("55.00", paidByDebtor.get("Ana"));

        assertMoney("125.00", receivedByCreditor.get("Sorin"));
        assertMoney("65.00", receivedByCreditor.get("Vlad"));
    }

    @Test
    void previewSplit_shouldUseItemSpecificSplitRule_whenItemRuleExists() {
        Event event = createEvent("Lidl with items");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);
        Participant mihai = createParticipant(event, "Mihai", true);

        Expense lidl = createExpense(event, "Lidl", "240.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "240.00");

        ExpenseItem bere = addExpenseItem(lidl, "bere", "10", "7.00", "70.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "carne", "5", "30.00", "150.00", ExpenseCategory.FOOD);
        addExpenseItem(lidl, "paine", "4", "5.00", "20.00", ExpenseCategory.FOOD);

        createItemSplitRule(event, bere, List.of(sorin, vlad, mihai));

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "240.00", "65.83", "174.17");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "42.50", "-42.50");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "65.83", "-65.83");
        assertBalance(balancesByName.get("Mihai"), mihai.getId(), "Mihai", "0.00", "65.84", "-65.84");

        assertMoney("240.00", totalOwed(result));
    }

    @Test
    void previewSplit_shouldUseExpenseRuleAsFallbackForItemsWithoutItemRule() {
        Event event = createEvent("Expense rule fallback for items");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);
        Participant mihai = createParticipant(event, "Mihai", true);

        Expense lidl = createExpense(event, "Lidl", "240.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "240.00");

        ExpenseItem bere = addExpenseItem(lidl, "bere", "10", "7.00", "70.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "carne", "5", "30.00", "150.00", ExpenseCategory.FOOD);
        addExpenseItem(lidl, "paine", "4", "5.00", "20.00", ExpenseCategory.FOOD);

        createExpenseSplitRule(event, lidl, List.of(sorin, ana));
        createItemSplitRule(event, bere, List.of(sorin, vlad, mihai));

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "240.00", "108.33", "131.67");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "85.00", "-85.00");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "23.33", "-23.33");
        assertBalance(balancesByName.get("Mihai"), mihai.getId(), "Mihai", "0.00", "23.34", "-23.34");

        assertMoney("240.00", totalOwed(result));
    }

    @Test
    void previewSplit_shouldUseExpenseRuleForAllItems_whenNoItemRuleExists() {
        Event event = createEvent("Expense rule for all items");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);
        Participant mihai = createParticipant(event, "Mihai", true);

        Expense lidl = createExpense(event, "Lidl", "240.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "240.00");

        addExpenseItem(lidl, "bere", "10", "7.00", "70.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "carne", "5", "30.00", "150.00", ExpenseCategory.FOOD);
        addExpenseItem(lidl, "paine", "4", "5.00", "20.00", ExpenseCategory.FOOD);

        createExpenseSplitRule(event, lidl, List.of(sorin, ana));

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "240.00", "120.00", "120.00");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "120.00", "-120.00");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "0.00", "0.00");
        assertBalance(balancesByName.get("Mihai"), mihai.getId(), "Mihai", "0.00", "0.00", "0.00");

        assertMoney("240.00", totalOwed(result));
    }

    @Test
    void previewSplit_shouldFail_whenExpenseHasNoPayments() {
        Event event = createEvent("Missing payments test");

        createParticipant(event, "Sorin", true);
        createParticipant(event, "Ana", true);

        createExpense(event, "Dinner", "100.00", ExpenseCategory.FOOD);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> splitService.previewSplit(event.getId(), null)
        );

        assertTrue(exception.getMessage().contains("no payments"));
    }

    @Test
    void previewSplit_shouldFail_whenExpensePaymentsTotalDoesNotMatchExpenseAmount() {
        Event event = createEvent("Invalid payments total test");

        Participant sorin = createParticipant(event, "Sorin", true);
        createParticipant(event, "Ana", true);

        Expense dinner = createExpense(event, "Dinner", "100.00", ExpenseCategory.FOOD);
        addExpensePayment(dinner, sorin, "90.00");

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> splitService.previewSplit(event.getId(), null)
        );

        assertTrue(exception.getMessage().contains("payments total"));
    }

    @Test
    void previewSplit_shouldFail_whenExpenseRuleContainsInactiveParticipant() {
        Event event = createEvent("Invalid expense rule test");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", false);

        Expense taxi = createExpense(event, "Taxi", "90.00", ExpenseCategory.TRANSPORT);
        addExpensePayment(taxi, sorin, "90.00");

        createExpenseSplitRule(event, taxi, List.of(sorin, ana, vlad));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> splitService.previewSplit(event.getId(), null)
        );

        assertTrue(exception.getMessage().contains("inactive") || exception.getMessage().contains("invalid"));
    }

    @Test
    void previewSplit_shouldFail_whenItemRuleContainsInactiveParticipant() {
        Event event = createEvent("Invalid item rule test");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", false);

        Expense lidl = createExpense(event, "Lidl", "70.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "70.00");

        ExpenseItem bere = addExpenseItem(lidl, "bere", "10", "7.00", "70.00", ExpenseCategory.ALCOHOL);

        createItemSplitRule(event, bere, List.of(sorin, ana, vlad));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> splitService.previewSplit(event.getId(), null)
        );

        assertTrue(exception.getMessage().contains("inactive") || exception.getMessage().contains("invalid"));
    }

    @Test
    void previewSplit_shouldUseCategoryRuleForItemsWithoutItemRule() {
        Event event = createEvent("Category rule for items");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);

        Expense lidl = createExpense(event, "Lidl", "180.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "180.00");

        addExpenseItem(lidl, "bere", "10", "10.00", "100.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "paine", "4", "5.00", "20.00", ExpenseCategory.FOOD);
        addExpenseItem(lidl, "suc", "6", "10.00", "60.00", ExpenseCategory.DRINKS);

        createCategorySplitRule(event, ExpenseCategory.ALCOHOL, List.of(sorin, vlad));

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "180.00", "76.66", "103.34");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "26.66", "-26.66");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "76.68", "-76.68");

        assertMoney("180.00", totalOwed(result));
    }

    @Test
    void previewSplit_shouldUseItemRuleBeforeCategoryRule() {
        Event event = createEvent("Item rule before category rule");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);

        Expense lidl = createExpense(event, "Lidl", "160.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "160.00");

        ExpenseItem bere = addExpenseItem(lidl, "bere", "10", "10.00", "100.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "vin", "3", "20.00", "60.00", ExpenseCategory.ALCOHOL);

        createCategorySplitRule(event, ExpenseCategory.ALCOHOL, List.of(sorin, vlad));
        createItemSplitRule(event, bere, List.of(ana, vlad));

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "160.00", "30.00", "130.00");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "50.00", "-50.00");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "80.00", "-80.00");

        assertMoney("160.00", totalOwed(result));
    }

    @Test
    void previewSplit_shouldUseCategoryRuleBeforeExpenseRuleForItems() {
        Event event = createEvent("Category rule before expense rule");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);

        Expense lidl = createExpense(event, "Lidl", "150.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "150.00");

        addExpenseItem(lidl, "bere", "10", "10.00", "100.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "paine", "10", "5.00", "50.00", ExpenseCategory.FOOD);

        createExpenseSplitRule(event, lidl, List.of(sorin, ana));
        createCategorySplitRule(event, ExpenseCategory.ALCOHOL, List.of(ana, vlad));

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "150.00", "25.00", "125.00");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "75.00", "-75.00");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "50.00", "-50.00");

        assertMoney("150.00", totalOwed(result));
    }

    @Test
    void previewSplit_shouldUseCategoryRuleForExpenseWithoutItems() {
        Event event = createEvent("Category rule for expense without items");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);

        Expense taxi = createExpense(event, "Taxi", "90.00", ExpenseCategory.TRANSPORT);
        addExpensePayment(taxi, sorin, "90.00");

        createCategorySplitRule(event, ExpenseCategory.TRANSPORT, List.of(ana, vlad));

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "90.00", "0.00", "90.00");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "45.00", "-45.00");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "45.00", "-45.00");

        assertMoney("90.00", totalOwed(result));
    }

    @Test
    void previewSplit_shouldUsePercentageSplitRuleForExpenseWithoutItems() {
        Event event = createEvent("Percentage expense split");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);

        Expense cazare = createExpense(event, "Cazare", "1000.00", ExpenseCategory.ACCOMMODATION);
        addExpensePayment(cazare, sorin, "1000.00");

        Map<Participant, String> percentages = new LinkedHashMap<>();
        percentages.put(sorin, "50");
        percentages.put(ana, "25");
        percentages.put(vlad, "25");

        createExpensePercentageSplitRule(event, cazare, percentages);

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "1000.00", "500.00", "500.00");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "250.00", "-250.00");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "250.00", "-250.00");

        assertMoney("1000.00", totalOwed(result));
    }

    @Test
    void previewSplit_shouldUsePercentageSplitRuleForItem() {
        Event event = createEvent("Percentage item split");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);

        Expense lidl = createExpense(event, "Lidl", "200.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "200.00");

        ExpenseItem bere = addExpenseItem(lidl, "bere", "10", "10.00", "100.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "mancare", "10", "10.00", "100.00", ExpenseCategory.FOOD);

        Map<Participant, String> percentages = new LinkedHashMap<>();
        percentages.put(sorin, "50");
        percentages.put(ana, "30");
        percentages.put(vlad, "20");

        createItemPercentageSplitRule(event, bere, percentages);

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        /*
         * bere 100 percentage:
         * Sorin 50, Ana 30, Vlad 20
         *
         * mancare 100 default equal:
         * Sorin 33.33, Ana 33.33, Vlad 33.34
         */
        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "200.00", "83.33", "116.67");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "63.33", "-63.33");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "53.34", "-53.34");

        assertMoney("200.00", totalOwed(result));
    }

    @Test
    void previewSplit_shouldUsePercentageSplitRuleForCategory() {
        Event event = createEvent("Percentage category split");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);

        Expense lidl = createExpense(event, "Lidl", "200.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "200.00");

        addExpenseItem(lidl, "bere", "10", "10.00", "100.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "vin", "2", "25.00", "50.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "paine", "10", "5.00", "50.00", ExpenseCategory.FOOD);

        Map<Participant, String> percentages = new LinkedHashMap<>();
        percentages.put(sorin, "50");
        percentages.put(ana, "25");
        percentages.put(vlad, "25");

        createCategoryPercentageSplitRule(event, ExpenseCategory.ALCOHOL, percentages);

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        /*
         * alcohol total 150 percentage:
         * Sorin 75, Ana 37.50, Vlad 37.50
         *
         * paine 50 default equal:
         * Sorin 16.66, Ana 16.66, Vlad 16.68
         */
        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "200.00", "91.66", "108.34");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "54.16", "-54.16");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "54.18", "-54.18");

        assertMoney("200.00", totalOwed(result));
    }

    @Test
    void getSettlementTransactions_shouldUsePercentageSplitRule() {
        Event event = createEvent("Percentage settlement");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);

        Expense cazare = createExpense(event, "Cazare", "1000.00", ExpenseCategory.ACCOMMODATION);
        addExpensePayment(cazare, sorin, "1000.00");

        Map<Participant, String> percentages = new LinkedHashMap<>();
        percentages.put(sorin, "50");
        percentages.put(ana, "25");
        percentages.put(vlad, "25");

        createExpensePercentageSplitRule(event, cazare, percentages);

        SettlementViewDTO settlement = splitService.getSettlementTransactions(event.getId());

        assertNotNull(settlement);
        assertEquals(event.getId(), settlement.getEventId());
        assertMoney("500.00", sumTransactions(settlement.getTransactions()));

        Map<String, BigDecimal> paidByDebtor = paidByDebtor(settlement);
        Map<String, BigDecimal> receivedByCreditor = receivedByCreditor(settlement);

        assertMoney("250.00", paidByDebtor.get("Ana"));
        assertMoney("250.00", paidByDebtor.get("Vlad"));
        assertMoney("500.00", receivedByCreditor.get("Sorin"));
    }

    @Test
    void previewSplit_shouldUseSharesSplitRuleForExpenseWithoutItems() {
        Event event = createEvent("Shares expense split");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);

        Expense cazare = createExpense(event, "Cazare", "1000.00", ExpenseCategory.ACCOMMODATION);
        addExpensePayment(cazare, sorin, "1000.00");

        Map<Participant, String> shares = new LinkedHashMap<>();
        shares.put(sorin, "2");
        shares.put(ana, "1");
        shares.put(vlad, "1");

        createExpenseSharesSplitRule(event, cazare, shares);

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "1000.00", "500.00", "500.00");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "250.00", "-250.00");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "250.00", "-250.00");

        assertMoney("1000.00", totalOwed(result));
    }

    @Test
    void previewSplit_shouldUseSharesSplitRuleForItem() {
        Event event = createEvent("Shares item split");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);

        Expense lidl = createExpense(event, "Lidl", "200.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "200.00");

        ExpenseItem bere = addExpenseItem(lidl, "bere", "10", "10.00", "100.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "mancare", "10", "10.00", "100.00", ExpenseCategory.FOOD);

        Map<Participant, String> shares = new LinkedHashMap<>();
        shares.put(sorin, "2");
        shares.put(ana, "1");
        shares.put(vlad, "1");

        createItemSharesSplitRule(event, bere, shares);

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        /*
         * bere 100 shares 2:1:1
         * Sorin 50, Ana 25, Vlad 25
         *
         * mancare 100 default equal
         * Sorin 33.33, Ana 33.33, Vlad 33.34
         */
        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "200.00", "83.33", "116.67");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "58.33", "-58.33");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "58.34", "-58.34");

        assertMoney("200.00", totalOwed(result));
    }

    @Test
    void previewSplit_shouldUseSharesSplitRuleForCategory() {
        Event event = createEvent("Shares category split");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);

        Expense lidl = createExpense(event, "Lidl", "200.00", ExpenseCategory.GROCERIES);
        addExpensePayment(lidl, sorin, "200.00");

        addExpenseItem(lidl, "bere", "10", "10.00", "100.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "vin", "2", "25.00", "50.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "paine", "10", "5.00", "50.00", ExpenseCategory.FOOD);

        Map<Participant, String> shares = new LinkedHashMap<>();
        shares.put(sorin, "2");
        shares.put(ana, "1");
        shares.put(vlad, "1");

        createCategorySharesSplitRule(event, ExpenseCategory.ALCOHOL, shares);

        SplitPreviewDTO result = splitService.previewSplit(event.getId(), null);

        Map<String, PersonBalanceDTO> balancesByName = balancesByName(result);

        /*
         * ALCOHOL total 150 split shares 2:1:1
         * Sorin 75, Ana 37.50, Vlad 37.50
         *
         * paine 50 default equal
         * Sorin 16.66, Ana 16.66, Vlad 16.68
         */
        assertBalance(balancesByName.get("Sorin"), sorin.getId(), "Sorin", "200.00", "91.66", "108.34");
        assertBalance(balancesByName.get("Ana"), ana.getId(), "Ana", "0.00", "54.16", "-54.16");
        assertBalance(balancesByName.get("Vlad"), vlad.getId(), "Vlad", "0.00", "54.18", "-54.18");

        assertMoney("200.00", totalOwed(result));
    }

    @Test
    void getSettlementTransactions_shouldUseSharesSplitRule() {
        Event event = createEvent("Shares settlement");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);

        Expense cazare = createExpense(event, "Cazare", "1000.00", ExpenseCategory.ACCOMMODATION);
        addExpensePayment(cazare, sorin, "1000.00");

        Map<Participant, String> shares = new LinkedHashMap<>();
        shares.put(sorin, "2");
        shares.put(ana, "1");
        shares.put(vlad, "1");

        createExpenseSharesSplitRule(event, cazare, shares);

        SettlementViewDTO settlement = splitService.getSettlementTransactions(event.getId());

        assertNotNull(settlement);
        assertEquals(event.getId(), settlement.getEventId());
        assertMoney("500.00", sumTransactions(settlement.getTransactions()));

        Map<String, BigDecimal> paidByDebtor = paidByDebtor(settlement);
        Map<String, BigDecimal> receivedByCreditor = receivedByCreditor(settlement);

        assertMoney("250.00", paidByDebtor.get("Ana"));
        assertMoney("250.00", paidByDebtor.get("Vlad"));
        assertMoney("500.00", receivedByCreditor.get("Sorin"));
    }

    /// helpers

    private Event createEvent(String name) {
        Event event = new Event();
        event.setName(name);
        event.setCurrency("RON");
        event.setStatus(EventStatus.DRAFT);
        return eventRepository.saveAndFlush(event);
    }

    private Participant createParticipant(Event event, String displayName, boolean active) {
        Participant participant = new Participant();
        participant.setEvent(event);
        participant.setDisplayName(displayName);
        participant.setActive(active);
        return participantRepository.saveAndFlush(participant);
    }

    private Expense createExpense(Event event, String title, String amount, ExpenseCategory category) {
        Expense expense = new Expense();
        expense.setEvent(event);
        expense.setTitle(title);
        expense.setAmount(new BigDecimal(amount));
        expense.setCategory(category);
        return expenseRepository.saveAndFlush(expense);
    }

    private ExpenseItem addExpenseItem(Expense expense, String name, String quantity, String unitPrice, String amount, ExpenseCategory category) {
        ExpenseItem item = new ExpenseItem();
        item.setExpense(expense);
        item.setName(name);
        item.setQuantity(new BigDecimal(quantity));
        item.setUnitPrice(new BigDecimal(unitPrice));
        item.setAmount(new BigDecimal(amount));
        item.setCategory(category);

        return expenseItemRepository.saveAndFlush(item);
    }

    private void addExpensePayment(Expense expense, Participant paidBy, String amount) {
        ExpensePayment payment = new ExpensePayment();
        payment.setExpense(expense);
        payment.setPaidByParticipant(paidBy);
        payment.setAmount(new BigDecimal(amount));
        payment.setNote(null);

        expensePaymentRepository.saveAndFlush(payment);
    }

    private SplitRule createExpenseSplitRule(Event event, Expense expense, List<Participant> participants) {
        SplitRule splitRule = new SplitRule();
        splitRule.setEvent(event);
        splitRule.setTargetExpense(expense);
        splitRule.setRuleType(SplitRuleType.EXPENSE_SPLIT);
        splitRule.setTargetType(SplitTargetType.EXPENSE);
        splitRule.setSplitMethod(SplitMethod.EQUAL);
        splitRule.setActive(true);

        participants.forEach(splitRule::addParticipant);

        return splitRuleRepository.saveAndFlush(splitRule);
    }

    private SplitRule createCategorySplitRule(
            Event event,
            ExpenseCategory category,
            List<Participant> participants
    ) {
        SplitRule splitRule = new SplitRule();
        splitRule.setEvent(event);
        splitRule.setTargetCategory(category);
        splitRule.setRuleType(SplitRuleType.CATEGORY_SPLIT);
        splitRule.setTargetType(SplitTargetType.CATEGORY);
        splitRule.setSplitMethod(SplitMethod.EQUAL);
        splitRule.setActive(true);

        participants.forEach(splitRule::addParticipant);

        return splitRuleRepository.saveAndFlush(splitRule);
    }

    private SplitRule createItemSplitRule(Event event, ExpenseItem item, List<Participant> participants) {
        SplitRule splitRule = new SplitRule();
        splitRule.setEvent(event);
        splitRule.setTargetExpenseItem(item);
        splitRule.setRuleType(SplitRuleType.ITEM_SPLIT);
        splitRule.setTargetType(SplitTargetType.ITEM);
        splitRule.setSplitMethod(SplitMethod.EQUAL);
        splitRule.setActive(true);

        participants.forEach(splitRule::addParticipant);

        return splitRuleRepository.saveAndFlush(splitRule);
    }

    private SplitRule createExpensePercentageSplitRule(
            Event event,
            Expense expense,
            Map<Participant, String> percentages
    ) {
        SplitRule splitRule = new SplitRule();
        splitRule.setEvent(event);
        splitRule.setTargetExpense(expense);
        splitRule.setRuleType(SplitRuleType.EXPENSE_SPLIT);
        splitRule.setTargetType(SplitTargetType.EXPENSE);
        splitRule.setSplitMethod(SplitMethod.PERCENTAGE);
        splitRule.setActive(true);

        percentages.forEach((participant, percentage) ->
                splitRule.addParticipant(participant, new BigDecimal(percentage))
        );

        return splitRuleRepository.saveAndFlush(splitRule);
    }

    private SplitRule createItemPercentageSplitRule(
            Event event,
            ExpenseItem item,
            Map<Participant, String> percentages
    ) {
        SplitRule splitRule = new SplitRule();
        splitRule.setEvent(event);
        splitRule.setTargetExpenseItem(item);
        splitRule.setRuleType(SplitRuleType.ITEM_SPLIT);
        splitRule.setTargetType(SplitTargetType.ITEM);
        splitRule.setSplitMethod(SplitMethod.PERCENTAGE);
        splitRule.setActive(true);

        percentages.forEach((participant, percentage) ->
                splitRule.addParticipant(participant, new BigDecimal(percentage))
        );

        return splitRuleRepository.saveAndFlush(splitRule);
    }

    private SplitRule createCategoryPercentageSplitRule(
            Event event,
            ExpenseCategory category,
            Map<Participant, String> percentages
    ) {
        SplitRule splitRule = new SplitRule();
        splitRule.setEvent(event);
        splitRule.setTargetCategory(category);
        splitRule.setRuleType(SplitRuleType.CATEGORY_SPLIT);
        splitRule.setTargetType(SplitTargetType.CATEGORY);
        splitRule.setSplitMethod(SplitMethod.PERCENTAGE);
        splitRule.setActive(true);

        percentages.forEach((participant, percentage) ->
                splitRule.addParticipant(participant, new BigDecimal(percentage))
        );

        return splitRuleRepository.saveAndFlush(splitRule);
    }

    private SplitRule createExpenseSharesSplitRule(
            Event event,
            Expense expense,
            Map<Participant, String> shares
    ) {
        SplitRule splitRule = new SplitRule();
        splitRule.setEvent(event);
        splitRule.setTargetExpense(expense);
        splitRule.setRuleType(SplitRuleType.EXPENSE_SPLIT);
        splitRule.setTargetType(SplitTargetType.EXPENSE);
        splitRule.setSplitMethod(SplitMethod.SHARES);
        splitRule.setActive(true);

        shares.forEach((participant, shareValue) ->
                splitRule.addParticipant(participant, new BigDecimal(shareValue))
        );

        return splitRuleRepository.saveAndFlush(splitRule);
    }

    private SplitRule createItemSharesSplitRule(
            Event event,
            ExpenseItem item,
            Map<Participant, String> shares
    ) {
        SplitRule splitRule = new SplitRule();
        splitRule.setEvent(event);
        splitRule.setTargetExpenseItem(item);
        splitRule.setRuleType(SplitRuleType.ITEM_SPLIT);
        splitRule.setTargetType(SplitTargetType.ITEM);
        splitRule.setSplitMethod(SplitMethod.SHARES);
        splitRule.setActive(true);

        shares.forEach((participant, shareValue) ->
                splitRule.addParticipant(participant, new BigDecimal(shareValue))
        );

        return splitRuleRepository.saveAndFlush(splitRule);
    }

    private SplitRule createCategorySharesSplitRule(
            Event event,
            ExpenseCategory category,
            Map<Participant, String> shares
    ) {
        SplitRule splitRule = new SplitRule();
        splitRule.setEvent(event);
        splitRule.setTargetCategory(category);
        splitRule.setRuleType(SplitRuleType.CATEGORY_SPLIT);
        splitRule.setTargetType(SplitTargetType.CATEGORY);
        splitRule.setSplitMethod(SplitMethod.SHARES);
        splitRule.setActive(true);

        shares.forEach((participant, shareValue) ->
                splitRule.addParticipant(participant, new BigDecimal(shareValue))
        );

        return splitRuleRepository.saveAndFlush(splitRule);
    }

    private Map<String, PersonBalanceDTO> balancesByName(SplitPreviewDTO result) {
        return result.getBalances().stream()
                .collect(Collectors.toMap(PersonBalanceDTO::getParticipantName, Function.identity()));
    }

    private Map<String, BigDecimal> paidByDebtor(SettlementViewDTO settlement) {
        return settlement.getTransactions().stream()
                .collect(Collectors.groupingBy(
                        SettlementTransactionDTO::getFromParticipantName,
                        Collectors.mapping(
                                SettlementTransactionDTO::getAmount,
                                Collectors.reducing(BigDecimal.ZERO, BigDecimal::add)
                        )
                ));
    }

    private Map<String, BigDecimal> receivedByCreditor(SettlementViewDTO settlement) {
        return settlement.getTransactions().stream()
                .collect(Collectors.groupingBy(
                        SettlementTransactionDTO::getToParticipantName,
                        Collectors.mapping(
                                SettlementTransactionDTO::getAmount,
                                Collectors.reducing(BigDecimal.ZERO, BigDecimal::add)
                        )
                ));
    }

    private BigDecimal totalOwed(SplitPreviewDTO result) {
        return result.getBalances().stream()
                .map(PersonBalanceDTO::getOwedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal sumTransactions(List<SettlementTransactionDTO> transactions) {
        return transactions.stream()
                .map(SettlementTransactionDTO::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void assertBalance(
            PersonBalanceDTO actual,
            Long expectedParticipantId,
            String expectedParticipantName,
            String expectedPaidAmount,
            String expectedOwedAmount,
            String expectedNetBalance
    ) {
        assertNotNull(actual);
        assertEquals(expectedParticipantId, actual.getParticipantId());
        assertEquals(expectedParticipantName, actual.getParticipantName());
        assertMoney(expectedPaidAmount, actual.getPaidAmount());
        assertMoney(expectedOwedAmount, actual.getOwedAmount());
        assertMoney(expectedNetBalance, actual.getNetBalance());
    }

    private void assertMoney(String expected, BigDecimal actual) {
        assertNotNull(actual);
        assertEquals(
                0,
                new BigDecimal(expected).compareTo(actual),
                "Expected " + expected + " but got " + actual
        );
    }
}