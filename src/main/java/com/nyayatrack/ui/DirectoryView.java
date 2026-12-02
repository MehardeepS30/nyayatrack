package com.nyayatrack.ui;

import com.nyayatrack.dao.ReportDao;
import com.nyayatrack.model.QueryResult;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Directory page (opened from the Case register): read-only lists of courts, judges, lawyers and litigants. */
public class DirectoryView implements View {

    private static final Map<String, String> LISTS = new LinkedHashMap<>();

    static {
        LISTS.put("Courts", "SELECT court_id, court_name, court_type, city, state FROM courts ORDER BY court_id");
        LISTS.put("Judges", """
                SELECT j.judge_id, j.judge_name, ct.court_name, j.appointment_date, j.status,
                       (SELECT COUNT(*) FROM cases c
                         WHERE c.judge_id = j.judge_id AND c.case_status IN ('Pending','Active')) AS open_cases
                FROM judges j JOIN courts ct ON j.court_id = ct.court_id
                ORDER BY j.judge_id""");
        LISTS.put("Lawyers", "SELECT lawyer_id, lawyer_name, bar_id, specialization FROM lawyers ORDER BY lawyer_id");
        LISTS.put("Litigants", "SELECT litigant_id, name, contact_no, litigant_type FROM litigants ORDER BY litigant_id");
    }

    private final ReportDao reportDao;
    private final ToggleGroup lists = new ToggleGroup();
    private final TableView<List<String>> table = new TableView<>();
    private final Label countLabel = Ui.text("", "subtle");
    private final VBox root = new VBox(24);

    public DirectoryView(ReportDao reportDao, Navigator nav) {
        this.reportDao = reportDao;

        HBox segments = new HBox(8);
        for (String name : LISTS.keySet()) {
            ToggleButton button = new ToggleButton(name);
            button.getStyleClass().add("segment");
            button.setUserData(name);
            button.setToggleGroup(lists);
            segments.getChildren().add(button);
        }
        ((ToggleButton) segments.getChildren().get(0)).setSelected(true);
        lists.selectedToggleProperty().addListener((o, oldToggle, newToggle) -> {
            if (newToggle == null) {
                oldToggle.setSelected(true); // one list is always selected
            } else {
                refresh();
            }
        });

        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        table.setPlaceholder(Ui.text("Nothing recorded yet.", "subtle"));
        Ui.autoHeight(table);

        Hyperlink back = Ui.link("Case register", () -> nav.show("Cases"));
        back.setGraphic(Icons.icon("chevronLeft", 14));

        root.getStyleClass().add("page");
        root.getChildren().addAll(
                back,
                new VBox(14, Ui.pageTitle("Court and people directory"), Ui.rule()),
                segments,
                Ui.card(countLabel, table));
    }

    @Override
    public Node getView() {
        return root;
    }

    @Override
    public void refresh() {
        String name = (String) lists.getSelectedToggle().getUserData();
        try {
            QueryResult result = reportDao.runQuery(LISTS.get(name));
            Ui.fillTable(table, result);
            countLabel.setText(result.rows().size() + " " + name.toLowerCase());
        } catch (SQLException e) {
            Ui.error(e);
        }
    }
}
