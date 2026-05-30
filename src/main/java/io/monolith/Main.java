package io.monolith;

import java.util.Objects;
import javafx.application.Application;
import javafx.stage.Stage;
import io.monolith.controllers.LandingPageController;
import io.monolith.services.ServiceManager;

public class Main extends Application {

	@Override
	public void start(Stage primaryStage) throws Exception {
		primaryStage.setTitle("Monolith - Modern Banking");
		primaryStage.setWidth(1000);
		primaryStage.setHeight(700);
		primaryStage.setResizable(false);
		String cssUrl = Objects.requireNonNull(getClass().getResource("/monolith.css")).toExternalForm();
		new LandingPageController(primaryStage, cssUrl).show();
		primaryStage.show();
	}

	@Override
	public void stop() {
		ServiceManager.getInstance().shutdown();
	}

	public static void main(String[] args) {
		launch(args);
	}

}
