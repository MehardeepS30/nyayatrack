package com.nyayatrack.model;

/** One row of the COURTS table. toString() is what the ComboBox shows. */
public record Court(int id, String name, String city) {
    @Override
    public String toString() {
        return name + " (" + city + ")";
    }
}
