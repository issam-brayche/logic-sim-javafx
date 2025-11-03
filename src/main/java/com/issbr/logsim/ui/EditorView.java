package com.issbr.logsim.ui;

import com.issbr.logsim.core.*;
import com.issbr.logsim.gates.*;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.io.IOException;
import java.util.List;

public final class EditorView extends BorderPane {
    private Board board;
    private CanvasPane canvas;
    private final PalettePane palette;

    // --- AUTO timer state ---
    private final Timeline autoTimer = new Timeline();
    private final Slider speedMs = new Slider(50, 1000, 300); // 50..1000 ms

    private final MenuButton chipsBtn = new MenuButton("Chips");

    public EditorView(Board board) {
        this.board = board;
        this.canvas = new CanvasPane(board);
        this.palette = new PalettePane(this::spawnGate);

        // toolbar
        Button stepBtn = new Button("Step");
        stepBtn.setOnAction(e -> { board.tick(); canvas.refreshColors(); });

        ToggleButton autoBtn = new ToggleButton("Auto");
        autoBtn.selectedProperty().addListener((obs, was, is) -> {
            if (is) startAuto(); else stopAuto();
        });

        Label speedLbl = new Label(((int) speedMs.getValue()) + " ms");
        speedMs.setShowTickLabels(true);
        speedMs.valueProperty().addListener((o, a, v) -> {
            speedLbl.setText(v.intValue() + " ms");
            if (autoTimer.getStatus() == Timeline.Status.RUNNING) {
                restartAuto(); // apply new period immediately
            }
        });

        Button clearBtn = new Button("Clear");
        clearBtn.setOnAction(e -> { stopAuto(); clearAll(); });

        ToggleButton manualBtn = new ToggleButton("Manual");
        manualBtn.selectedProperty().addListener((o, was, is) -> canvas.setManualWiring(is));

        Button createBtn = new Button("Create");         // NEW
        createBtn.setOnAction(e -> onCreateChip());

        refreshChipsMenu();

        ToolBar tb = new ToolBar(stepBtn, autoBtn, new Label(" Speed:"), speedMs, speedLbl,
                new Separator(), clearBtn, manualBtn, createBtn, chipsBtn);

        setTop(tb);
        setLeft(palette);
        setCenter(canvas);
        BorderPane.setMargin(palette, new Insets(8));

        // prepare timer once
        autoTimer.setCycleCount(Timeline.INDEFINITE);
        // initial keyframe; real duration is set by startAuto()/restartAuto()
        autoTimer.getKeyFrames().setAll(new KeyFrame(Duration.millis(speedMs.getValue()), ev -> tickOnce()));
    }

    private void onCreateChip() {
        TextInputDialog dlg = new TextInputDialog("MyChip");
        dlg.setTitle("Create Chip");
        dlg.setHeaderText("Save current canvas as a chip");
        dlg.setContentText("Name:");
        dlg.showAndWait().ifPresent(name -> {
            try {
                ChipIO.save(name, board, canvas);
                refreshChipsMenu();
            } catch (IOException ex) {
                new Alert(Alert.AlertType.ERROR, "Failed to save chip: " + ex.getMessage()).showAndWait();
            }
        });
    }

    private void refreshChipsMenu() {
        chipsBtn.getItems().clear();
        List<String> names = ChipIO.listChips();
        if (names.isEmpty()) {
            MenuItem none = new MenuItem("(no chips yet)");
            none.setDisable(true);
            chipsBtn.getItems().add(none);
            return;
        }
        for (String n : names) {
            Menu m = new Menu(n);
            MenuItem addAsGate = new MenuItem("Add as Gate");
            addAsGate.setOnAction(e -> {
                try {
                    var comp = ChipIO.loadAsComposite(n);
                    canvas.addGate(comp);           // drops a single composite node
                } catch (IOException ex) {
                    new Alert(Alert.AlertType.ERROR, "Load failed: " + ex.getMessage()).showAndWait();
                }
            });
            MenuItem loadModel = new MenuItem("Load Model");
            loadModel.setOnAction(e -> {
                try {
                    var lm = ChipIO.loadModel(n);
                    stopAuto();
                    board = lm.board();
                    canvas.loadModel(board, lm.layout(), lm.dto().nodes.stream().collect(
                            java.util.stream.Collectors.toMap(nd -> lm.board().nodes().stream()
                                    .filter(nn -> true).findFirst().orElse(null), nd -> nd.name, (a,b)->a))
                    );
                } catch (IOException ex) {
                    new Alert(Alert.AlertType.ERROR, "Load failed: " + ex.getMessage()).showAndWait();
                }
            });
            m.getItems().addAll(addAsGate, loadModel);
            chipsBtn.getItems().add(m);
        }
    }

    private void tickOnce() {
        board.tick();
        canvas.refreshColors();
    }

    // ----- Auto control -----
    private void startAuto() {
        restartAuto();
        autoTimer.play();
    }

    private void restartAuto() {
        autoTimer.stop();
        autoTimer.getKeyFrames().setAll(new KeyFrame(Duration.millis(speedMs.getValue()), ev -> tickOnce()));
        autoTimer.playFromStart();
    }

    private void stopAuto() { autoTimer.stop(); }

    private void clearAll() {
        stopAuto();
        // new empty model
        this.board = new Board();
        // new canvas bound to the new board
        CanvasPane newCanvas = new CanvasPane(this.board);
        setCenter(newCanvas);
        this.canvas = newCanvas;
        // palette already points to spawnGate(), which uses current canvas
    }

    private void spawnGate(String kind) {
        switch (kind) {
            case "SW" -> canvas.addGate(new InputSwitch());
            case "AND"-> canvas.addGate(new AndGate());
            case "NAND"-> canvas.addGate(new NandGate());
            case "OR" -> canvas.addGate(new OrGate());
            case "NOR" -> canvas.addGate(new NorGate());
            case "XOR"-> canvas.addGate(new XorGate());
            case "OR3"-> canvas.addGate(new Or3Gate());
            case "OR4"-> canvas.addGate(new Or4Gate());
            case "NOT"-> canvas.addGate(new NotGate());
            case "LAMP"-> canvas.addGate(new OutputLamp());
            case "7SEG"-> canvas.addGate(new SevenSegDisplay());
        }
    }
}
