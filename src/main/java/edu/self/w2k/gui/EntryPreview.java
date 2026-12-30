package edu.self.w2k.gui;

import java.util.List;

import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.render.EntryBlock;
import edu.self.w2k.render.EntryBlock.Item;
import edu.self.w2k.render.EntryBlock.Line;
import edu.self.w2k.render.EntryBlock.Run;
import edu.self.w2k.render.SampleEntry;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

/** The {@link SampleEntry} as a Kindle shows it. */
final class EntryPreview extends VBox {

    EntryPreview() {
        getStyleClass().add("entry-preview");
    }

    void show(EntryLayout layout) {
        fill(this, SampleEntry.preview(layout));
    }

    private static void fill(VBox box, List<EntryBlock> blocks) {
        box.getChildren().setAll(blocks.stream().map(block -> switch (block) {
            case Line(List<Run> runs) -> line(runs);
            case Item(String marker, List<EntryBlock> content) -> listItem(marker, content);
        }).toList());
    }

    private static TextFlow line(List<Run> runs) {
        TextFlow line = new TextFlow();
        runs.forEach(run -> line.getChildren().add(text(run)));
        return line;
    }

    private static HBox listItem(String marker, List<EntryBlock> blocks) {
        VBox content = new VBox();
        HBox.setHgrow(content, Priority.ALWAYS);
        fill(content, blocks);
        HBox row = new HBox(text(new Run(marker, false, false)), content);
        row.getStyleClass().add("entry-list-item");
        return row;
    }

    private static Text text(Run run) {
        Text text = new Text(run.text());
        text.getStyleClass().add("entry-text");
        if (run.italic()) {
            text.getStyleClass().add("italic");
        }
        if (run.bold()) {
            text.getStyleClass().add("bold");
        }
        return text;
    }
}
