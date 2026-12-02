package com.nyayatrack.ui;

import javafx.scene.Node;

/** Every tab implements this: build the screen once, refresh its data when the tab is opened. */
public interface View {
    Node getView();

    void refresh();
}
