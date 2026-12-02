package com.nyayatrack.service;

import com.nyayatrack.dao.CaseDao;
import com.nyayatrack.exception.InvalidCaseException;
import com.nyayatrack.model.CaseRegistration;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Checks the "Register case" form BEFORE anything is sent to the database,
 * then asks CaseDao to save it.
 */
public class CaseService {

    public static final List<String> CASE_TYPES = List.of("Civil", "Criminal", "Family", "Constitutional");

    private final CaseDao caseDao;

    public CaseService(CaseDao caseDao) {
        this.caseDao = caseDao;
    }

    /** Validates the form, upper-cases the case number and saves it. Returns the new case_id. */
    public int register(CaseRegistration r) throws InvalidCaseException, SQLException {
        String number = r.caseNumber() == null ? "" : r.caseNumber().trim().toUpperCase();
        if (!number.matches("[A-Z0-9/.\\-]{1,30}")) {
            throw new InvalidCaseException(
                    "Enter a case number of up to 30 letters, digits, slashes, dots or hyphens.");
        }
        if (!CASE_TYPES.contains(r.caseType())) {
            throw new InvalidCaseException("Choose a case type.");
        }
        if (r.filingDate() == null || r.filingDate().isAfter(LocalDate.now())) {
            throw new InvalidCaseException("Enter a valid filing date on or before today.");
        }
        if (r.court() == null || r.judge() == null) {
            throw new InvalidCaseException("Choose a court and a judge.");
        }
        if (r.petitioner() == null || r.respondent() == null) {
            throw new InvalidCaseException("Choose a petitioner and a respondent.");
        }
        if (r.petitioner().getId() == r.respondent().getId()) {
            throw new InvalidCaseException("Select a different litigant for each side.");
        }
        if (r.petitionerLawyer() != null && r.respondentLawyer() != null
                && r.petitionerLawyer().getId() == r.respondentLawyer().getId()) {
            throw new InvalidCaseException("Select a different lawyer for each side.");
        }

        CaseRegistration cleaned = new CaseRegistration(number, r.caseType(), r.filingDate(),
                r.court(), r.judge(), r.petitioner(), r.respondent(),
                r.petitionerLawyer(), r.respondentLawyer());
        return caseDao.registerCase(cleaned);
    }
}
