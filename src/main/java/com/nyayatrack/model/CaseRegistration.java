package com.nyayatrack.model;

import java.time.LocalDate;

/**
 * Everything typed into the "Register case" form.
 * Lawyers are optional, so they may be null.
 */
public record CaseRegistration(String caseNumber, String caseType, LocalDate filingDate,
                               Court court, Judge judge,
                               Litigant petitioner, Litigant respondent,
                               Lawyer petitionerLawyer, Lawyer respondentLawyer) {
}
