package edu.self.w2k.gui;

import java.io.IOException;

import ch.qos.logback.classic.LoggerContext;
import edu.self.w2k.logging.LogFile;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import org.slf4j.LoggerFactory;

public class App extends Application {

    static final String MAIN_FXML = "/edu/self/w2k/gui/main.fxml";
    static final String STYLESHEET = "/edu/self/w2k/gui/app.css";
    static final String ICON = "/edu/self/w2k/gui/icon.png";

    private static final double DEFAULT_WIDTH = 680;

    private static final double MIN_WIDTH = 560;

    private UiLogAppender uiAppender;

    @Override
    public void start(Stage stage) throws IOException {
        uiAppender = installLogAppenders();
        showMainWindow(stage, uiAppender);

        // Logged after the appenders are installed, so both the console pane and the log file always
        // open with the environment details a bug report needs.
        LogFile.logStartup();
    }

    static MainController showMainWindow(Stage stage, UiLogAppender appender) throws IOException {
        FXMLLoader loader = new FXMLLoader(App.class.getResource(MAIN_FXML));
        loader.setControllerFactory(_ -> new MainController(appender));
        Scene scene = new Scene(loader.load());
        scene.getStylesheets().add(App.class.getResource(STYLESHEET).toExternalForm());
        MainController controller = loader.getController();
        SystemTheme.install(scene, controller.themeChoice());

        controller.attachTo(stage);
        stage.setScene(scene);
        stage.setWidth(DEFAULT_WIDTH);
        stage.setMinWidth(MIN_WIDTH);
        loadIcon().ifPresent(stage.getIcons()::add);
        stage.show();
        stage.setMinHeight(stage.getHeight());
        return controller;
    }

    @Override
    public void stop() {
        if (uiAppender != null) {
            uiAppender.stop();
        }
    }

    /**
     * Attaches the GUI appenders programmatically rather than declaring them in {@code logback.xml},
     * so the CLI's configuration is untouched and its console output stays exactly as it was.
     */
    private static UiLogAppender installLogAppenders() {
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        ch.qos.logback.classic.Logger root = context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);

        UiLogAppender appender = new UiLogAppender();
        appender.setContext(context);
        appender.start();
        root.addAppender(appender);

        LogFile.install(context);
        return appender;
    }

    private static java.util.Optional<Image> loadIcon() {
        var stream = App.class.getResourceAsStream(ICON);
        return stream == null ? java.util.Optional.empty() : java.util.Optional.of(new Image(stream));
    }
}
