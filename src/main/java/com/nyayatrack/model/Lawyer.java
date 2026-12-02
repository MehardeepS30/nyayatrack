package com.nyayatrack.model;

public class Lawyer extends Person {
    private final String barId;
    private final String specialization;

    public Lawyer(int id, String name, String barId, String specialization) {
        super(id, name);
        this.barId = barId;
        this.specialization = specialization;
    }

    public String getBarId() {
        return barId;
    }

    public String getSpecialization() {
        return specialization;
    }

    @Override
    public String getRole() {
        return "Lawyer";
    }
}
