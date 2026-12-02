package com.nyayatrack.model;

public class Judge extends Person {
    private final int courtId;
    private final String status;

    public Judge(int id, String name, int courtId, String status) {
        super(id, name);
        this.courtId = courtId;
        this.status = status;
    }

    public int getCourtId() {
        return courtId;
    }

    public String getStatus() {
        return status;
    }

    @Override
    public String getRole() {
        return "Judge";
    }
}
