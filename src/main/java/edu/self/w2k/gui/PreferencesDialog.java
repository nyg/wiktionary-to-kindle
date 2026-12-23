package edu.self.w2k.gui;

import java.io.File;
import java.nio.file.Path;
import java.util.Optional;

import edu.self.w2k.config.AppTheme;
import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.config.Preferences;
import edu.self.w2k.kindling.KindlingRelease;
import edu.self.w2k.write.IntermediateFiles;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;

/**
 * Modal preferences editor, returning the edited {@link Preferences} on OK.
 * <p>
 * Built in code rather than FXML: it is a short form, and a second FXML file plus controller would
 * add wiring to get wrong without making the form any clearer.
 * <p>
 * Max heap is shown read-only. It cannot be a setting — the heap is fixed when the JVM starts, so a
 * value changed here could not take effect, and rewriting jpackage's {@code .cfg} to persist one
 * would invalidate the macOS ad-hoc signature. The bundle ships {@code -XX:MaxRAMPercentage=75}
 * instead, which scales with the machine.
 */
public class PreferencesDialog extends Dialog<Preferences> {

    /** Below this, the largest editions are at real risk of exhausting the heap. */
    static final long LOW_HEAP_THRESHOLD_MB = 4096;

    private static final long BYTES_PER_MB = 1024L * 1024L;

    private final TextField dumpsDir = new TextField();
    private final TextField dictionariesDir = new TextField();
    private final TextField kindlingCliPath = new TextField();
    private final TextField kindlingVersion = new TextField();
    private final ComboBox<AppTheme> theme =
            new ComboBox<>(FXCollections.observableArrayList(AppTheme.values()));
    private final CheckBox deleteIntermediateFiles =
            new CheckBox("Delete intermediate files after the dictionary is built");
    private final EntryLayout entryLayout;

    public PreferencesDialog(Preferences current) {
        setTitle("Settings");
        setHeaderText("Where files are kept, which kindling-cli to use, and how the window looks");
        getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dumpsDir.setText(current.dumpsDir().toString());
        dictionariesDir.setText(current.dictionariesDir().toString());
        kindlingCliPath.setText(current.kindlingCliPath().map(Path::toString).orElse(""));
        kindlingCliPath.setPromptText("Leave empty to use PATH, cache, or download");
        kindlingVersion.setText(current.kindlingVersion().orElse(""));
        kindlingVersion.setPromptText(KindlingRelease.load().version() + " (pinned default)");
        theme.setValue(current.theme());
        theme.setMaxWidth(Double.MAX_VALUE);
        deleteIntermediateFiles.setSelected(current.deleteIntermediateFiles());
        entryLayout = current.entryLayout();

        getDialogPane().setContent(buildForm());
        setResultConverter(button -> button == ButtonType.OK ? toPreferences() : null);
    }

    private GridPane buildForm() {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));

        grid.addRow(0, label("Dumps folder"), withDirectoryChooser(dumpsDir, "Choose dumps folder"));
        grid.addRow(1, label("Dictionaries folder"),
                    withDirectoryChooser(dictionariesDir, "Choose dictionaries folder"));
        grid.addRow(2, label("kindling-cli binary"), withFileChooser(kindlingCliPath));
        grid.addRow(3, label("kindling version"), kindlingVersion);
        grid.addRow(4, label("Theme"), theme);
        grid.add(themeHint(), 1, 5);
        grid.add(deleteIntermediateFiles, 1, 6);
        grid.add(intermediateFilesHint(), 1, 7);
        grid.add(memoryLabel(), 1, 8);

        GridPane.setHgrow(dumpsDir, Priority.ALWAYS);
        return grid;
    }

    private HBox withDirectoryChooser(TextField field, String chooserTitle) {
        Button browse = new Button("Browse…");
        browse.setOnAction(_ -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle(chooserTitle);
            initialDirectory(field.getText()).ifPresent(chooser::setInitialDirectory);
            File chosen = chooser.showDialog(getOwner());
            if (chosen != null) {
                field.setText(chosen.getAbsolutePath());
            }
        });
        return row(field, browse);
    }

    private HBox withFileChooser(TextField field) {
        Button browse = new Button("Browse…");
        browse.setOnAction(_ -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Choose kindling-cli binary");
            File chosen = chooser.showOpenDialog(getOwner());
            if (chosen != null) {
                field.setText(chosen.getAbsolutePath());
            }
        });
        return row(field, browse);
    }

    /** The fields give way when the dialog is narrower than the form, never the labels. */
    private static Label label(String text) {
        Label label = new Label(text);
        label.setMinWidth(Region.USE_PREF_SIZE);
        return label;
    }

    private static HBox row(TextField field, Button browse) {
        field.setPrefColumnCount(28);
        browse.setMinWidth(Region.USE_PREF_SIZE);
        HBox box = new HBox(6, field, browse);
        HBox.setHgrow(field, Priority.ALWAYS);
        return box;
    }

    private static Optional<File> initialDirectory(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        File dir = new File(text);
        return dir.isDirectory() ? Optional.of(dir) : Optional.empty();
    }

    private static Label themeHint() {
        Label label = new Label("The AtlantaFX themes follow the system light and dark setting. "
                                + "A theme applies as soon as you press OK.");
        label.setWrapText(true);
        label.getStyleClass().add("path-label");
        return label;
    }

    private static Label intermediateFilesHint() {
        Label label = new Label("The HTML, OPF, NCX and cover files a build feeds to kindling-cli are "
                                + "written to the dictionaries folder's \"%s\" sub-folder."
                                        .formatted(IntermediateFiles.DIR_NAME));
        label.setWrapText(true);
        label.getStyleClass().add("path-label");
        return label;
    }

    private static Label memoryLabel() {
        long maxHeapMb = Runtime.getRuntime().maxMemory() / BYTES_PER_MB;
        Label label = new Label(memoryText(maxHeapMb));
        label.setWrapText(true);
        if (maxHeapMb < LOW_HEAP_THRESHOLD_MB) {
            label.getStyleClass().add("warning-label");
        }
        return label;
    }

    static String memoryText(long maxHeapMb) {
        String base = "Max heap: %d MB (set at startup, not adjustable here)".formatted(maxHeapMb);
        if (maxHeapMb < LOW_HEAP_THRESHOLD_MB) {
            return base + " — the largest editions, such as English, may run out of memory.";
        }
        return base;
    }

    private Preferences toPreferences() {
        return new Preferences(Path.of(dumpsDir.getText().strip()),
                               Path.of(dictionariesDir.getText().strip()),
                               optionalPath(kindlingCliPath.getText()),
                               optionalText(kindlingVersion.getText()),
                               theme.getValue(),
                               deleteIntermediateFiles.isSelected(),
                               entryLayout);
    }

    private static Optional<String> optionalText(String text) {
        return Optional.ofNullable(text).map(String::strip).filter(s -> !s.isEmpty());
    }

    private static Optional<Path> optionalPath(String text) {
        return optionalText(text).map(Path::of);
    }
}
