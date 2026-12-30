package com.example.library.balance;

import java.math.BigDecimal;
import java.util.Collection;

import com.example.library.domain.Loan;
import com.example.library.domain.Member;
import com.example.library.latefee.LateFeeUtils;

/** Static balance arithmetic and checks shared by the balance services, calculators and the resolver. */
public final class MemberBalanceUtils {

    private MemberBalanceUtils() {
    }

    /** A null sum (member without charged loans) is the empty balance; otherwise the exact sum at fee scale. */
    public static BigDecimal feesOrEmpty(BigDecimal sum) {
        return sum == null ? MemberBalanceConstants.EMPTY_BALANCE : LateFeeUtils.exactScale(sum);
    }

    /** Fees minus payments at fee scale. */
    public static BigDecimal outstanding(BigDecimal fees, BigDecimal totalPaid) {
        return LateFeeUtils.exactScale(fees.subtract(totalPaid));
    }

    /** Outstanding amount of the loans' stored charges minus the payments. */
    public static BigDecimal outstanding(Collection<Loan> loans, BigDecimal totalPaid) {
        return outstanding(LateFeeUtils.sumFees(loans), totalPaid);
    }

    public static boolean isValid(BigDecimal balance) {
        return balance != null && balance.signum() >= 0;
    }

    /** Returns the balance when valid, otherwise fails with the member's id in the message. */
    public static BigDecimal requireValid(Member member, BigDecimal balance) {
        if (!isValid(balance)) {
            throw new IllegalStateException(String.format(MemberBalanceConstants.INVALID_BALANCE_MESSAGE, member.getId(), balance));
        }
        return balance;
    }

    /** True when the balance has reached the limit (at or above it). */
    public static boolean isAtOrAbove(BigDecimal balance, BigDecimal limit) {
        return balance.compareTo(limit) >= 0;
    }

    /** True when the balance still includes the given charge. */
    public static boolean covers(BigDecimal balance, BigDecimal charge) {
        return charge != null && balance.compareTo(charge) >= 0;
    }

    /** True when the amount is larger than the balance. */
    public static boolean exceeds(BigDecimal amount, BigDecimal balance) {
        return amount.compareTo(balance) > 0;
    }

    public static boolean isNegative(BigDecimal balance) {
        return balance.signum() < 0;
    }
}
