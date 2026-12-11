module com.hagydev.kentdesktop {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.net.http;
    requires com.fasterxml.jackson.databind;
    requires com.fasterxml.jackson.datatype.jsr310;

    opens com.hagydev.kentdesktop to javafx.fxml;
    opens com.hagydev.kentdesktop.auth to javafx.fxml;
    opens com.hagydev.kentdesktop.main to javafx.fxml;
    opens com.hagydev.kentdesktop.http to com.fasterxml.jackson.databind;

    exports com.hagydev.kentdesktop;
}
