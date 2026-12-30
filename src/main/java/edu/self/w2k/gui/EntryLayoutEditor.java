package edu.self.w2k.gui;

import java.util.List;

import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.config.EntryLayoutRow;
import edu.self.w2k.config.EntryPart;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * The rows behind {@link EntryLayoutDialog}, and the layout they make up. Depends on
 * {@code javafx.base} only, like {@link MainViewModel}, to be testable without a toolkit.
 */
final class EntryLayoutEditor {

    private final ObservableList<EntryLayoutRow> rows = FXCollections.observableArrayList();
    private final BooleanProperty examples = new SimpleBooleanProperty();
    private final ReadOnlyObjectWrapper<EntryLayout> layout = new ReadOnlyObjectWrapper<>();

    EntryLayoutEditor(EntryLayout initial) {
        load(initial);
        examples.addListener((_, _, _) -> update());
    }

    ObservableList<EntryLayoutRow> rows() {
        return rows;
    }

    BooleanProperty examplesProperty() {
        return examples;
    }

    ReadOnlyObjectProperty<EntryLayout> layoutProperty() {
        return layout.getReadOnlyProperty();
    }

    void load(EntryLayout source) {
        rows.setAll(EntryLayoutRow.of(source));
        examples.set(source.examples());
        update();
    }

    void move(int from, int to) {
        rows.add(to, rows.remove(from));
        update();
    }

    void show(int index, boolean shown) {
        rows.set(index, new EntryLayoutRow(rows.get(index).part(), shown));
        update();
    }

    /** @return the index of the new row, right below {@code index} */
    int addBlankLineBelow(int index) {
        rows.add(index + 1, new EntryLayoutRow(EntryPart.BLANK_LINE, true));
        update();
        return index + 1;
    }

    void removeBlankLine(int index) {
        rows.remove(index);
        update();
    }

    private void update() {
        List<EntryPart> shown = rows.stream().filter(EntryLayoutRow::shown).map(EntryLayoutRow::part).toList();
        layout.set(new EntryLayout(shown, examples.get()));
    }
}
