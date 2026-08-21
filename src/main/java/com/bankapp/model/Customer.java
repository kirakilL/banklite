package com.bankapp.model;

/**
 * Represents a bank customer.
 *
 * Demonstrates encapsulation: every field is {@code private}, and the outside
 * world can only reach the data through public getters/setters. The setters
 * validate their input, so a Customer object can never hold obviously bad
 * state (e.g. a blank name or a malformed email).
 */
public class Customer {

    private int id;
    private String firstName;
    private String lastName;
    private String email;

    /**
     * No-argument constructor. If a class declares no constructors at all,
     * the compiler generates one exactly like this (the "default constructor").
     * Declaring it explicitly keeps it available alongside the overloaded
     * parameterized constructor below.
     */
    public Customer() {
    }

    /**
     * Parameterized constructor — an example of constructor overloading:
     * same name as the class, no return type, different parameter list.
     * The {@code this} keyword distinguishes the instance fields from the
     * constructor parameters that share the same names.
     */
    public Customer(int id, String firstName, String lastName, String email) {
        this.id = id;
        setFirstName(firstName);
        setLastName(lastName);
        setEmail(email);
    }

    /** Convenience constructor for a customer that has not been saved yet (no id). */
    public Customer(String firstName, String lastName, String email) {
        // Constructor chaining: this() calls the constructor above.
        this(0, firstName, lastName, email);
    }

    public int getId() {
        return id;
    }

    /** The DAO sets the id after the database generates it. */
    public void setId(int id) {
        this.id = id;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        if (firstName == null || firstName.isBlank()) {
            throw new IllegalArgumentException("First name is required.");
        }
        this.firstName = firstName.trim();
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        if (lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("Last name is required.");
        }
        this.lastName = lastName.trim();
    }

    public String getEmail() {
        return email;
    }

    /** Basic sanity check — real systems would use stricter validation. */
    public void setEmail(String email) {
        if (email == null || !email.contains("@")) {
            throw new IllegalArgumentException("A valid email address is required.");
        }
        this.email = email.trim().toLowerCase();
    }

    /** Derived value: computed from state instead of stored twice. */
    public String getFullName() {
        return firstName + " " + lastName;
    }

    /** Overriding a method inherited from Object (runtime polymorphism). */
    @Override
    public String toString() {
        return "Customer{id=" + id + ", name='" + getFullName() + "', email='" + email + "'}";
    }
}
