package edu.self.w2k.gui;

import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.config.EntryLayoutRow;
import edu.self.w2k.config.EntryPart;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Arranges the parts of an entry beside a live preview, returning the {@link EntryLayout} on OK. */
final class EntryLayoutDialog extends Dialog<EntryLayout> {

    static final ButtonType RESET = new ButtonType("Reset", ButtonData.LEFT);

    private static final int NO_ROW = -1;

    private final EntryLayoutEditor editor;
    private final ListView<EntryLayoutRow> list = new ListView<>();
    private final EntryPreview preview = new EntryPreview();
    private int draggedRow = NO_ROW;

    EntryLayoutDialog(EntryLayout current, DesktopPlatform platform) {
        editor = new EntryLayoutEditor(current);
        setTitle(platform == DesktopPlatform.WINDOWS ? "Entry layout" : "Entry Layout");
        setHeaderText("Drag the parts of an entry into the order you want, and untick those you do not need");
        getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL, RESET);
        // A dialog closes on any of its buttons unless the event is consumed first.
        getDialogPane().lookupButton(RESET).addEventFilter(ActionEvent.ACTION, event -> {
            editor.load(EntryLayout.FULL);
            event.consume();
        });

        setUpList();
        editor.layoutProperty().subscribe(preview::show);

        ScrollPane page = new ScrollPane(preview);
        page.setFitToWidth(true);
        page.getStyleClass().add("entry-page");
        VBox.setVgrow(page, Priority.ALWAYS);
        VBox.setVgrow(list, Priority.ALWAYS);
        HBox content = new HBox(new VBox(list, listButtons(platform)), new VBox(page));
        content.getChildren().forEach(column -> column.getStyleClass().add("entry-layout-column"));
        content.getStyleClass().add("entry-layout");
        getDialogPane().setContent(content);
        setResizable(true);
        setResultConverter(button -> button == ButtonType.OK ? editor.layoutProperty().get() : null);
    }

    private void setUpList() {
        list.setItems(editor.rows());
        list.setCellFactory(_ -> new RowCell());
        list.getStyleClass().add("entry-parts");
        list.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> draggedRow = rowUnder(event));
        list.addEventHandler(MouseEvent.MOUSE_RELEASED, _ -> draggedRow = NO_ROW);
        list.addEventHandler(MouseEvent.MOUSE_DRAGGED, event -> {
            int target = rowUnder(event);
            if (draggedRow != NO_ROW && target != NO_ROW && target != draggedRow) {
                move(draggedRow, target);
                draggedRow = target;
            }
        });
        list.addEventHandler(KeyEvent.KEY_PRESSED, event -> {
            EntryLayoutRow selected = list.getSelectionModel().getSelectedItem();
            if (event.getCode() == KeyCode.SPACE && selected != null && selected.isOptional()) {
                editor.show(list.getSelectionModel().getSelectedIndex(), !selected.shown());
                event.consume();
            }
        });
    }

    private HBox listButtons(DesktopPlatform platform) {
        ReadOnlyIntegerProperty selected = list.getSelectionModel().selectedIndexProperty();
        Button up = button("↑", "Move up", () -> move(selected.get(), selected.get() - 1));
        up.disableProperty().bind(selected.lessThan(1));
        Button down = button("↓", "Move down", () -> move(selected.get(), selected.get() + 1));
        down.disableProperty().bind(selected.lessThan(0)
                                            .or(selected.greaterThanOrEqualTo(Bindings.size(editor.rows()).subtract(1))));
        String addLabel = platform == DesktopPlatform.WINDOWS ? "Add blank line" : "Add Blank Line";
        Button add = button(addLabel, null, () -> select(editor.addBlankLineBelow(
                selected.get() == NO_ROW ? editor.rows().size() - 1 : selected.get())));
        Button remove = button("Remove", null, () -> editor.removeBlankLine(selected.get()));
        remove.disableProperty().bind(list.getSelectionModel().selectedItemProperty()
                                          .map(row -> !row.isBlankLine())
                                          .orElse(true));

        HBox buttons = new HBox(up, down, add, remove);
        buttons.getStyleClass().add("entry-layout-buttons");
        return buttons;
    }

    private static Button button(String text, String accessibleText, Runnable action) {
        Button button = new Button(text);
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setAccessibleText(accessibleText);
        button.setOnAction(_ -> action.run());
        return button;
    }

    private void move(int from, int to) {
        editor.move(from, to);
        select(to);
    }

    private void select(int index) {
        list.getSelectionModel().clearAndSelect(index);
    }

    /** A drag keeps the node it started on as its target, so the row has to come from the pick result. */
    private static int rowUnder(MouseEvent event) {
        Node node = event.getPickResult().getIntersectedNode();
        while (node != null && !(node instanceof RowCell)) {
            node = node.getParent();
        }
        return node instanceof RowCell cell && !cell.isEmpty() ? cell.getIndex() : NO_ROW;
    }

    private final class RowCell extends ListCell<EntryLayoutRow> {

        private final CheckBox shown = new CheckBox();
        private final Label name = new Label();
        private final CheckBox examples = new CheckBox("with examples");
        private final Region space = new Region();
        private final Region grip = new Region();
        private final HBox content = new HBox(shown, name, space, examples, grip);

        private RowCell() {
            shown.setOnAction(_ -> editor.show(getIndex(), shown.isSelected()));
            examples.selectedProperty().bindBidirectional(editor.examplesProperty());
            examples.managedProperty().bind(examples.visibleProperty());
            HBox.setHgrow(space, Priority.ALWAYS);
            grip.getStyleClass().add("grip");
            content.setAlignment(Pos.CENTER_LEFT);
            content.getStyleClass().add("entry-part");
            // Without a preferred width of its own the cell takes the list's, and never scrolls sideways.
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(EntryLayoutRow row, boolean empty) {
            super.updateItem(row, empty);
            setText(null);
            if (empty || row == null) {
                setGraphic(null);
                return;
            }
            shown.setVisible(!row.isBlankLine());
            shown.setDisable(!row.isOptional());
            shown.setSelected(row.shown());
            shown.setAccessibleText(row.part().label());
            name.setText(row.part().label());
            name.setOpacity(row.shown() && !row.isBlankLine() ? 1 : 0.5);
            examples.setVisible(row.part() == EntryPart.DEFINITIONS);
            setGraphic(content);
        }
    }
}
