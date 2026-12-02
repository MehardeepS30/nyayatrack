package com.nyayatrack.model;

import java.time.LocalDate;

/** One row of the HEARINGS table. nextHearingDate may be null. */
public record Hearing(int id, int caseId, LocalDate hearingDate,
                      LocalDate nextHearingDate, String status) {
}
