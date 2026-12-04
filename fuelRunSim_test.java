/*
* The main purpose of this program is to simulate the slid fuel comsbution simulaiton of a rocket. 
* The main goal of this simulation is to reduce the cost of physically testing 
*
*
*/

import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
/*import javafx.application.Application;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;*/

public class fuelRunSim_test {// extends Application {

    // C: Load the database of prelim and final states from a CSV file
    private loadFuelSimDB db;

    public fuelRunSim_test() {
        db = new loadFuelSimDB();
        // db.addPrelim(new Prelim(1, 2.0, 3.0, 4.0, 5.0));
        // db.addPrelim(new Prelim(1, 2, 3, 4));
        // db.addPrelim(new Final());
    }

    // C: Run the main application loop of the program for menu input
    public static void main(String[] args) {
        // launch(args);
        fuelRunSim_test app = new fuelRunSim_test();
        app.runApp();
    }

    // C: Use JavaFX later to create a GUI for the program with beginner friendly
    // buttons and input fields for the user to interact with
    /*
     * public void start(javafx.stage.Stage primaryStage) {
     * VBox vbox = new VBox(10);
     * 
     * javafx.scene.Scene scene = new javafx.scene.Scene(vbox, 400, 300);
     * 
     * primaryStage.setScene(scene);
     * 
     * primaryStage.setTitle("Drone Run Simulation");
     * 
     * primaryStage.show();
     * }
     */

    // C: Run the main appllicaiton of the progam inccluding the menu
    public void runApp() {
        Scanner scan = new Scanner(System.in);
        loadWordsFromFile("simResults.csv");
        int choice = 0;
        do {
            choice = menu(scan);
            processChoice(scan, choice);
        } while (choice != 99);
        scan.close();
    }

    // C: Main menu function that displays the options of the menu and takes the
    // user input
    public int menu(Scanner scan) {
        while (true) {
            String message = """
                    (1) Start simulation
                    (2) See previous fuel simulation results
                    (99) Exit out of the program
                    """;

            System.out.println(message);

            try {
                String choiceStr = scan.nextLine();
                if (choiceStr.isEmpty()) {
                    System.out.println("Error: Input is empty!");
                }
                int choice = Integer.parseInt(choiceStr);
                if (choice < 1 || (choice > 2 && choice != 99)) {
                    System.out.println("Error: Invalid menu option.");
                }
                return choice;
            } catch (NumberFormatException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    // C: Process the user input from the menu and selects the correct option
    public void processChoice(Scanner scan, int choice) {
        switch (choice) {
            // C: This starts the fuel simulation
            case 1:
                startSim(scan);
                break;
            case 2:
                displaySimResults();
                break;
            case 99:
                exitProgram(scan);
                break;
            default:
                System.out.println("Invalid choice. Please try again");
        }
    }

    // C: Supposed to start the simulation by asking the user to input the prelim
    // values so the optimal states can be calculated
    public void startSim(Scanner scan) {
    try{    System.out.print("Enter Simulation ID (integer): ");
        int id = Integer.parseInt(scan.nextLine());
        if (db.findPrelimByID(String.valueOf(id)) != null) {
            System.out.println("Error: a simulation with ID " + id + " already exists.");
            return;
        }

        System.out.print("Enter Nozzle Entrance Area (m^2, e.g., 0.06): ");
        double entranceArea = Double.parseDouble(scan.nextLine());

        System.out.print("Enter Nozzle Throat Area (m^2, e.g., 0.02): ");
        double throatArea = Double.parseDouble(scan.nextLine());

        System.out.print("Enter Nozzle Exit Area (m^2, e.g., 0.0846): ");
        double exitArea = Double.parseDouble(scan.nextLine());

        Nozzle nozzle = new Nozzle(entranceArea, throatArea, exitArea);

        System.out.println("Enter Propellant Name (e.g., APCP): ");
        String name = scan.nextLine().trim();

        System.out.println("Enter Propellant Burning Area (m^2, e.g., 4.5): ");
        double burningArea = Double.parseDouble(scan.nextLine());

        System.out.println("Enter Propellant Density (kg/m^3, e.g., 1841): ");
        double propellantDensity = Double.parseDouble(scan.nextLine());

        System.out.println("Enter Propellant Burn Rate Coefficient (m/s per Pa^n, e.g., 1.0069e-4): ");
        double burnRateCoefficient = Double.parseDouble(scan.nextLine());

        System.out.println("Enter Propellant Pressure Exponent (n, e.g., 0.319): ");
        double pressureExponent = Double.parseDouble(scan.nextLine());

        System.out.println("Enter Propellant Specific Heat Ratio (Gamma, e.g., 1.133): ");
        double specificHeatRatio = Double.parseDouble(scan.nextLine());

        System.out.println("Enter Propellant Flame Temperature (K, e.g., 1720): ");
        double flameTemperature = Double.parseDouble(scan.nextLine());

        System.out.println("Enter Propellant Gas Constant (J/(kg*K), e.g., 208.59): ");
        double gasConstant = Double.parseDouble(scan.nextLine());

        Propellant propellant = new Propellant(name, burningArea, propellantDensity, burnRateCoefficient,
                pressureExponent, specificHeatRatio, flameTemperature, gasConstant);

        System.out.print("Enter Ambient Pressure (Pa, e.g., 101325): ");
        double ambientPressure = Double.parseDouble(scan.nextLine());

        Prelim prelim = new Prelim(id, propellant, nozzle, ambientPressure);
        System.out.println();
        prelim.getEstimation().calcPrelim();
        prelim.getEstimation().calcFinal();

        db.addPrelim(prelim);
        System.out.println("\nSimulation completed successfully and added to the database!");

    }
    catch (NumberFormatException e) {
            System.out.println("Error: Invalid input format. Please enter numeric values where required.");
        } 
    catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
        // C: Function has not been made yet
        // Prelim result = calculator.runSimGetResult(id, entranceArea, throatArea,
        // exitArea);
        // db.addPrelim(result);
    }

    public void displaySimResults() {
        System.out.println("\n--- PREVIOUS FUEL SIMULATION RESULTS ---");
        if (db.getPrelimStates().isEmpty()) {
            System.out.println("No previous simulation records found.");
            return;
        }

        System.out.println("\n--- PRELIM ---");
        for (Prelim p : db.getPrelimStates()) {
            p.printResults();
        }

        System.out.println("\n--- FINAL ---");
        for (Final f : db.getFinalStates()) {
            System.out.printf(
                    "ID: %d | State 1: %.2f | State 2: %.2f | State 3: %.2f | State 4: %.2f | State 5: %.2f \n",
                    f.getId(), f.getStateOne(), f.getStateTwo(), f.getStateThree(), f.getStateFour(), f.getStateFive());
        }

        System.out.println();
    }

    public void saveInfo(Scanner scan) {
        String fileName;
        System.out.print(
                "Enter the file name you would like to save the information to (make sure to include .csv at the end): ");
        fileName = scan.nextLine();
        try {
            PrintWriter writer = new PrintWriter(fileName);
            // id,Prelim,stage,area,pressure,totalPressure,temperature,mach,velocity,thrust,massFlow,isp
            for (Prelim p : db.getPrelimStates()) {
                FlowState[] states = p.getFlowStates();
                double[] areas = p.getStageAreas();
                for (int i = 0; i < states.length; i++) {
                    FlowState f = states[i];
                    String row = p.getId() + ",Prelim," + f.getStageName() + "," + areas[i] + ","
                            + f.getPressure() + "," + f.getTotalPressure() + "," + f.getTemperature() + ","
                            + f.getMachNumber() + "," + f.getVelocity() + ",";
                    ThrustData t = p.findThrust(f.getStageName());
                    if (t != null) {
                        row += t.getThrustForce() + "," + t.getMassFlowRate() + "," + t.getIsp();
                    } else {
                        row += ",,";
                    }
                    writer.println(row);
                }
            }
            for (Final f : db.getFinalStates()) {
                writer.println(f.getId() + ",Final," + f.getStateOne() + "," + f.getStateTwo() + ","
                        + f.getStateThree() + "," + f.getStateFour() + "," + f.getStateFive());
            }
            writer.close();
            System.out.println("Database saved to file!");
        } catch (FileNotFoundException e) {
            System.out.println("Error saving file.");
            return;
        }
    }

       public boolean loadWordsFromFile(String filename) {
        try {
            // AI assisted in creation of parts of this function
            Scanner fileHandle = new Scanner(new File(filename));
            // One Prelim is saved as several rows (one per stage), so first group the
            // rows by simulation ID
            Map<Integer, List<String[]>> prelimRows = new LinkedHashMap<>();

            while (fileHandle.hasNextLine()) {
                String line = fileHandle.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }

                String[] parts = line.split(",", -1); // -1 keeps the empty thrust columns
                int id = Integer.parseInt(parts[0].trim());
                String type = parts[1].trim();

                if (type.equalsIgnoreCase("Prelim")) {
                    if (!prelimRows.containsKey(id)) {
                        prelimRows.put(id, new ArrayList<>());
                    }
                    prelimRows.get(id).add(parts);
            //AI Help Ends here
                } else if (type.equalsIgnoreCase("Final")) {
                    double stateOne = Double.parseDouble(parts[2].trim());
                    double stateTwo = Double.parseDouble(parts[3].trim());
                    double stateThree = Double.parseDouble(parts[4].trim());
                    double stateFour = Double.parseDouble(parts[5].trim());
                    double stateFive = Double.parseDouble(parts[6].trim());
                    db.addFinal(new Final(id, stateOne, stateTwo, stateThree, stateFour, stateFive));
                }
            }
            fileHandle.close();

            // Then turn each group of rows into one Prelim
            for (int id : prelimRows.keySet()) {
                db.addPrelim(buildPrelim(id, prelimRows.get(id)));
            }
            return true;

        } catch (FileNotFoundException e) {
            System.out.println(e.getMessage());
            return false;
        }
    }

    //builds the prelim from the csv
    private Prelim buildPrelim(int id, List<String[]> rows) {
        FlowState[] states = new FlowState[rows.size()];
        double[] areas = new double[rows.size()];
        List<ThrustData> thrust = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            String[] p = rows.get(i);
            areas[i] = num(p[3]);
            states[i] = new FlowState(p[2], num(p[4]), num(p[6]), num(p[7]), num(p[8]), num(p[5]));
            if (!p[9].isEmpty()) { // empty thrust column = no thrust at this stage
                thrust.add(new ThrustData(p[2], num(p[9]), num(p[4]), num(p[10]), num(p[11])));
            }
        }
        return new Prelim(id, states, areas, thrust.toArray(new ThrustData[0]));
    }

    private double num(String s) {
        return Double.parseDouble(s.trim());
    }
    public void exitProgram(Scanner scan) {
        saveInfo(scan);
        System.out.println("This program has now concluded. All data has been uploaded.");
    }
}
