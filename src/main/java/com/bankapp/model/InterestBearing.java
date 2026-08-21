package com.bankapp.model;

/**
 * Capability interface for anything that earns interest.
 *
 * An interface is a contract: it declares WHAT an implementing class can
 * do, with no instance state and (traditionally) no implementation.
 * A class implements it with the {@code implements} keyword, and a class
 * may implement many interfaces even though it can extend only one class.
 *
 * The bank applies interest by iterating over Account objects and asking
 * {@code account instanceof InterestBearing} — new interest-earning
 * products can be added later without touching that code.
 */
public interface InterestBearing {

    /** Interface fields are implicitly public static final (constants). */
    int MONTHS_IN_YEAR = 12;

    /** Interface methods are implicitly public and abstract. */
    double getAnnualInterestRate();

    /**
     * Credits one month of interest to the implementing account.
     *
     * @return the amount that was credited
     */
    double applyMonthlyInterest();

    /**
     * A default method (Java 8+): shared behavior that every implementer
     * inherits for free but may override if it needs to.
     *
     * @return simple (non-compounding) interest projected over a year
     */
    default double projectedAnnualInterest(double principal) {
        return principal * getAnnualInterestRate();
    }
}
