package classes;

import enums.Direction; // Make sure this import exists
import enums.FloorNumber;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.shape.Line; // Make sure this import exists
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ElevatorUI extends Application {

    private static final int NUM_ELEVATORS = 3;
    private static final int NUM_FLOORS = FloorNumber.values().length;
    private static final int FLOOR_HEIGHT = 60;
    private static final int SHAFT_WIDTH = 100;
    private static final int CABIN_WIDTH = 80;
    private static final int CABIN_HEIGHT = FLOOR_HEIGHT - 4;

    private ElevatorSystem elevatorSystem;
    private List<Elevator> elevatorsList = new ArrayList<>();
    private VBox logContainer;
    private ScrollPane logScrollPane;
    private Map<FloorNumber, Button> callButtons = new HashMap<>();

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        primaryStage.setTitle("Elevator Simulation | Developed by Anton Koltsov");

        BorderPane root = new BorderPane();
        root.getStyleClass().add("root-pane");

        HBox shaftsContainer = createShaftsVisual();
        ScrollPane shaftScrollPane = new ScrollPane(shaftsContainer);
        shaftScrollPane.setFitToWidth(false);
        shaftScrollPane.setFitToHeight(true);
        shaftScrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        shaftScrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        shaftScrollPane.getStyleClass().add("scroll-pane");
        root.setCenter(shaftScrollPane);

        VBox controlPanel = createControlPanel();
        ScrollPane controlScrollPane = new ScrollPane(controlPanel);
        controlScrollPane.setFitToWidth(true);
        controlScrollPane.setFitToHeight(true);
        controlScrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        controlScrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        controlScrollPane.getStyleClass().add("scroll-pane");
        root.setRight(controlScrollPane);

        BorderPane logPanel = createLogPanel();
        root.setBottom(logPanel);

        initializeElevatorSystem(shaftsContainer);

        Scene scene = new Scene(root, 1280, 800);

        try {
            String cssPath = getClass().getResource("/style.css").toExternalForm();
            scene.getStylesheets().add(cssPath);
        } catch (Exception e) {
            System.err.println("Помилка: Не вдалося завантажити style.css. Переконайтеся, що він у 'src'");
        }

        primaryStage.setScene(scene);
        primaryStage.setMaximized(true);
        primaryStage.show();

        Platform.runLater(() -> {
            for(Elevator elevator : elevatorsList) {
                elevator.updatePositionOnResize();
            }
        });
    }

    /**
     * <--- ЗМІНА: Закоментовано малювання ліній поверхів ---
     */
    private HBox createShaftsVisual() {
        HBox shaftsContainer = new HBox(20);
        shaftsContainer.setPadding(new Insets(20));
        shaftsContainer.getStyleClass().add("shafts-container");
        double shaftHeight = NUM_FLOORS * FLOOR_HEIGHT;

        VBox floorLabelsBox = new VBox(0);
        floorLabelsBox.setPrefHeight(shaftHeight);
        floorLabelsBox.getStyleClass().add("floor-labels-container");
        for (int j = 0; j < NUM_FLOORS; j++) {
            int floorNum = NUM_FLOORS - j;
            Label floorLabel = new Label("F" + floorNum);
            floorLabel.getStyleClass().add("floor-label-shaft");
            VBox labelContainer = new VBox(floorLabel);
            labelContainer.setPrefHeight(FLOOR_HEIGHT);
            labelContainer.setAlignment(Pos.CENTER);
            floorLabelsBox.getChildren().add(labelContainer);
        }
        shaftsContainer.getChildren().add(floorLabelsBox);

        for (int i = 0; i < NUM_ELEVATORS; i++) {
            Pane shaftPane = new Pane();
            shaftPane.setPrefSize(SHAFT_WIDTH, shaftHeight);

            // 1. Секції поверхів (фон) - МАЛЮЄМО ПЕРШИМИ
            for (int j = 0; j < NUM_FLOORS; j++) {
                Rectangle floorSection = new Rectangle(0, j * FLOOR_HEIGHT, SHAFT_WIDTH, FLOOR_HEIGHT);
                floorSection.getStyleClass().add("floor-section");
                // Стилі .floor-section-even та .floor-section-odd залишаються для фону
                if (j % 2 == 0) {
                    floorSection.getStyleClass().add("floor-section-even");
                } else {
                    floorSection.getStyleClass().add("floor-section-odd");
                }
                shaftPane.getChildren().add(floorSection);
            }

            // --- 2. ПРИБРАЛИ МАЛЮВАННЯ ЛІНІЙ ---
//            for (int j = 0; j <= NUM_FLOORS; j++) {
//                double y = j * FLOOR_HEIGHT;
//                Line floorLine = new Line(0, y, SHAFT_WIDTH, y);
//                floorLine.getStyleClass().add("floor-line");
//                shaftPane.getChildren().add(floorLine);
//            }
            // ------------------------------------

            // 3. Кабіна - МАЛЮЄМО ОСТАННЬОЮ (поверх фону)
            Pane cabinVisual = createCabinVisualNode(CABIN_WIDTH);
            cabinVisual.setPrefHeight(CABIN_HEIGHT);
            Text statusText = new Text("E" + (i+1) + " | F1 | IDLE");
            statusText.getStyleClass().add("cabin-status-text");

            Group cabinGroup = new Group(cabinVisual, statusText);
            cabinGroup.setId("cabin-group-" + i);
            cabinGroup.setLayoutX((SHAFT_WIDTH - CABIN_WIDTH) / 2.0);
            cabinGroup.setLayoutY(0);
            shaftPane.getChildren().add(cabinGroup);

            // 4. Заголовок
            Label title = new Label("ELEVATOR " + (i + 1));
            title.getStyleClass().add("shaft-title");
            title.setPrefWidth(SHAFT_WIDTH);
            title.setAlignment(Pos.CENTER);

            VBox shaftWithTitle = new VBox(5, title, shaftPane);
            shaftWithTitle.setAlignment(Pos.TOP_CENTER);
            shaftsContainer.getChildren().add(shaftWithTitle);
        }
        return shaftsContainer;
    }

    // Решта методів ElevatorUI без змін...
    private Pane createCabinVisualNode(double cabinWidth) {
        Pane cabinPane = new Pane();
        cabinPane.setPrefWidth(cabinWidth);
        Rectangle base = new Rectangle(0, 0, cabinWidth, 0);
        base.getStyleClass().add("cabin-base");
        base.heightProperty().bind(cabinPane.prefHeightProperty());
        Rectangle doorLeft = new Rectangle(0, 0, cabinWidth / 2.0 - 1, 0);
        doorLeft.getStyleClass().add("cabin-door-left");
        doorLeft.heightProperty().bind(cabinPane.prefHeightProperty());
        Rectangle doorRight = new Rectangle(cabinWidth / 2.0 + 1, 0, cabinWidth / 2.0 - 1, 0);
        doorRight.getStyleClass().add("cabin-door-right");
        doorRight.heightProperty().bind(cabinPane.prefHeightProperty());
        cabinPane.getChildren().addAll(base, doorLeft, doorRight);
        cabinPane.getStyleClass().add("cabin-visual-pane");
        return cabinPane;
    }

    private VBox createControlPanel() {
        VBox controlPanel = new VBox(20);
        controlPanel.setPadding(new Insets(20));
        controlPanel.getStyleClass().add("control-panel");
        controlPanel.setPrefWidth(270);

        Label manualTitle = new Label("MANUAL OVERRIDE");
        manualTitle.getStyleClass().add("panel-title");
        ComboBox<Elevator> elevatorSelector = new ComboBox<>();
        elevatorSelector.setPromptText("Select Elevator");
        elevatorSelector.setMaxWidth(Double.MAX_VALUE);
        ComboBox<FloorNumber> floorSelector = new ComboBox<>();
        floorSelector.getItems().addAll(FloorNumber.values());
        floorSelector.setPromptText("Select Floor");
        floorSelector.setMaxWidth(Double.MAX_VALUE);
        Button sendButton = new Button("Send Elevator");
        sendButton.setMaxWidth(Double.MAX_VALUE);
        sendButton.getStyleClass().add("manual-button-send");
        HBox doorButtonsBox = new HBox(10);
        Button openButton = new Button("Open Door");
        Button closeButton = new Button("Close Door");
        openButton.setMaxWidth(Double.MAX_VALUE);
        closeButton.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(openButton, Priority.ALWAYS);
        HBox.setHgrow(closeButton, Priority.ALWAYS);
        doorButtonsBox.getChildren().addAll(openButton, closeButton);

        sendButton.setOnAction(e -> {
            Elevator elevator = elevatorSelector.getValue();
            FloorNumber floor = floorSelector.getValue();
            if (elevator != null && floor != null) {
                log("MANUAL: Sending " + elevator.getName() + " to " + floor.name());
                elevator.manualGoToFloor(floor);
            }
        });
        openButton.setOnAction(e -> {
            Elevator elevator = elevatorSelector.getValue();
            if (elevator != null) {
                log("MANUAL: Forcing " + elevator.getName() + " doors OPEN");
                elevator.manualOpenDoors();
            }
        });
        closeButton.setOnAction(e -> {
            Elevator elevator = elevatorSelector.getValue();
            if (elevator != null) {
                log("MANUAL: Forcing " + elevator.getName() + " doors CLOSE");
                elevator.manualCloseDoors();
            }
        });

        Label callTitle = new Label("CALL PANEL");
        callTitle.getStyleClass().add("panel-title");
        GridPane buttonsGrid = new GridPane();
        buttonsGrid.setHgap(10);
        buttonsGrid.setVgap(10);
        buttonsGrid.setAlignment(Pos.TOP_CENTER);

        for (int i = 0; i < NUM_FLOORS; i++) {
            int floorIndex = NUM_FLOORS - 1 - i;
            FloorNumber floor = FloorNumber.values()[floorIndex];
            Button callButton = new Button("F" + (floorIndex + 1));
            callButton.getStyleClass().add("call-button-single");
            callButton.setMaxWidth(Double.MAX_VALUE);
            addCallHandler(callButton, floor);
            buttonsGrid.add(callButton, i % 3, i / 3);
            GridPane.setHgrow(callButton, Priority.ALWAYS);
        }

        controlPanel.getChildren().addAll(
                manualTitle,
                elevatorSelector,
                floorSelector,
                sendButton,
                doorButtonsBox,
                new Separator(javafx.geometry.Orientation.HORIZONTAL),
                callTitle,
                buttonsGrid
        );
        elevatorSelector.setItems(FXCollections.observableList(elevatorsList));
        return controlPanel;
    }

    private void addCallHandler(Button button, FloorNumber floor) {
        callButtons.put(floor, button);
        button.setOnAction(e -> {
            log("Call button pressed for " + floor.name());
            button.getStyleClass().add("call-button-active");
            elevatorSystem.requestElevator(floor);
        });
    }

    private BorderPane createLogPanel() {
        BorderPane logPanel = new BorderPane();
        logPanel.getStyleClass().add("log-panel");
        logPanel.setPadding(new Insets(10));
        Label title = new Label("SYSTEM LOG");
        title.getStyleClass().add("log-title");
        logPanel.setTop(title);
        BorderPane.setAlignment(title, Pos.CENTER_LEFT);
        logContainer = new VBox(5);
        logContainer.setPadding(new Insets(5));
        logScrollPane = new ScrollPane(logContainer);
        logScrollPane.setFitToWidth(true);
        logScrollPane.setPrefHeight(150);
        logScrollPane.getStyleClass().add("log-scroll-pane");
        logContainer.heightProperty().addListener((obs, oldVal, newVal) -> {
            logScrollPane.setVvalue(1.0);
        });
        logPanel.setCenter(logScrollPane);
        return logPanel;
    }

    private void initializeElevatorSystem(HBox shaftsContainer) {
        this.elevatorSystem = ElevatorSystem.getInstance(elevatorsList);
        for (int i = 0; i < NUM_ELEVATORS; i++) {
            Group cabinGroup = (Group) shaftsContainer.lookup("#cabin-group-" + i);
            Elevator elevator = new Elevator(
                    "Elevator " + (i + 1),
                    (Pane) cabinGroup.getParent(),
                    cabinGroup,
                    this,
                    this.elevatorSystem
            );
            elevatorsList.add(elevator);
        }
    }

    public void log(String message) {
        Platform.runLater(() -> {
            Text logEntry = new Text(message);
            logEntry.getStyleClass().add("log-text");
            logContainer.getChildren().add(logEntry);
            if (logContainer.getChildren().size() > 100) {
                logContainer.getChildren().remove(0);
            }
        });
    }

    public void clearCallButton(FloorNumber floor) {
        Platform.runLater(() -> {
            Button button = callButtons.get(floor);
            if (button != null) {
                button.getStyleClass().remove("call-button-active");
            }
        });
    }
}