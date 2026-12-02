package com.nyayatrack.service;

import com.nyayatrack.model.CaseRecord;
import com.nyayatrack.model.PriorityResult;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Scores open cases out of 100 and ranks them with a PriorityQueue.
 *
 *   Filing age     : < 365 days = 10 | 365-1095 = 25 | > 1095 = 40
 *   Recorded delay : 0-100 days = 0  | 101-300  = 20 | > 300  = 35
 *   Adjournments   : 0 = 0           | 1-2      = 10 | 3+     = 25
 *
 *   Level: 70+ = High, 40-69 = Medium, below 40 = Low
 */
public class PriorityService {

    public int score(CaseRecord c, LocalDate today) {
        long ageDays = ChronoUnit.DAYS.between(c.filingDate(), today);

        int agePoints;
        if (ageDays < 365) {
            agePoints = 10;
        } else if (ageDays <= 1095) {
            agePoints = 25;
        } else {
            agePoints = 40;
        }

        int delayPoints;
        if (c.delayDays() <= 100) {
            delayPoints = 0;
        } else if (c.delayDays() <= 300) {
            delayPoints = 20;
        } else {
            delayPoints = 35;
        }

        int adjournPoints;
        if (c.adjournments() == 0) {
            adjournPoints = 0;
        } else if (c.adjournments() <= 2) {
            adjournPoints = 10;
        } else {
            adjournPoints = 25;
        }

        return agePoints + delayPoints + adjournPoints;
    }

    public String level(int score) {
        if (score >= 70) {
            return "High";
        }
        if (score >= 40) {
            return "Medium";
        }
        return "Low";
    }

    /**
     * Ranks only Pending/Active cases: highest score first,
     * then the older filing date, then case number (so the order is always the same).
     */
    public List<PriorityResult> rank(List<CaseRecord> cases, LocalDate today) {
        PriorityQueue<PriorityResult> queue = new PriorityQueue<>(
                Comparator.comparingInt(PriorityResult::score).reversed()
                        .thenComparing(r -> r.caseRecord().filingDate())
                        .thenComparing(r -> r.caseRecord().number()));

        for (CaseRecord c : cases) {
            if (c.isOpen()) {
                int s = score(c, today);
                queue.add(new PriorityResult(c, s, level(s)));
            }
        }

        List<PriorityResult> ranked = new ArrayList<>();
        while (!queue.isEmpty()) {
            ranked.add(queue.remove()); // remove() always returns the current highest priority
        }
        return ranked;
    }
}
