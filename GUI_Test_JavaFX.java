import java.io.File;
import java.io.FileNotFoundException;
import java.util.LinkedHashSet;
import java.util.Scanner;
import java.util.Set;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class GUI_Test_JavaFX extends Application {

    private Stage stage;
    private BorderPane rootLayout;
    private loadFuelSimDB db;

    public GUI_Test_JavaFX() {
        db = new loadFuelSimDB();
    }

    public static void main(String[] args) {
        launch(args);
    }

    // C: Used online resources to find a way to stop the reloading of the Vbox
    // between each stage
    @Override
    public void start(Stage primaryStage) {
        loadResultsFromCsv("simResults.csv");
        this.stage = primaryStage;
        this.rootLayout = new BorderPane();
        this.rootLayout.setStyle("-fx-background-color: lightblue; -fx-padding: 20;");

        Scene scene = new Scene(rootLayout, 400, 300);
        primaryStage.setScene(scene);
        primaryStage.setTitle("Solid Fuel Combustion Simulation");

        showWelcome();
        primaryStage.show();
    }

    private void showWelcome() {
        Label titleLabel = new Label("Welcome to the Solid Fuel Combustion Simulation!");
        Button startButton = new Button("Continue");
        startButton.setOnAction(e -> showMenu());

        VBox welcomeBox = new VBox(10, titleLabel, startButton);
        welcomeBox.setAlignment(Pos.CENTER);
        rootLayout.setCenter(welcomeBox);
    }

    private void showMenu() {
        Button startSimButton = new Button("1: Start Simulation");
        Button viewResultButton = new Button("2: View Previous Results");
        Button exitButton = new Button("3: End Simulation Program");

        startSimButton.setOnAction(e -> startSim());
        viewResultButton.setOnAction(e -> showResults());
        exitButton.setOnAction(e -> stage.close());

        VBox menuBox = new VBox(10, startSimButton, viewResultButton, exitButton);
        menuBox.setAlignment(Pos.CENTER);
        rootLayout.setCenter(menuBox);
    }

    // C: Menu option 1: Start Simulation
    private void startSim() {

        // C: Got examples of the values
        Label heading = new Label("Enter Simulation Parameters");
        heading.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");

        TextField entranceField = new TextField();
        entranceField.setPromptText("Nozzle Entrance Area (m^2, e.g., 0.15)");

        TextField throatField = new TextField();
        throatField.setPromptText("Nozzle Throat Area (m^2, e.g., 0.05)");

        TextField exitField = new TextField();
        exitField.setPromptText("Nozzle Exit Area (m^2, e.g., 0.2115)");

        TextField ambientField = new TextField();
        ambientField.setPromptText("Ambient Pressure (Pa, e.g., 101325.0)");

        Button enterValueButton = new Button("Confirm Values");
        Button backButton = new Button("Return");
        Label statusLabel = new Label();

        backButton.setOnAction(e -> showMenu());

        // C: To avoid the glitch when calculating, we used a try statement
        enterValueButton.setOnAction(e -> {
            // C: Use functionality from data csv parsing
            try {
                double entranceArea = Double.parseDouble(entranceField.getText().trim());
                double throatArea = Double.parseDouble(throatField.getText().trim());
                double exitArea = Double.parseDouble(exitField.getText().trim());
                double ambPressure = Double.parseDouble(ambientField.getText().trim());

                int id = db.createNextSimId();

                Prelim pre_result = StateEstimation.prelimCalc(id, entranceArea, throatArea, exitArea);
                db.addPrelim(pre_result);

                Nozzle nozzle = new Nozzle();
                nozzle.setEntranceArea(entranceArea);
                nozzle.setThroatArea(throatArea);
                nozzle.setExitArea(exitArea);

                Propellant propellant = new Propellant();
                Final finalResult = StateEstimation.finalCalc(id, propellant, nozzle, ambPressure);
                db.addFinal(finalResult);

                statusLabel.setStyle("-fx-text-fill: darkgreen;");
                statusLabel.setText("Case #" + id + ": Prelim and Final Values have been added to Database/File!");

                // C: E was already used Et was used instead/ used google&gemini to find a way
                // to display error messages
            } catch (Exception et) {
                statusLabel.setStyle("-fx-text-fill: firebrick;");
                // C: Gemini gave this exampel of getting error emssage exception handling
                String msg = (et.getMessage() != null && !et.getMessage().isBlank()) ? et.getMessage() : et.toString();
                statusLabel.setText("Simulation error: " + msg);
            }
        });

        VBox simBox = new VBox(10, heading, entranceField, throatField, exitField, ambientField,
                enterValueButton, backButton, statusLabel);
        simBox.setAlignment(Pos.CENTER);
        rootLayout.setCenter(simBox);
    }

    private void showResults() {
        Label heading = new Label("Previous Simulation Results");
        heading.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");

        // C: Gives the choice option functionality/ allowing you to choose between the
        // grouping by id or prelim and final
        Label viewLabel = new Label("Display View:");
        ChoiceBox<String> viewSelector = new ChoiceBox<>();
        viewSelector.getItems().addAll("Grouped by ID", "Separated by Group (Prelim / Final)");
        viewSelector.setValue("Grouped by ID");

        HBox selectorBar = new HBox(10, viewLabel, viewSelector);
        selectorBar.setAlignment(Pos.CENTER);

        VBox resultsContainer = new VBox(10);
        resultsContainer.setPadding(new Insets(10));
        resultsContainer.setStyle("-fx-background-color: white; -fx-background-radius: 6;");

        // C: Scroll pane allows scrollign wihtin the option box
        ScrollPane scrollPane = new ScrollPane(resultsContainer);
        scrollPane.setFitToWidth(true);
        scrollPane.setPrefHeight(290);

        populateResultsContainer(resultsContainer, viewSelector.getValue());
        viewSelector.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldVal, newVal) -> populateResultsContainer(resultsContainer, newVal));

        Button backButton = new Button("Back to Menu");
        backButton.setOnAction(e -> showMenu());

        VBox wrapper = new VBox(12, heading, selectorBar, scrollPane, backButton);
        wrapper.setAlignment(Pos.CENTER);
        rootLayout.setCenter(wrapper);
    }

    /*
     * C: Original results example
     * private void showResults() {
     * Button saveResultNewFile = new Button("Save results in a new file?");
     * Button returnButton = new Button("Back");
     * returnButton.setOnAction(e -> showMenu());
     * 
     * VBox resultsBox = new VBox(10, returnButton, saveResultNewFile);
     * resultsBox.setAlignment(Pos.CENTER);
     * rootLayout.setCenter(resultsBox);
     * }
     */

    // C: Function to help seperate the different groups with the two different
    // methods
    private void populateResultsContainer(VBox container, String mode) {
        // C: Functionality similar to what I use for my mobile application/ helps to
        // contain the groups in individual boxes
        container.getChildren().clear();

        if (db.getPrelimStates().isEmpty() && db.getFinalStates().isEmpty()) {
            container.getChildren().add(new Label("No previous simulation records found."));
            return;
        }

        if ("Grouped by ID".equals(mode)) {
            Set<Integer> allIds = new LinkedHashSet<>();
            for (Prelim p : db.getPrelimStates()) {
                allIds.add(p.getId());
            }
            for (Final f : db.getFinalStates()) {
                allIds.add(f.getId());
            }

            for (int id : allIds) {
                VBox idGroup = new VBox(4);
                idGroup.setPadding(new Insets(8));
                idGroup.setStyle("-fx-border-color: #cbd5e1; -fx-border-radius: 4; -fx-background-color: #f8fafc;");

                Label idTitle = new Label("Simulation ID: " + id);
                idTitle.setStyle("-fx-font-weight: bold;");
                idGroup.getChildren().add(idTitle);

                boolean foundPrelim = false;
                for (Prelim p : db.getPrelimStates()) {
                    if (p.getId() == id) {
                        idGroup.getChildren().add(new Label("  Prelim: " + formatPrelim(p)));
                        foundPrelim = true;
                    }
                }
                if (!foundPrelim) {
                    idGroup.getChildren().add(new Label("  Prelim: None"));
                }

                boolean foundFinal = false;
                for (Final f : db.getFinalStates()) {
                    if (f.getId() == id) {
                        idGroup.getChildren().add(new Label("  Final:  " + formatFinal(f)));
                        foundFinal = true;
                    }
                }
                if (!foundFinal) {
                    idGroup.getChildren().add(new Label("  Final:  None"));
                }

                container.getChildren().add(idGroup);
            }
        } else {
            Label prelimHeader = new Label("=== PRELIM ===");
            prelimHeader.setStyle("-fx-font-weight: bold;");
            container.getChildren().add(prelimHeader);

            if (db.getPrelimStates().isEmpty()) {
                container.getChildren().add(new Label("No Prelim records."));
            } else {
                for (Prelim p : db.getPrelimStates()) {
                    container.getChildren().add(new Label(formatPrelim(p)));
                }
            }

            Label finalHeader = new Label("=== FINAL ===");
            finalHeader.setStyle("-fx-font-weight: bold; -fx-padding: 8 0 0 0;");
            container.getChildren().add(finalHeader);

            if (db.getFinalStates().isEmpty()) {
                container.getChildren().add(new Label("No Final records."));
            } else {
                for (Final f : db.getFinalStates()) {
                    container.getChildren().add(new Label(formatFinal(f)));
                }
            }
        }
    }

    private String formatPrelim(Prelim p) {
        return String.format(
                "ID: %d | S1: %.2f | S2: %.2f | S3: %.2f | S4: %.2f | S5: %.2f",
                p.getId(), p.getStateOne(), p.getStateTwo(), p.getStateThree(), p.getStateFour(), p.getStateFive());
    }

    private String formatFinal(Final f) {
        return String.format(
                "ID: %d | S1: %.2f | S2: %.2f | S3: %.2f | S4: %.2f | S5: %.2f",
                f.getId(), f.getStateOne(), f.getStateTwo(), f.getStateThree(), f.getStateFour(), f.getStateFive());
    }

    private void loadResultsFromCsv(String filename) {
        try (Scanner fileHandle = new Scanner(new File(filename))) {
            while (fileHandle.hasNextLine()) {
                String line = fileHandle.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }

                // C: Skipped header row/Concept from CS225 Suggested by Gemini
                // Skip header rows (e.g., starting with "Burn Time [s]" or "ID")
                String[] parts = line.split(",");
                if (parts.length < 7) {
                    continue;
                }

                String idStr = parts[0].trim();
                if (idStr.equalsIgnoreCase("id") || idStr.startsWith("Burn Time")) {
                    continue;
                }

                try {
                    int id = Integer.parseInt(idStr);
                    String type = parts[1].trim();
                    double s1 = Double.parseDouble(parts[2].trim());
                    double s2 = Double.parseDouble(parts[3].trim());
                    double s3 = Double.parseDouble(parts[4].trim());
                    double s4 = Double.parseDouble(parts[5].trim());
                    double s5 = Double.parseDouble(parts[6].trim());

                    if ("Prelim".equalsIgnoreCase(type)) {
                        db.addPrelim(new Prelim(id, s1, s2, s3, s4, s5));
                    } else if ("Final".equalsIgnoreCase(type)) {
                        db.addFinal(new Final(id, s1, s2, s3, s4, s5));
                    }
                } catch (NumberFormatException rowEx) {
                    System.out.println("Skipping non numeric or malformed CSV line: " + line);
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("CSV file not found (" + filename + "), starting with empty database.");
        }
    }
}