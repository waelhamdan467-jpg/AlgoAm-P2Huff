package application;


import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Font;
import javafx.stage.Stage;

public class MainWindow {
    private final Stage stage;

    private TextArea logArea, encodingTableArea, headerArea;
    private Label statusLabel;

    private CompressionHandler compressionHandler;
    private DecompressionHandler decompressionHandler;

    public MainWindow(Stage stage) {
        this.stage = stage;
        initialize();
    }

    private void initialize() {
        try {
            Font.loadFont(getClass().getResourceAsStream("Monocraft.ttf"), 16);
        } catch (Exception ignored) {
        }

        logArea = createArea(5, true);
        encodingTableArea = createArea(18, false);
        headerArea = createArea(14, false);

        compressionHandler = new CompressionHandler(this);
        decompressionHandler = new DecompressionHandler(this);

        Button btnCompress = createButton("Compress", "btn-primary", e -> compressionHandler.handleCompress(stage));
        Button btnDecompress = createButton("Decompress", "btn-success",
                e -> decompressionHandler.handleDecompress(stage));
        Button btnClear = createButton("Clear", "btn-secondary", e -> handleClear());

        BorderPane root = new BorderPane();
        root.setTop(new VBox(createMenuBar(btnCompress, btnDecompress, btnClear),
                createToolbar(btnCompress, btnDecompress, btnClear)));
        root.setCenter(createCenterSection());
        root.setRight(createRightPanel());
        root.getStyleClass().add("app-root");

        Scene scene = new Scene(root, 1100, 750);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());

        stage.setTitle("Huffman Compressor");
        stage.setScene(scene);
    }

    private TextArea createArea(int rows, boolean wrap) {
        TextArea ta = new TextArea();
        ta.setEditable(false);
        ta.setPrefRowCount(rows);
        ta.setWrapText(wrap);
        ta.getStyleClass().add("code-area");
        return ta;
    }

    private Button createButton(String text, String styleClass,
            javafx.event.EventHandler<javafx.event.ActionEvent> action) {
        Button btn = new Button(text);
        btn.getStyleClass().addAll("btn", styleClass);
        btn.setOnAction(action);
        return btn;
    }

    private MenuBar createMenuBar(Button btnComp, Button btnDecomp, Button btnClear) {
        Menu file = new Menu("File");
        MenuItem comp = new MenuItem("Compress");
        comp.setOnAction(e -> btnComp.fire());
        MenuItem decomp = new MenuItem("Decompress");
        decomp.setOnAction(e -> btnDecomp.fire());
        MenuItem exit = new MenuItem("Exit");
        exit.setOnAction(e -> stage.close());
        file.getItems().addAll(comp, decomp, new SeparatorMenuItem(), exit);

        Menu edit = new Menu("Edit");
        MenuItem clear = new MenuItem("Clear Log");
        clear.setOnAction(e -> btnClear.fire());
        edit.getItems().add(clear);

        return new MenuBar(file, edit);
    }

    private HBox createToolbar(Button... buttons) {
        statusLabel = new Label("");
        statusLabel.getStyleClass().add("status-label");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox toolbar = new HBox(10, buttons);
        toolbar.getChildren().addAll(spacer, statusLabel);
        toolbar.getStyleClass().add("toolbar");
        return toolbar;
    }

    private VBox createCenterSection() {
        Label title = new Label("Activity Log");
        title.getStyleClass().add("section-title");

        VBox box = new VBox(8, title, logArea);
        box.setPadding(new Insets(15));
        VBox.setVgrow(logArea, Priority.ALWAYS);
        return box;
    }

    private ScrollPane createRightPanel() {
        Label encodingTitle = new Label("Encoding Table");
        encodingTitle.getStyleClass().add("section-title");

        Label headerTitle = new Label("Header Info");
        headerTitle.getStyleClass().add("section-title");

        VBox box = new VBox(12,
                encodingTitle, encodingTableArea,
                headerTitle, headerArea);
        box.setPadding(new Insets(15));
        box.setPrefWidth(500); // Increased width

        VBox.setVgrow(encodingTableArea, Priority.ALWAYS);

        ScrollPane sp = new ScrollPane(box);
        sp.setFitToWidth(true);
        sp.setFitToHeight(true);
        sp.getStyleClass().add("scroll-pane");
        return sp;
    }

    private void handleClear() {
        logArea.clear();
        encodingTableArea.clear();
        headerArea.clear();
        setStatus("Cleared");
    }

    public void appendLog(String msg) {
        logArea.appendText(msg + "\n");
    }

    public void setEncodingTable(String text) {
        encodingTableArea.setText(text);
    }

    public void setHeaderInfo(String text) {
        headerArea.setText(text);
    }

    public void setStatus(String status) {
        statusLabel.setText(status);
    }

    public void show() {
        stage.show();
    }

    public void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.initOwner(stage);

        alert.getDialogPane().getStylesheets().add(
                getClass().getResource("/resources/styles.css").toExternalForm());
        alert.getDialogPane().getStyleClass().add("custom-dialog");

        alert.showAndWait();
    }

    public void showSuccess(String message) {
        appendLog(message);
    }
}