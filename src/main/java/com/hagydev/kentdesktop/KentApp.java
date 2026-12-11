package com.hagydev.kentdesktop;

import com.hagydev.kentdesktop.ui.Navigator;
import javafx.application.Application;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

public class KentApp extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("Kent System");
        /* Sin barra nativa de Windows: se usa la barra propia de WindowChrome (tema oscuro) */
        stage.initStyle(StageStyle.UNDECORATED);
        Navigator.init(stage);
        Navigator.showLogin(null);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
