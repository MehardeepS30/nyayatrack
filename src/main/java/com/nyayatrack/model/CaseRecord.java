package com.nyayatrack.model;

import java.time.LocalDate;

/**
 * A case as shown on screen: CASES row + court name + judge name
 * + two calculated values (total delay days, number of adjourned hearings).
 */
public record CaseRecord(int id, String number, String type, LocalDate filingDate,
                         String status, String courtName, String judgeName,
                         int delayDays, int adjournments) {

    public boolean isOpen() {
        return "Pending".equals(status) || "Active".equals(status);
    }

    @Override
    public String toString() {
        return number + "  [" + status + "]";
    }
}
