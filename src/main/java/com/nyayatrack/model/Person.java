package com.nyayatrack.model;

/** Common parent of Judge, Lawyer and Litigant (inheritance + encapsulation). */
public abstract class Person {
    private final int id;
    private final String name;

    protected Person(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    /** Each subclass says what kind of person it is. */
    public abstract String getRole();

    /** Used by ComboBoxes to display the person. */
    @Override
    public String toString() {
        return name;
    }
}
