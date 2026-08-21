package com.bankapp.model;

import com.bankapp.exception.InsufficientFundsException;
import com.bankapp.exception.InvalidAmountException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure unit tests for the account model — no database involved.
 * Each test isolates one business rule from the OOP layer.
 */
class AccountTest {

    @Test
    void depositIncreasesBalance() {
        CheckingAccount account = new CheckingAccount("CHK-1", 1, 100.00);
        account.deposit(50.25);
        assertEquals(150.25, account.getBalance(), 0.001);
    }

    @Test
    void depositRejectsZeroAndNegativeAmounts() {
        CheckingAccount account = new CheckingAccount("CHK-1", 1, 100.00);
        // Unchecked exception: invalid input is a programming/validation error.
        assertThrows(InvalidAmountException.class, () -> account.deposit(0));
        assertThrows(InvalidAmountException.class, () -> account.deposit(-5));
        assertEquals(100.00, account.getBalance(), 0.001);
    }

    @Test
    void checkingAllowsOverdraftWithinLimit() throws Exception {
        CheckingAccount account = new CheckingAccount("CHK-1", 1, 100.00);
        account.withdraw(300.00); // dips 200 into the 500 overdraft
        assertEquals(-200.00, account.getBalance(), 0.001);
    }

    @Test
    void checkingRejectsWithdrawalBeyondOverdraft() {
        CheckingAccount account = new CheckingAccount("CHK-1", 1, 100.00);
        InsufficientFundsException e = assertThrows(InsufficientFundsException.class,
                () -> account.withdraw(700.00)); // > 100 + 500 available
        assertEquals(700.00, e.getRequested(), 0.001);
        assertEquals(600.00, e.getAvailable(), 0.001);
        assertEquals(100.00, account.getBalance(), 0.001); // unchanged on failure
    }

    @Test
    void savingsEnforcesMinimumBalance() {
        SavingsAccount account = new SavingsAccount("SAV-1", 1, 100.00);
        // 100 - 25 minimum = 75 available; 80 must fail.
        assertThrows(InsufficientFundsException.class, () -> account.withdraw(80.00));
        assertEquals(100.00, account.getBalance(), 0.001);
    }

    @Test
    void savingsAppliesMonthlyInterest() {
        SavingsAccount account = new SavingsAccount("SAV-1", 1, 5000.00, 0.045);
        double credited = account.applyMonthlyInterest();
        // 5000 * 0.045 / 12 = 18.75
        assertEquals(18.75, credited, 0.001);
        assertEquals(5018.75, account.getBalance(), 0.001);
    }

    @Test
    void polymorphicWithdrawDispatchesToSubclassRules() throws Exception {
        // Both references have the abstract type Account...
        List<Account> accounts = new ArrayList<>();
        accounts.add(new CheckingAccount("CHK-1", 1, 0.00));
        accounts.add(new SavingsAccount("SAV-1", 1, 0.00));

        // ...but the same call behaves differently per subclass at runtime:
        accounts.get(0).withdraw(100.00);          // checking: overdraft OK
        assertEquals(-100.00, accounts.get(0).getBalance(), 0.001);

        assertThrows(InsufficientFundsException.class,
                () -> accounts.get(1).withdraw(100.00)); // savings: refused

        assertEquals("CHECKING", accounts.get(0).getAccountType());
        assertEquals("SAVINGS", accounts.get(1).getAccountType());
    }

    @Test
    void interestBearingIsACapabilityOnlySavingsHas() {
        Account checking = new CheckingAccount("CHK-1", 1, 100.00);
        Account savings = new SavingsAccount("SAV-1", 1, 100.00);
        assertTrue(savings instanceof InterestBearing);
        assertTrue(!(checking instanceof InterestBearing));
    }
}
