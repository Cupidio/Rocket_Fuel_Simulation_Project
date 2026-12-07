import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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

        // Bigger window so the nozzle and propellant fields fit // AI-assisted (Claude)
        Scene scene = new Scene(rootLayout, 750, 650);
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

        // C: Got examples of the suggested values form google/gemini
        Label heading = new Label("Enter Simulation Parameters");
        heading.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");

        // C: Removed the ID functionality
        // TextField idField = field("Simulation ID (whole number, next unused: " +
        // nextSimId() + ")");
        // Nozzle and ambient conditions (example values work together as one set)
        TextField entranceField = field("Nozzle Entrance Area (m^2, e.g., 0.15)");
        TextField throatField = field("Nozzle Throat Area (m^2, e.g., 0.05)");
        TextField exitField = field("Nozzle Exit Area (m^2, e.g., 0.2115)");
        TextField ambientField = field("Ambient Pressure (Pa, e.g., 101325)");

        // Propellant properties (example values are KNSU)
        TextField nameField = field("Propellant Name (e.g., KNSU)");
        TextField burningAreaField = field("Burning Surface Area (m^2, e.g., 11.25)");
        TextField densityField = field("Propellant Density (kg/m^3, e.g., 1841)");
        TextField burnRateField = field("Burn Rate Coefficient a (m/s per Pa^n, e.g., 1.0069e-4)");
        TextField exponentField = field("Pressure Exponent n (e.g., 0.319)");
        TextField gammaField = field("Specific Heat Ratio gamma (e.g., 1.133)");
        TextField flameTempField = field("Flame Temperature (K, e.g., 1720)");
        TextField gasConstantField = field("Gas Constant R (J/(kg*K), e.g., 208.6)");

        // ===== AI-assisted (Claude) begin =====
        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(8);
        // addRow(form, 0, "Simulation ID", idField); C: Removed the ID functionality
        addRow(form, 0, "Entrance Area", entranceField);
        addRow(form, 1, "Throat Area", throatField);
        addRow(form, 2, "Exit Area", exitField);
        addRow(form, 3, "Ambient Pressure", ambientField);
        addRow(form, 4, "Propellant Name", nameField);
        addRow(form, 5, "Burning Area", burningAreaField);
        addRow(form, 6, "Density", densityField);
        addRow(form, 7, "Burn Rate Coeff. a", burnRateField);
        addRow(form, 8, "Pressure Exponent n", exponentField);
        addRow(form, 9, "Specific Heat Ratio", gammaField);
        addRow(form, 10, "Flame Temperature", flameTempField);
        addRow(form, 11, "Gas Constant R", gasConstantField);
        // ===== AI-assisted (Claude) END =====

        Button enterValueButton = new Button("Confirm Values");
        Button backButton = new Button("Return");
        Label statusLabel = new Label();
        statusLabel.setWrapText(true); // AI-assisted (Claude)

        backButton.setOnAction(e -> showMenu());

        // C: To avoid the glitch when calculating, used a try statement
        enterValueButton.setOnAction(e -> {
            try {
                // Check the ID first so a duplicate is caught before anything runs
                int id = nextSimId();// readId(idField);

                double entranceArea = readNumber(entranceField, "Entrance Area");
                double throatArea = readNumber(throatField, "Throat Area");
                double exitArea = readNumber(exitField, "Exit Area");
                double ambPressure = readNumber(ambientField, "Ambient Pressure");

                String name = nameField.getText().trim();
                double burningArea = readNumber(burningAreaField, "Burning Area");
                double density = readNumber(densityField, "Density");
                double burnRate = readNumber(burnRateField, "Burn Rate Coefficient");
                double exponent = readNumber(exponentField, "Pressure Exponent");
                double gamma = readNumber(gammaField, "Specific Heat Ratio");
                double flameTemp = readNumber(flameTempField, "Flame Temperature");
                double gasConstant = readNumber(gasConstantField, "Gas Constant");

                // Build the inputs and hand them to Prelim, which runs StateEstimation
                // and keeps the results
                Nozzle nozzle = new Nozzle(entranceArea, throatArea, exitArea);
                Propellant propellant = new Propellant(name, burningArea, density, burnRate, exponent,
                        gamma, flameTemp, gasConstant);

                Prelim prelim = new Prelim(id, propellant, nozzle, ambPressure);
                db.addPrelim(prelim);

                // Clear the ID so the next run needs a new one, and suggest the next free ID
                /*
                 * idField.setText("");
                 * idField.setPromptText("Simulation ID (whole number, next unused: " +
                 * nextSimId() + ")");
                 */

                // Final (CFD) results are added by the CFD section once it's built

                StateEstimation est = prelim.getEstimation();
                ThrustData performance = est.getPerformanceData();
                statusLabel.setStyle("-fx-text-fill: darkgreen;");
                statusLabel.setText(String.format(
                        "Case #%d added to the database: %s | Chamber pressure %,.0f Pa | Thrust %,.0f N | Isp %.1f s",
                        id, est.getRegime(), est.getChamberPressure(), performance.getThrustForce(),
                        performance.getIsp()));

                // C: E was already used Et was used instead/ used google&gemini to find a way
                // to display error messages
            } catch (Exception et) {
                statusLabel.setStyle("-fx-text-fill: firebrick;");
                // C: Gemini gave this exampel of getting error emssage exception handling
                String msg = (et.getMessage() != null && !et.getMessage().isBlank()) ? et.getMessage() : et.toString();
                statusLabel.setText("Simulation error: " + msg);
            }
        });

        // ===== AI-assisted (Claude) START: form layout and scroll pane =====
        VBox simBox = new VBox(10, heading, form, enterValueButton, backButton, statusLabel);
        simBox.setAlignment(Pos.CENTER);
        simBox.setPadding(new Insets(10));

        // Scroll pane in case the window is too small for all the fields
        ScrollPane scrollPane = new ScrollPane(simBox);
        scrollPane.setFitToWidth(true);
        rootLayout.setCenter(scrollPane);
        // ===== AI-assisted (Claude) END =====
    }

    // Text field with example text shown when empty
    private TextField field(String prompt) {
        TextField f = new TextField();
        f.setPromptText(prompt);
        f.setPrefWidth(420);
        return f;
    }

    private void addRow(GridPane form, int row, String labelText, TextField f) {
        form.add(new Label(labelText + ":"), 0, row);
        form.add(f, 1, row);
    }

    // Reads a number from a field, naming the field if it's empty or not a number
    private double readNumber(TextField f, String name) {
        String text = f.getText().trim();
        if (text.isEmpty()) {
            throw new IllegalArgumentException(name + " is empty");
        }
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(name + " must be a number, but was \"" + text + "\"");
        }
    }

    // Next unused simulation ID (one more than the highest ID in the database)
    private int nextSimId() {
        int max = 0;
        for (Prelim p : db.getPrelimStates()) {
            max = Math.max(max, p.getId());
        }
        for (Final f : db.getFinalStates()) {
            max = Math.max(max, f.getId());
        }
        return max + 1;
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
        scrollPane.setPrefHeight(450); // AI-assisted (Claude)

        populateResultsContainer(resultsContainer, viewSelector.getValue());
        viewSelector.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldVal, newVal) -> populateResultsContainer(resultsContainer, newVal));

        Button backButton = new Button("Back to Menu");
        backButton.setOnAction(e -> showMenu());

        VBox wrapper = new VBox(12, heading, selectorBar, scrollPane, backButton);
        wrapper.setAlignment(Pos.CENTER);
        rootLayout.setCenter(wrapper);
    }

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
                        idGroup.getChildren().add(new Label("  Prelim:")); // AI-assisted (Claude)
                        idGroup.getChildren().add(prelimTable(p)); // AI-assisted (Claude)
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

                boolean foundCFD = false;
                for (CFDStateRecord c : db.getCFDStates()) {
                    if (c.getId() == id) {
                        idGroup.getChildren().add(new Label("  CFD States:  " + formatCFD(c)));
                        foundCFD = true;
                    }
                }
                if (!foundCFD) {
                    idGroup.getChildren().add(new Label("  CFD States:  None"));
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
                    container.getChildren().add(new Label("Simulation ID: " + p.getId())); // AI-assisted (Claude)
                    container.getChildren().add(prelimTable(p)); // AI-assisted (Claude)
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

            Label CFDHeader = new Label("=== CFD STATES ===");
            CFDHeader.setStyle("-fx-font-weight: bold; -fx-padding: 8 0 0 0;");
            container.getChildren().add(CFDHeader);

            if (db.getCFDStates().isEmpty()) {
                container.getChildren().add(new Label("No CFD State records."));
            } else {
                for (CFDStateRecord c : db.getCFDStates()) {
                    container.getChildren().add(new Label(formatCFD(c)));
                }
            }
        }
    }

    // Table of every stage in a Prelim (monospace font so the columns line up)
    private Label prelimTable(Prelim p) {
        Label table = new Label(formatPrelim(p));
        table.setStyle("-fx-font-family: 'monospace';");
        return table;
    }

    // ===== AI-assisted (Claude) START =====
    private String formatPrelim(Prelim p) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-16s %9s %13s %8s %6s %9s %10s %7s%n",
                "Stage", "Area m^2", "Pressure Pa", "Temp K", "Mach", "Vel m/s", "Thrust N", "Isp s"));
        FlowState[] states = p.getFlowStates();
        double[] areas = p.getStageAreas();
        for (int i = 0; i < states.length; i++) {
            FlowState f = states[i];
            ThrustData t = p.findThrust(f.getStageName());
            String thrust = (t == null) ? "-" : String.format("%,.0f", t.getThrustForce());
            String isp = (t == null) ? "-" : String.format("%.1f", t.getIsp());
            sb.append(String.format("%-16s %9.5f %,13.0f %8.1f %6.2f %9.2f %10s %7s%n",
                    f.getStageName(), areas[i], f.getPressure(), f.getTemperature(), f.getMachNumber(),
                    f.getVelocity(), thrust, isp));
        }
        return sb.toString();
    }
    // ===== AI-assisted (Claude) END =====

    private String formatFinal(Final f) {
        return String.format(
                "ID: %d | S1: %.2f | S2: %.2f | S3: %.2f | S4: %.2f | S5: %.2f",
                f.getId(), f.getStateOne(), f.getStateTwo(), f.getStateThree(), f.getStateFour(), f.getStateFive());
    }

    private String formatCFD(CFDStateRecord c) {
        return String.format(Locale.US,
                "ID: %d | t: %.4fs | Pmax: %.0f kPa | Tmin: %.0f K | Tmax: %.0f K | mDot: %.3f kg/s | F: %.0f N | Ab: %.4f m^2",
                c.getId(), c.getBurnTimeSec(), c.getMaxPressureKpa(), c.getMinTempK(),
                c.getMaxTempK(), c.getNetMassFlowKgPerSec(), c.getThrustN(), c.getBurnAreaM2());
    }

    // Reads the same CSV format fuelRunSim saves:
    // Prelim rows (one per stage):
    // id,Prelim,stage,area,pressure,totalPressure,temperature,mach,velocity,thrust,massFlow,isp
    // Final rows: id,Final,state1,...,state5
    private void loadResultsFromCsv(String filename) {
        // One Prelim is saved as several rows, so group its rows by ID first
        Map<Integer, List<String[]>> prelimRows = new LinkedHashMap<>();

        try (Scanner fileHandle = new Scanner(new File(filename))) {
            while (fileHandle.hasNextLine()) {
                String line = fileHandle.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }

                // -1 keeps the empty thrust columns at the end of a Prelim row
                String[] parts = line.split(",", -1);
                if (parts.length < 2) {
                    continue;
                }

                // Skip header rows (e.g., starting with "Burn Time [s]" or "ID")
                String idStr = parts[0].trim();
                if (idStr.equalsIgnoreCase("id") || idStr.startsWith("Burn Time")) {
                    continue;
                }

                try {
                    int id = Integer.parseInt(idStr);
                    String type = parts[1].trim();

                    if ("Prelim".equalsIgnoreCase(type) && parts.length >= 12) {
                        if (!prelimRows.containsKey(id)) {
                            prelimRows.put(id, new ArrayList<>());
                        }
                        prelimRows.get(id).add(parts);
                    } else if ("Final".equalsIgnoreCase(type) && parts.length >= 7) {
                        double s1 = Double.parseDouble(parts[2].trim());
                        double s2 = Double.parseDouble(parts[3].trim());
                        double s3 = Double.parseDouble(parts[4].trim());
                        double s4 = Double.parseDouble(parts[5].trim());
                        double s5 = Double.parseDouble(parts[6].trim());
                        db.addFinal(new Final(id, s1, s2, s3, s4, s5));
                    }
                } catch (NumberFormatException rowEx) {
                    System.out.println("Skipping non-numeric or malformed CSV line: " + line);
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("CSV file not found (" + filename + "), starting with empty database.");
        }

        // Then turn each group of rows into one Prelim
        for (int id : prelimRows.keySet()) {
            try {
                db.addPrelim(buildPrelim(id, prelimRows.get(id)));
            } catch (IllegalArgumentException ex) {
                System.out.println("Skipping simulation " + id + ": bad value in the file");
            }
        }
    }

    // Rebuilds one Prelim from its CSV rows (one row per stage)
    private Prelim buildPrelim(int id, List<String[]> rows) {
        FlowState[] states = new FlowState[rows.size()];
        double[] areas = new double[rows.size()];
        List<ThrustData> thrust = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            String[] p = rows.get(i);
            areas[i] = num(p[3]);
            states[i] = new FlowState(p[2].trim(), num(p[4]), num(p[6]), num(p[7]), num(p[8]), num(p[5]));
            if (!p[9].trim().isEmpty()) { // empty thrust column = no thrust at this stage
                thrust.add(new ThrustData(p[2].trim(), num(p[9]), num(p[4]), num(p[10]), num(p[11])));
            }
        }
        return new Prelim(id, states, areas, thrust.toArray(new ThrustData[0]));
    }

    private double num(String s) {
        return Double.parseDouble(s.trim());
    }
}