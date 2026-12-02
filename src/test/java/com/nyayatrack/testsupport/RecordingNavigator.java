package com.nyayatrack.testsupport;

import com.nyayatrack.ui.Navigator;

import java.util.ArrayList;
import java.util.List;

/** Stands in for the main window: remembers what a page asked it to do, e.g. "openCase 4". */
public class RecordingNavigator implements Navigator {

    public final List<String> calls = new ArrayList<>();

    @Override
    public void show(String page) {
        calls.add("show " + page);
    }

    @Override
    public void openCase(int caseId) {
        calls.add("openCase " + caseId);
    }

    @Override
    public void showCasesOfType(String type) {
        calls.add("showCasesOfType " + type);
    }

    @Override
    public void registerCase() {
        calls.add("registerCase");
    }
}
