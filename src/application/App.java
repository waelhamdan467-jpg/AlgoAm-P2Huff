package application;

import javafx.application.Application;
import javafx.stage.Stage;

public class App extends Application {

    @Override
    public void start(Stage stage) {
    	stage.setMaximized(true);
        MainWindow mainWindow = new MainWindow(stage);
        mainWindow.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}