package com.personal.expensecalculator.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public final class MoneyUtils {

    private static final int MONEY_SCALE = 2;
    private static final RoundingMode DEFAULT_ROUNDING = RoundingMode.HALF_UP;

    private MoneyUtils() {
    }

    public static BigDecimal normalize(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE, DEFAULT_ROUNDING);
        }

        return value.setScale(MONEY_SCALE, DEFAULT_ROUNDING);
    }

    public static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(MONEY_SCALE, DEFAULT_ROUNDING);
    }

    public static BigDecimal requirePositive(BigDecimal value, String fieldName) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(fieldName + " must be greater than zero.");
        }

        return normalize(value);
    }

    public static BigDecimal multiplyMoney(BigDecimal quantity, BigDecimal unitPrice) {
        BigDecimal safeQuantity = quantity == null ? BigDecimal.ONE : quantity;

        if (safeQuantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Item quantity must be greater than zero.");
        }

        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Item unit price must be greater than or equal to zero.");
        }

        return safeQuantity.multiply(unitPrice).setScale(MONEY_SCALE, DEFAULT_ROUNDING);
    }

    public static List<BigDecimal> splitEqually(BigDecimal amount, int parts) {
        if (amount == null) {
            throw new IllegalArgumentException("Amount cannot be null.");
        }

        if (parts <= 0) {
            throw new IllegalArgumentException("Parts must be greater than zero.");
        }

        BigDecimal normalizedAmount = normalize(amount);

        BigDecimal baseShare = normalizedAmount.divide(
                BigDecimal.valueOf(parts),
                MONEY_SCALE,
                RoundingMode.DOWN
        );

        List<BigDecimal> shares = new ArrayList<>();
        BigDecimal allocated = zero();

        for (int i = 0; i < parts - 1; i++) {
            shares.add(baseShare);
            allocated = allocated.add(baseShare);
        }

        BigDecimal lastShare = normalize(normalizedAmount.subtract(allocated));
        shares.add(lastShare);

        return shares;
    }
}