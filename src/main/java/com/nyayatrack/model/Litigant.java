package com.nyayatrack.model;

public class Litigant extends Person {
    private final String litigantType;

    public Litigant(int id, String name, String litigantType) {
        super(id, name);
        this.litigantType = litigantType;
    }

    public String getLitigantType() {
        return litigantType;
    }

    @Override
    public String getRole() {
        return "Litigant";
    }
}
