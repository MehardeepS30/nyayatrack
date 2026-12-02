package com.nyayatrack.ui;

/**
 * What a screen can ask the main window to do. App implements it, so screens can link to each other
 * (e.g. a case number on the dashboard opens that case's hearings) without knowing about each other.
 */
public interface Navigator {

    /** Switch to a page: "Dashboard", "Cases", "Hearings", "Analytics" or "Directory". */
    void show(String page);

    /** Open the Hearings page with this case selected. */
    void openCase(int caseId);

    /** Open the Cases page showing only cases of one type, e.g. "Civil". */
    void showCasesOfType(String type);

    /** Open the "Register a new case" form on top of the current page. */
    void registerCase();
}
