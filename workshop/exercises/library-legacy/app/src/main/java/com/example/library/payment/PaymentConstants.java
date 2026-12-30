package com.example.library.payment;

import java.math.BigDecimal;

import com.example.library.constants.LateFeeConstants;

public final class PaymentConstants {

    public static final String FIELD_AMOUNT = "amount";
    public static final int AMOUNT_SCALE = LateFeeConstants.FEE_SCALE;
    public static final BigDecimal NO_PAYMENTS = LateFeeConstants.NO_FEE;
    public static final String EXCEEDS_BALANCE_MESSAGE = "Payment of %s exceeds the balance %s of member %d.";
    public static final String NEGATIVE_BALANCE_MESSAGE = "Payment %d left member %d with a negative balance %s";
    public static final String MEMBER_PAYMENTS_PATH = "/members/{memberId}/payments";

    private PaymentConstants() {
    }
}
