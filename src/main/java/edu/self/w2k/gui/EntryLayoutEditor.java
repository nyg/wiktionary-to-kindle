package edu.self.w2k.gui;

import java.util.Arrays;
import java.util.List;

import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.config.EntryPart;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * The rows behind {@link EntryLayoutDialog}. Unlike an {@link EntryLayout} they also hold the parts
 * left out, so that switching one off and on again brings it back where it was. Depends on
 * {@code javafx.base} only, like {@link MainViewModel}, to be testable without a toolkit.
 */
final class EntryLayoutEditor {

    record Row(EntryPart part, boolean shown) {

        boolean isBlankLine() {
            return part == EntryPart.BLANK_LINE;
        }

        /** Definitions cannot be left out, and a blank line is removed instead. */
        boolean isOptional() {
            return part != EntryPart.DEFINITIONS && !isBlankLine();
        }
    }

    private final ObservableList<Row> rows = FXCollections.observableArrayList();
    private final BooleanProperty examples = new SimpleBooleanProperty();
    private final ReadOnlyObjectWrapper<EntryLayout> layout = new ReadOnlyObjectWrapper<>();

    EntryLayoutEditor(EntryLayout initial) {
        load(initial);
        examples.addListener((_, _, _) -> update());
    }

    ObservableList<Row> rows() {
        return rows;
    }

    BooleanProperty examplesProperty() {
        return examples;
    }

    ReadOnlyObjectProperty<EntryLayout> layoutProperty() {
        return layout.getReadOnlyProperty();
    }

    void load(EntryLayout source) {
        rows.setAll(source.parts().stream().map(part -> new Row(part, true)).toList());
        Arrays.stream(EntryPart.values())
              .filter(part -> part != EntryPart.BLANK_LINE && !source.parts().contains(part))
              .forEach(part -> rows.add(new Row(part, false)));
        examples.set(source.examples());
        update();
    }

    void move(int from, int to) {
        rows.add(to, rows.remove(from));
        update();
    }

    void show(int index, boolean shown) {
        rows.set(index, new Row(rows.get(index).part(), shown));
        update();
    }

    /** @return the index of the new row, right below {@code index} */
    int addBlankLineBelow(int index) {
        rows.add(index + 1, new Row(EntryPart.BLANK_LINE, true));
        update();
        return index + 1;
    }

    void removeBlankLine(int index) {
        rows.remove(index);
        update();
    }

    private void update() {
        List<EntryPart> shown = rows.stream().filter(Row::shown).map(Row::part).toList();
        layout.set(new EntryLayout(shown, examples.get()));
    }
}
