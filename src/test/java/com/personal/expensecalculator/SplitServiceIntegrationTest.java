package com.personal.expensecalculator;

import com.personal.expensecalculator.exceptions.BusinessException;
import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.model.Expense;
import com.personal.expensecalculator.model.ExpenseItem;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SplitRule;
import com.personal.expensecalculator.repository.*;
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
    private SplitRuleRepository splitRuleRepository;

    @Autowired
    private ExpenseItemRepository expenseItemRepository;

    @BeforeEach
    void setUp() {
        splitRuleRepository.deleteAll();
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

        createExpense(event, sorin, "Lidl", "300.00", ExpenseCategory.GROCERIES);
        createExpense(event, ana, "Taxi", "120.00", ExpenseCategory.TRANSPORT);
        createExpense(event, vlad, "Pizza", "240.00", ExpenseCategory.FOOD);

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
    void getSettlementTransactions_shouldGenerateTransactionsThatSettleAllBalances() {
        Event event = createEvent("Weekend Brasov");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", true);
        Participant mihai = createParticipant(event, "Mihai", true);

        createExpense(event, sorin, "Lidl", "300.00", ExpenseCategory.GROCERIES);
        createExpense(event, ana, "Taxi", "120.00", ExpenseCategory.TRANSPORT);
        createExpense(event, vlad, "Pizza", "240.00", ExpenseCategory.FOOD);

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

        createExpense(event, sorin, "Snacks", "100.00", ExpenseCategory.FOOD);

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

        createExpense(event, sorin, "Dinner", "100.00", ExpenseCategory.FOOD);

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

        createExpense(event, sorin, "Lidl", "300.00", ExpenseCategory.GROCERIES);
        Expense taxi = createExpense(event, ana, "Taxi", "120.00", ExpenseCategory.TRANSPORT);
        createExpense(event, vlad, "Pizza", "240.00", ExpenseCategory.FOOD);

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

        createExpense(event, sorin, "Lidl", "300.00", ExpenseCategory.GROCERIES);
        Expense taxi = createExpense(event, ana, "Taxi", "120.00", ExpenseCategory.TRANSPORT);
        createExpense(event, vlad, "Pizza", "240.00", ExpenseCategory.FOOD);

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

        Expense lidl = createExpense(event, sorin, "Lidl", "240.00", ExpenseCategory.GROCERIES);

        ExpenseItem bere = addExpenseItem(lidl, "bere", "10", "7.00", "70.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "carne", "5", "30.00", "150.00", ExpenseCategory.FOOD);
        addExpenseItem(lidl, "paine", "4", "5.00", "20.00", ExpenseCategory.FOOD);

//        expenseRepository.saveAndFlush(lidl);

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

        Expense lidl = createExpense(event, sorin, "Lidl", "240.00", ExpenseCategory.GROCERIES);

        ExpenseItem bere = addExpenseItem(lidl, "bere", "10", "7.00", "70.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "carne", "5", "30.00", "150.00", ExpenseCategory.FOOD);
        addExpenseItem(lidl, "paine", "4", "5.00", "20.00", ExpenseCategory.FOOD);

//        expenseRepository.saveAndFlush(lidl);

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

        Expense lidl = createExpense(event, sorin, "Lidl", "240.00", ExpenseCategory.GROCERIES);

        addExpenseItem(lidl, "bere", "10", "7.00", "70.00", ExpenseCategory.ALCOHOL);
        addExpenseItem(lidl, "carne", "5", "30.00", "150.00", ExpenseCategory.FOOD);
        addExpenseItem(lidl, "paine", "4", "5.00", "20.00", ExpenseCategory.FOOD);

//        expenseRepository.saveAndFlush(lidl);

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
    void previewSplit_shouldFail_whenExpenseRuleContainsInactiveParticipant() {
        Event event = createEvent("Invalid expense rule test");

        Participant sorin = createParticipant(event, "Sorin", true);
        Participant ana = createParticipant(event, "Ana", true);
        Participant vlad = createParticipant(event, "Vlad", false);

        Expense taxi = createExpense(event, sorin, "Taxi", "90.00", ExpenseCategory.TRANSPORT);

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

        Expense lidl = createExpense(event, sorin, "Lidl", "70.00", ExpenseCategory.GROCERIES);
        ExpenseItem bere = addExpenseItem(lidl, "bere", "10", "7.00", "70.00", ExpenseCategory.ALCOHOL);

//        expenseRepository.saveAndFlush(lidl);

        createItemSplitRule(event, bere, List.of(sorin, ana, vlad));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> splitService.previewSplit(event.getId(), null)
        );

        assertTrue(exception.getMessage().contains("inactive") || exception.getMessage().contains("invalid"));
    }

    private Event createEvent(String name) {
        Event event = new Event();
        event.setName(name);
        event.setCurrency("RON");
        event.setStatus(EventStatus.DRAFT);
        return eventRepository.save(event);
    }

    private Participant createParticipant(Event event, String displayName, boolean active) {
        Participant participant = new Participant();
        participant.setEvent(event);
        participant.setDisplayName(displayName);
        participant.setActive(active);
        return participantRepository.save(participant);
    }

    private Expense createExpense(
            Event event,
            Participant paidBy,
            String title,
            String amount,
            ExpenseCategory category
    ) {
        Expense expense = new Expense();
        expense.setEvent(event);
        expense.setPaidByParticipant(paidBy);
        expense.setTitle(title);
        expense.setAmount(new BigDecimal(amount));
        expense.setCategory(category);
        return expenseRepository.save(expense);
    }

    private ExpenseItem addExpenseItem(
            Expense expense,
            String name,
            String quantity,
            String unitPrice,
            String amount,
            ExpenseCategory category
    ) {
        ExpenseItem item = new ExpenseItem();
        item.setExpense(expense);
        item.setName(name);
        item.setQuantity(new BigDecimal(quantity));
        item.setUnitPrice(new BigDecimal(unitPrice));
        item.setAmount(new BigDecimal(amount));
        item.setCategory(category);

        return expenseItemRepository.saveAndFlush(item);
    }

    private SplitRule createExpenseSplitRule(
            Event event,
            Expense expense,
            List<Participant> participants
    ) {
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

    private SplitRule createItemSplitRule(
            Event event,
            ExpenseItem item,
            List<Participant> participants
    ) {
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