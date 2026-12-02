package com.nyayatrack.model;

/** Output of PriorityService: a case, its score (0-100) and its level (High/Medium/Low). */
public record PriorityResult(CaseRecord caseRecord, int score, String level) {
}
