package com.court.controller;

import com.court.model.Judge;
import com.court.service.AllocationRules;
import com.court.service.AllocationService;
import com.court.ui.Notifier;
import com.court.util.AlertUtil;
import com.court.util.BackgroundTask;
import com.court.util.UiFactory;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Registrar's "Allot courtrooms" screen (allocation.fxml).
 */
public class AllocationController {

    /** A dropdown choice: a judge, or "No judge" when {@code judge} is null. */
    private record Choice(Judge judge) {
        Integer judgeId() {
            return judge == null ? null : judge.getId();
        }
    }

    private static final Choice NO_JUDGE = new Choice(null);

    /** One courtroom row: what it had when loaded, and the dropdown to change it. */
    private record Row(AllocationService.RoomRow data, ComboBox<Choice> box, HBox node) {
        boolean changed() {
            Integer before = data.current() == null ? null : data.current().getId();
            return !Objects.equals(before, box.getValue().judgeId());
        }
    }

    @FXML private Button saveButton;
    @FXML private Label changesChip;
    @FXML private VBox roomRows;
    @FXML private VBox availableBox;

    private final AllocationService allocationService = new AllocationService();
    private final List<Row> rows = new ArrayList<>();
    private List<Judge> judges = List.of();
    /** Stops the listeners reacting to changes they make themselves. */
    private boolean updating = false;

    @FXML
    private void initialize() {
        load();
    }

    private void load() {
        BackgroundTask.run(allocationService::load, this::show);
    }

    private void show(AllocationService.Overview overview) {
        judges = overview.judges();
        rows.clear();
        roomRows.getChildren().clear();

        List<Choice> choices = new ArrayList<>();
        choices.add(NO_JUDGE);
        judges.stream().filter(Judge::isActive).forEach(j -> choices.add(new Choice(j)));

        for (AllocationService.RoomRow r : overview.rooms()) {
            ComboBox<Choice> box = new ComboBox<>();
            box.getItems().setAll(choices);
            // a judge who was deactivated but still sits here stays visible until moved
            if (r.current() != null && !r.current().isActive()) {
                box.getItems().add(new Choice(r.current()));
            }
            box.setConverter(new StringConverter<>() {
                @Override
                public String toString(Choice c) {
                    if (c == null || c.judge() == null) return "No judge";
                    return c.judge().getName();
                }

                @Override
                public Choice fromString(String s) {
                    return null;
                }
            });
            box.setValue(r.current() == null ? NO_JUDGE : new Choice(r.current()));
            box.setPrefWidth(250);

            Label title = new Label("Room " + r.room().getRoomNo() + " · " + r.room().getName()
                    + (r.room().isActive() ? "" : "  (closed)"));
            title.getStyleClass().add("row-title");
            Label work = new Label(r.activeCases() + " pending cases · " + r.upcomingHearings() + " upcoming hearings");
            work.getStyleClass().add("row-subtitle");
            Label now = new Label("Now: " + (r.current() == null ? "no judge" : r.current().getName()));
            now.getStyleClass().add("row-meta");
            VBox text = new VBox(2, title, work, now);
            HBox.setHgrow(text, Priority.ALWAYS);

            HBox node = new HBox(14, text, box);
            node.setAlignment(Pos.CENTER_LEFT);
            node.getStyleClass().add("list-row");

            Row row = new Row(r, box, node);
            rows.add(row);
            roomRows.getChildren().add(node);
            // Listener: a judge can be in one room only, so choosing them here frees their other room
            box.valueProperty().addListener((obs, old, chosen) -> onChoice(row, chosen));
        }
        refresh();
    }

    private void onChoice(Row changedRow, Choice chosen) {
        if (updating) return;
        updating = true;
        if (chosen != null && chosen.judge() != null) {
            for (Row other : rows) {
                if (other != changedRow && Objects.equals(other.box().getValue().judgeId(), chosen.judgeId())) {
                    other.box().setValue(NO_JUDGE);
                }
            }
        }
        updating = false;
        refresh();
    }

    /** Highlights changed rows, counts changes and lists judges who are left without a room. */
    private void refresh() {
        long changed = rows.stream().filter(Row::changed).count();
        for (Row r : rows) {
            r.node().getStyleClass().remove("row-changed");
            if (r.changed()) r.node().getStyleClass().add("row-changed");
        }
        changesChip.setText(changed == 0 ? "No changes" : changed + (changed == 1 ? " change" : " changes"));
        changesChip.getStyleClass().removeAll("chip-neutral", "chip-gold");
        changesChip.getStyleClass().add(changed == 0 ? "chip-neutral" : "chip-gold");
        saveButton.setDisable(changed == 0);

        Set<Integer> seated = new HashSet<>();
        rows.forEach(r -> {
            if (r.box().getValue().judgeId() != null) seated.add(r.box().getValue().judgeId());
        });
        availableBox.getChildren().clear();
        judges.stream().filter(Judge::isActive).filter(j -> !seated.contains(j.getId())).forEach(j ->
                availableBox.getChildren().add(UiFactory.listRow(UiFactory.avatar(j.getName(), null), j.getName(),
                        j.getDesignation(), null)));
        if (availableBox.getChildren().isEmpty()) {
            availableBox.getChildren().add(UiFactory.emptyState("fth-check-circle", "Every active judge has a courtroom."));
        }
    }

    @FXML
    private void handleReset() {
        load();
    }

    @FXML
    private void handleSave() {
        LinkedHashMap<Integer, Integer> chosen = new LinkedHashMap<>();
        Map<Integer, Integer> current = new HashMap<>();
        for (Row r : rows) {
            chosen.put(r.data().room().getId(), r.box().getValue().judgeId());
            current.put(r.data().room().getId(), r.data().current() == null ? null : r.data().current().getId());
        }
        List<String> preview = new ArrayList<>();
        for (AllocationRules.Change c : AllocationRules.plan(current, chosen)) {
            Row r = rows.stream().filter(x -> x.data().room().getId() == c.roomId()).findFirst().orElseThrow();
            preview.add("• Room " + r.data().room().getRoomNo() + ": "
                    + (c.toJudgeId() == null ? "no judge" : r.box().getValue().judge().getName()));
        }
        if (!AlertUtil.confirm("Save allocation", "Save these changes?\n\n" + String.join("\n", preview)
                + "\n\nPending cases and upcoming hearings move with each courtroom.")) {
            return;
        }
        BackgroundTask.run(() -> allocationService.apply(chosen), summary -> {
            Notifier.success("Courtroom allocation saved");
            AlertUtil.info("Allocation saved", String.join("\n", summary));
            load();
        }, error -> AlertUtil.warning("Couldn't save the allocation", error.getMessage()));
    }
}
