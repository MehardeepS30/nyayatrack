package com.nyayatrack.model;

/** One row of the DELAY_REASONS table. */
public record DelayReason(int id, String description) {
    @Override
    public String toString() {
        return description;
    }
}
