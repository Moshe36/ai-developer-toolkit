package com.example.library.lending;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

import com.example.library.constants.FeeLimitConstants;
import com.example.library.constants.HoldConstants;
import com.example.library.constants.LoanLimitConstants;
import com.example.library.constants.LoanPeriodConstants;
import com.example.library.constants.LostCopyConstants;
import com.example.library.constants.RenewalConstants;
import com.example.library.domain.CopyStatus;
import com.example.library.domain.MemberType;
import com.example.library.exception.ErrorCode;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Lending rule table bound from {@code library.lending} in application.yml.
 */
@ConfigurationProperties(prefix = "library.lending")
public class LendingRulesProperties {

    public static class ActionRule {
        private CopyStatus requiredStatus;
        private CopyStatus resultingStatus;
        private ErrorCode violation;
        private String message;

        public CopyStatus getRequiredStatus() {
            return requiredStatus;
        }

        public void setRequiredStatus(CopyStatus requiredStatus) {
            this.requiredStatus = requiredStatus;
        }

        public CopyStatus getResultingStatus() {
            return resultingStatus;
        }

        public void setResultingStatus(CopyStatus resultingStatus) {
            this.resultingStatus = resultingStatus;
        }

        public ErrorCode getViolation() {
            return violation;
        }

        public void setViolation(ErrorCode violation) {
            this.violation = violation;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

    public static class TerminalRule {
        private ErrorCode violation;
        private String message;

        public ErrorCode getViolation() {
            return violation;
        }

        public void setViolation(ErrorCode violation) {
            this.violation = violation;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

    public static class LoanRule {
        private int defaultDays = LoanPeriodConstants.DEFAULT_LOAN_DAYS;
        private int minDays = LoanPeriodConstants.MIN_LOAN_DAYS;
        private int maxDays = LoanPeriodConstants.MAX_LOAN_DAYS;

        public int getDefaultDays() {
            return defaultDays;
        }

        public void setDefaultDays(int defaultDays) {
            this.defaultDays = defaultDays;
        }

        public int getMinDays() {
            return minDays;
        }

        public void setMinDays(int minDays) {
            this.minDays = minDays;
        }

        public int getMaxDays() {
            return maxDays;
        }

        public void setMaxDays(int maxDays) {
            this.maxDays = maxDays;
        }
    }

    public static class MemberLimitRule {
        private int maxCheckedOut = LoanLimitConstants.DEFAULT_MAX_CHECKED_OUT;
        /** Limit per member type; a type that is not listed uses its built-in default (STANDARD: max-checked-out). */
        private Map<MemberType, Integer> byType = defaultByType();

        private static Map<MemberType, Integer> defaultByType() {
            Map<MemberType, Integer> limits = new EnumMap<>(MemberType.class);
            limits.put(MemberType.SENIOR, LoanLimitConstants.DEFAULT_SENIOR_MAX_CHECKED_OUT);
            limits.put(MemberType.STAFF, LoanLimitConstants.DEFAULT_STAFF_MAX_CHECKED_OUT);
            return limits;
        }

        public int getMaxCheckedOut() {
            return maxCheckedOut;
        }

        public void setMaxCheckedOut(int maxCheckedOut) {
            this.maxCheckedOut = maxCheckedOut;
        }

        public Map<MemberType, Integer> getByType() {
            return byType;
        }

        public void setByType(Map<MemberType, Integer> byType) {
            this.byType = byType;
        }
    }

    public static class OverdueBlockRule {
        private boolean enabled = true;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }

    public static class FeeLimitRule {
        private boolean enabled = true;
        private BigDecimal limit = FeeLimitConstants.DEFAULT_FEE_LIMIT;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public BigDecimal getLimit() {
            return limit;
        }

        public void setLimit(BigDecimal limit) {
            this.limit = limit;
        }
    }

    public static class RenewalRule {
        private int maxRenewals = RenewalConstants.DEFAULT_MAX_RENEWALS;
        private int extensionDays = RenewalConstants.DEFAULT_EXTENSION_DAYS;

        public int getMaxRenewals() {
            return maxRenewals;
        }

        public void setMaxRenewals(int maxRenewals) {
            this.maxRenewals = maxRenewals;
        }

        public int getExtensionDays() {
            return extensionDays;
        }

        public void setExtensionDays(int extensionDays) {
            this.extensionDays = extensionDays;
        }
    }

    public static class LostCopyRule {
        private BigDecimal replacementFee = LostCopyConstants.DEFAULT_REPLACEMENT_FEE;

        public BigDecimal getReplacementFee() {
            return replacementFee;
        }

        public void setReplacementFee(BigDecimal replacementFee) {
            this.replacementFee = replacementFee;
        }
    }

    public static class HoldRule {
        private int days = HoldConstants.DEFAULT_HOLD_DAYS;

        private boolean schedulerEnabled = true;
        private long expiryIntervalMs = HoldConstants.DEFAULT_EXPIRY_INTERVAL_MS;

        public boolean isSchedulerEnabled() {
            return schedulerEnabled;
        }

        public void setSchedulerEnabled(boolean schedulerEnabled) {
            this.schedulerEnabled = schedulerEnabled;
        }

        public long getExpiryIntervalMs() {
            return expiryIntervalMs;
        }

        public void setExpiryIntervalMs(long expiryIntervalMs) {
            this.expiryIntervalMs = expiryIntervalMs;
        }

        public int getDays() {
            return days;
        }

        public void setDays(int days) {
            this.days = days;
        }
    }

    private Map<LendingAction, ActionRule> actions = new EnumMap<>(LendingAction.class);
    private HoldRule hold = new HoldRule();
    private LoanRule loan = new LoanRule();
    private MemberLimitRule memberLimit = new MemberLimitRule();
    private RenewalRule renewal = new RenewalRule();
    private FeeLimitRule feeLimit = new FeeLimitRule();
    private OverdueBlockRule overdueBlock = new OverdueBlockRule();
    private LostCopyRule lostCopy = new LostCopyRule();
    private Map<CopyStatus, TerminalRule> terminalStatuses = new EnumMap<>(CopyStatus.class);

    public Map<LendingAction, ActionRule> getActions() {
        return actions;
    }

    public void setActions(Map<LendingAction, ActionRule> actions) {
        this.actions = actions;
    }

    public HoldRule getHold() {
        return hold;
    }

    public void setHold(HoldRule hold) {
        this.hold = hold;
    }

    public LoanRule getLoan() {
        return loan;
    }

    public void setLoan(LoanRule loan) {
        this.loan = loan;
    }

    public MemberLimitRule getMemberLimit() {
        return memberLimit;
    }

    public void setMemberLimit(MemberLimitRule memberLimit) {
        this.memberLimit = memberLimit;
    }

    public OverdueBlockRule getOverdueBlock() {
        return overdueBlock;
    }

    public void setOverdueBlock(OverdueBlockRule overdueBlock) {
        this.overdueBlock = overdueBlock;
    }

    public LostCopyRule getLostCopy() {
        return lostCopy;
    }

    public void setLostCopy(LostCopyRule lostCopy) {
        this.lostCopy = lostCopy;
    }

    public FeeLimitRule getFeeLimit() {
        return feeLimit;
    }

    public void setFeeLimit(FeeLimitRule feeLimit) {
        this.feeLimit = feeLimit;
    }

    public RenewalRule getRenewal() {
        return renewal;
    }

    public void setRenewal(RenewalRule renewal) {
        this.renewal = renewal;
    }

    public Map<CopyStatus, TerminalRule> getTerminalStatuses() {
        return terminalStatuses;
    }

    public void setTerminalStatuses(Map<CopyStatus, TerminalRule> terminalStatuses) {
        this.terminalStatuses = terminalStatuses;
    }

    /** The same table as the one shipped in application.yml, for code that runs without Spring. */
    public static LendingRulesProperties defaults() {
        LendingRulesProperties properties = new LendingRulesProperties();
        properties.actions.put(LendingAction.CHECKOUT, action(CopyStatus.AVAILABLE, CopyStatus.CHECKED_OUT,
                ErrorCode.COPY_NOT_AVAILABLE, "Copy %d is already checked out."));
        properties.actions.put(LendingAction.RETURN, action(CopyStatus.CHECKED_OUT, CopyStatus.AVAILABLE,
                ErrorCode.COPY_NOT_CHECKED_OUT, "Copy %d is not checked out."));
        properties.actions.put(LendingAction.RETIRE, action(CopyStatus.AVAILABLE, CopyStatus.RETIRED,
                ErrorCode.COPY_NOT_AVAILABLE, "Copy %d is checked out and cannot be retired."));
        properties.actions.put(LendingAction.RENEW, action(CopyStatus.CHECKED_OUT, CopyStatus.CHECKED_OUT,
                ErrorCode.COPY_NOT_CHECKED_OUT, "Copy %d is not checked out."));
        properties.actions.put(LendingAction.LOST, action(CopyStatus.CHECKED_OUT, CopyStatus.RETIRED,
                ErrorCode.COPY_NOT_CHECKED_OUT, "Copy %d is not checked out."));
        TerminalRule retired = new TerminalRule();
        retired.setViolation(ErrorCode.COPY_RETIRED);
        retired.setMessage("Copy %d is retired.");
        properties.terminalStatuses.put(CopyStatus.RETIRED, retired);
        return properties;
    }

    private static ActionRule action(CopyStatus required, CopyStatus resulting, ErrorCode violation,
            String message) {
        ActionRule rule = new ActionRule();
        rule.setRequiredStatus(required);
        rule.setResultingStatus(resulting);
        rule.setViolation(violation);
        rule.setMessage(message);
        return rule;
    }
}
