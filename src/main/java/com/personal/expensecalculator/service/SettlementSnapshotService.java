package com.personal.expensecalculator.service;

import com.personal.expensecalculator.model.Event;
import com.personal.expensecalculator.model.Participant;
import com.personal.expensecalculator.model.SettlementSnapshot;
import com.personal.expensecalculator.model.SettlementSnapshotBalance;
import com.personal.expensecalculator.model.SettlementSnapshotTransaction;
import com.personal.expensecalculator.repository.ParticipantRepository;
import com.personal.expensecalculator.repository.SettlementSnapshotRepository;
import com.personal.expensecalculator.util.ApiMapper;
import com.personal.expensecalculator.util.MoneyUtils;
import com.personal.generated.model.PersonBalanceDTO;
import com.personal.generated.model.SettlementSnapshotViewDTO;
import com.personal.generated.model.SettlementTransactionDTO;
import com.personal.generated.model.SettlementViewDTO;
import com.personal.generated.model.SplitPreviewDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class SettlementSnapshotService {

    private final SettlementSnapshotRepository settlementSnapshotRepository;
    private final EventService eventService;
    private final SplitService splitService;
    private final ParticipantRepository participantRepository;

    public SettlementSnapshotViewDTO finalizeSettlement(Long eventId) {
        Event event = eventService.getEventEntityById(eventId);

        SplitPreviewDTO preview = splitService.previewSplit(eventId, null);
        SettlementViewDTO settlement = splitService.getSettlementTransactions(eventId);

        List<Participant> participants = participantRepository.findAllByEventIdAndActiveTrue(eventId);
        Map<Long, Participant> participantsById = participants.stream()
                .collect(Collectors.toMap(Participant::getId, Function.identity()));

        SettlementSnapshot snapshot = new SettlementSnapshot();
        snapshot.setEvent(event);
        snapshot.setTotalPaidAmount(totalPaid(preview.getBalances()));
        snapshot.setTotalOwedAmount(totalOwed(preview.getBalances()));
        snapshot.setTotalSettlementAmount(totalSettlement(settlement.getTransactions()));

        for (PersonBalanceDTO balanceDTO : preview.getBalances()) {
            Participant participant = participantsById.get(balanceDTO.getParticipantId());

            SettlementSnapshotBalance balance = new SettlementSnapshotBalance();
            balance.setParticipant(participant);
            balance.setParticipantName(balanceDTO.getParticipantName());
            balance.setPaidAmount(MoneyUtils.normalize(balanceDTO.getPaidAmount()));
            balance.setOwedAmount(MoneyUtils.normalize(balanceDTO.getOwedAmount()));
            balance.setNetBalance(MoneyUtils.normalize(balanceDTO.getNetBalance()));

            snapshot.addBalance(balance);
        }

        for (SettlementTransactionDTO transactionDTO : settlement.getTransactions()) {
            SettlementSnapshotTransaction transaction = new SettlementSnapshotTransaction();
            transaction.setFromParticipant(participantsById.get(transactionDTO.getFromParticipantId()));
            transaction.setFromParticipantName(transactionDTO.getFromParticipantName());
            transaction.setToParticipant(participantsById.get(transactionDTO.getToParticipantId()));
            transaction.setToParticipantName(transactionDTO.getToParticipantName());
            transaction.setAmount(MoneyUtils.normalize(transactionDTO.getAmount()));

            snapshot.addTransaction(transaction);
        }

        return ApiMapper.toSettlementSnapshotViewDTO(settlementSnapshotRepository.save(snapshot));
    }

    @Transactional(readOnly = true)
    public List<SettlementSnapshotViewDTO> listSettlementSnapshotsByEvent(Long eventId) {
        eventService.getEventEntityById(eventId);

        List<SettlementSnapshot> snapshots = settlementSnapshotRepository.findAllByEventIdWithBalances(eventId);
        settlementSnapshotRepository.findAllByEventIdWithTransactions(eventId);

        return snapshots.stream()
                .map(ApiMapper::toSettlementSnapshotViewDTO)
                .toList();
    }

    private BigDecimal totalPaid(List<PersonBalanceDTO> balances) {
        return balances.stream()
                .map(PersonBalanceDTO::getPaidAmount)
                .reduce(MoneyUtils.zero(), BigDecimal::add);
    }

    private BigDecimal totalOwed(List<PersonBalanceDTO> balances) {
        return balances.stream()
                .map(PersonBalanceDTO::getOwedAmount)
                .reduce(MoneyUtils.zero(), BigDecimal::add);
    }

    private BigDecimal totalSettlement(List<SettlementTransactionDTO> transactions) {
        return transactions.stream()
                .map(SettlementTransactionDTO::getAmount)
                .reduce(MoneyUtils.zero(), BigDecimal::add);
    }
}