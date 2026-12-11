module com.hagydev.kentdesktop {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.net.http;
    requires com.fasterxml.jackson.annotation;
    requires com.fasterxml.jackson.databind;
    requires com.fasterxml.jackson.datatype.jsr310;

    /* Controladores cargados por FXMLLoader (incluye la clase base CrudController) */
    opens com.hagydev.kentdesktop to javafx.fxml;
    opens com.hagydev.kentdesktop.auth to javafx.fxml;
    opens com.hagydev.kentdesktop.main to javafx.fxml;
    opens com.hagydev.kentdesktop.modules to javafx.fxml;
    opens com.hagydev.kentdesktop.ui to javafx.fxml;

    /* Records serializados/deserializados por Jackson */
    opens com.hagydev.kentdesktop.http to com.fasterxml.jackson.databind;
    opens com.hagydev.kentdesktop.model to com.fasterxml.jackson.databind;

    exports com.hagydev.kentdesktop;
}
