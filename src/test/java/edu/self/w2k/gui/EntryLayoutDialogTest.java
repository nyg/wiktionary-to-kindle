package edu.self.w2k.gui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import edu.self.w2k.config.EntryLayout;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.text.Text;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EntryLayoutDialogTest {

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        boolean ready;
        try {
            CountDownLatch started = new CountDownLatch(1);
            Platform.startup(started::countDown);
            ready = started.await(30, TimeUnit.SECONDS);
        }
        catch (IllegalStateException _) {
            ready = true;
        }
        catch (UnsupportedOperationException | Error _) {
            ready = false;
        }
        assumeTrue(ready, "No JavaFX toolkit available");
        Platform.setImplicitExit(false);
    }

    @Test
    void should_move_a_row_when_it_is_dragged_over_another() throws Exception {
        // Given
        CompletableFuture<EntryLayout> result = new CompletableFuture<>();
        CompletableFuture<List<String>> preview = new CompletableFuture<>();

        // When
        onFxThread(result, () -> {
            EntryLayoutDialog unit = shown("definitions,etymology,synonyms");
            Node pressed = row(unit, 2);
            Event.fireEvent(pressed, mouse(pressed, pressed, MouseEvent.MOUSE_PRESSED));
            Event.fireEvent(pressed, mouse(pressed, row(unit, 1), MouseEvent.MOUSE_DRAGGED));
            unit.getDialogPane().layout();
            Event.fireEvent(pressed, mouse(pressed, row(unit, 0), MouseEvent.MOUSE_DRAGGED));
            Event.fireEvent(pressed, mouse(pressed, row(unit, 0), MouseEvent.MOUSE_RELEASED));
            preview.complete(previewLines(unit));
            return closedWithOk(unit);
        });

        // Then
        assertThat(result.get(30, TimeUnit.SECONDS)).isEqualTo(EntryLayout.parse("synonyms,definitions,etymology"));
        assertThat(preview.get(30, TimeUnit.SECONDS)).as("the preview follows the rows")
                .startsWith("lantern", "≈ lamp, light", "1.");
    }

    @Test
    void should_arrange_the_entry_from_the_keyboard_and_the_buttons() throws Exception {
        // Given
        CompletableFuture<EntryLayout> result = new CompletableFuture<>();

        // When
        onFxThread(result, () -> {
            EntryLayoutDialog unit = shown("definitions,etymology,synonyms");
            ListView<?> list = list(unit);
            list.getSelectionModel().select(1);
            Event.fireEvent(list, new KeyEvent(KeyEvent.KEY_PRESSED, " ", "", KeyCode.SPACE, false, false, false, false));
            list.getSelectionModel().select(2);
            button(unit, "↑").fire();
            button(unit, "↑").fire();
            button(unit, "Add Blank Line").fire();
            return closedWithOk(unit);
        });

        // Then
        assertThat(result.get(30, TimeUnit.SECONDS)).isEqualTo(EntryLayout.parse("synonyms,-,definitions"));
    }

    @Test
    void should_only_offer_to_remove_blank_lines() throws Exception {
        // Given
        CompletableFuture<List<Boolean>> disabled = new CompletableFuture<>();

        // When
        onFxThread(disabled, () -> {
            EntryLayoutDialog unit = shown("definitions,-,etymology");
            List<Boolean> states = new ArrayList<>();
            states.add(button(unit, "Remove").isDisabled());
            for (int row = 0; row < 3; row++) {
                list(unit).getSelectionModel().select(row);
                states.add(button(unit, "Remove").isDisabled());
            }
            closedWithOk(unit);
            return states;
        });

        // Then
        assertThat(disabled.get(30, TimeUnit.SECONDS)).as("nothing selected, definitions, the blank line, etymology")
                .containsExactly(true, true, false, true);
    }

    @Test
    void should_stay_open_on_the_full_layout_when_reset() throws Exception {
        // Given
        CompletableFuture<Boolean> open = new CompletableFuture<>();
        CompletableFuture<EntryLayout> result = new CompletableFuture<>();

        // When
        onFxThread(result, () -> {
            EntryLayoutDialog unit = shown("definitions");
            ((Button) unit.getDialogPane().lookupButton(EntryLayoutDialog.RESET)).fire();
            open.complete(unit.isShowing());
            return closedWithOk(unit);
        });

        // Then
        assertThat(result.get(30, TimeUnit.SECONDS)).isEqualTo(EntryLayout.FULL);
        assertThat(open.get(30, TimeUnit.SECONDS)).isTrue();
    }

    @Test
    void should_preview_every_part_of_the_sample_when_the_layout_is_full() throws Exception {
        // Given
        CompletableFuture<List<String>> preview = new CompletableFuture<>();

        // When
        onFxThread(preview, () -> {
            EntryLayoutDialog unit = shown("full");
            List<String> lines = previewLines(unit);
            closedWithOk(unit);
            return lines;
        });

        // Then
        assertThat(preview.get(30, TimeUnit.SECONDS)).containsExactly(
                "lantern", "noun /ˈlæn.tən/",
                "1.", "A portable light in a protective case.", "•", "She hung the lantern by the door.",
                "2.", "(architecture) A structure on a roof that lets in light.",
                "\u00a0", "[From Middle English lanterne, from Old French lanterne.]",
                "\u00a0", "≈ lamp, light",
                "\u00a0", "Forms:", "•", "pl.: lanterns");
    }

    private static <T> void onFxThread(CompletableFuture<T> result, Callable<T> action) {
        Platform.runLater(() -> {
            try {
                result.complete(action.call());
            }
            catch (Throwable t) {
                result.completeExceptionally(t);
            }
        });
    }

    private static EntryLayoutDialog shown(String layout) {
        EntryLayoutDialog dialog = new EntryLayoutDialog(EntryLayout.parse(layout), DesktopPlatform.MACOS);
        dialog.show();
        dialog.getDialogPane().applyCss();
        dialog.getDialogPane().layout();
        return dialog;
    }

    private static EntryLayout closedWithOk(EntryLayoutDialog dialog) {
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.OK)).fire();
        return dialog.getResult();
    }

    private static ListView<?> list(EntryLayoutDialog dialog) {
        return (ListView<?>) dialog.getDialogPane().lookup(".entry-parts");
    }

    private static Node row(EntryLayoutDialog dialog, int index) {
        return list(dialog).lookupAll(".list-cell").stream()
                           .filter(node -> node instanceof ListCell<?> cell && cell.getIndex() == index)
                           .findFirst()
                           .orElseThrow();
    }

    private static Button button(EntryLayoutDialog dialog, String text) {
        DialogPane pane = dialog.getDialogPane();
        return pane.lookupAll(".entry-layout-buttons .button").stream()
                   .map(Button.class::cast)
                   .filter(button -> button.getText().equals(text))
                   .findFirst()
                   .orElseThrow();
    }

    /** The text of each line in the preview, top to bottom. */
    private static List<String> previewLines(EntryLayoutDialog dialog) {
        return dialog.getDialogPane().lookupAll(".entry-text").stream()
                     .collect(Collectors.groupingBy(Node::getParent, LinkedHashMap::new,
                                                    Collectors.mapping(node -> ((Text) node).getText(),
                                                                       Collectors.joining())))
                     .values().stream().toList();
    }

    /** A drag is delivered to the node it started on; only the pick result tells what is under the pointer. */
    private static MouseEvent mouse(Node target, Node under, EventType<MouseEvent> type) {
        return new MouseEvent(null, target, type, 1, 1, 1, 1, MouseButton.PRIMARY, 1,
                              false, false, false, false, true, false, false, true, false, false,
                              new PickResult(under, 1, 1));
    }
}
