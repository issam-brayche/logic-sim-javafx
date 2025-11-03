package com.issbr.logsim;

import com.issbr.logsim.core.Board;
import com.issbr.logsim.ui.EditorView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {
    @Override public void start(Stage stage) {
        var board = new Board();
        var root = new EditorView(board);
        stage.setScene(new Scene(root, 1200, 800));
        stage.setTitle("Digital Logic Sim — JavaFX");
        stage.show();
    }
    public static void main(String[] args) { launch(args); }
}
