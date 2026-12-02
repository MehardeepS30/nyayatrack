package com.nyayatrack.ui;

import com.nyayatrack.testsupport.Fx;
import javafx.collections.FXCollections;
import javafx.scene.control.TableView;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiTest {

    // breaks if the thin-space separator is dropped or letters are not upper-cased (eyebrow captions)
    @Test
    void spacedPutsThinSpacesBetweenCapitalLettersAndWidensTheGapBetweenWords() {
        assertEquals("C A S E    T Y P E", Ui.spaced("Case type"));
    }

    // breaks if the singular check is off ("0 case", "1 cases") or thousands separators disappear
    @Test
    void pluralUsesSingularOnlyForOneAndGroupsThousands() {
        assertEquals("1 case", Ui.plural(1, "case"));
        assertEquals("0 cases", Ui.plural(0, "case"));
        assertEquals("1,867 days", Ui.plural(1867, "day"));
    }

    // breaks if an empty value (a NULL column from Oracle) or junk text crashes the charts
    @Test
    void parseNumberReadsQueryTextAndTreatsEmptyOrJunkAsZero() {
        assertEquals(221.0, Ui.parseNumber("221.0"));
        assertEquals(12.0, Ui.parseNumber(" 12 "));
        assertEquals(0.0, Ui.parseNumber(""));
        assertEquals(0.0, Ui.parseNumber("abc"));
    }

    // breaks if SQL column names reach the table headers unformatted
    @Test
    void prettifyTurnsSqlColumnNamesIntoReadableHeaders() {
        assertEquals("Total delay days", Ui.prettify("TOTAL_DELAY_DAYS"));
        assertEquals("Court id", Ui.prettify("court_id"));
    }

    // breaks if a status badge does not get the style class that gives it its colour
    @Test
    void pillGetsAColourClassNamedAfterItsText() {
        List<String> pending = Fx.call(() -> List.copyOf(Ui.pill("Pending").getStyleClass()));
        List<String> days = Fx.call(() -> List.copyOf(Ui.pill("120 days").getStyleClass()));
        assertTrue(pending.containsAll(List.of("pill", "pill-pending")), pending.toString());
        assertTrue(days.contains("pill-120-days"), days.toString());
    }

    // breaks if a table stops growing when rows are added, or when its whole list is replaced
    // (Directory and Analytics replace the list on every refresh)
    @Test
    void autoHeightGrowsTheTableWithItsRowsEvenAfterTheListIsReplaced() {
        double[] heights = Fx.call(() -> {
            TableView<String> table = new TableView<>(FXCollections.observableArrayList("a", "b", "c"));
            Ui.autoHeight(table);
            double three = table.getPrefHeight();
            table.getItems().add("d");
            double four = table.getPrefHeight();
            table.setItems(FXCollections.observableArrayList("1", "2", "3", "4", "5", "6", "7"));
            double seven = table.getPrefHeight();
            table.getItems().add("8");
            double eight = table.getPrefHeight();
            return new double[] {three, four, seven, eight};
        });
        assertTrue(heights[1] > heights[0], "adding a row should grow the table");
        assertTrue(heights[2] > heights[1], "a longer replacement list should grow the table");
        assertTrue(heights[3] > heights[2], "rows added to the replacement list should grow the table");
    }
}
