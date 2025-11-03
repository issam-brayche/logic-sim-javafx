package com.issbr.logsim.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;
import java.util.function.Consumer;

public final class PalettePane extends VBox {
    public PalettePane(Consumer<String> onAdd) {
        setSpacing(8); setPadding(new Insets(8));
        getChildren().addAll(
                mk("SW", onAdd), mk("AND", onAdd),
                mk("NAND", onAdd),
                mk("OR", onAdd), mk("NOR", onAdd), mk("XOR", onAdd),
                mk("OR3", onAdd), mk("OR4", onAdd),
                mk("NOT", onAdd), mk("LAMP", onAdd),
                mk("7SEG", onAdd)
        );
    }
    private Button mk(String t, Consumer<String> onAdd) {
        var b = new Button(t);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> onAdd.accept(t));
        return b;
    }
}
