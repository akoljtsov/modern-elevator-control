package classes;

import enums.Direction;
import enums.ElevatorStatus;
import enums.FloorNumber;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.text.Text;
import javafx.util.Duration;

public class Elevator {

    private static final double SPEED_PER_FLOOR_MS = 1000;
    private static final double DOOR_OPEN_TIME_MS = 7000;

    private final Pane shaftPane;
    private final Group cabinGroup;
    private final Text statusText;
    private final Node cabinVisual;
    private final ElevatorUI ui;
    private final ElevatorSystem elevatorSystem;

    private final String name;
    private FloorNumber currentFloor;
    private ElevatorStatus status;
    private final Sensor sensor;
    private boolean isDoorOpen;

    // Таймери, які можна перервати
    private PauseTransition currentDoorTimer;
    private TranslateTransition currentMoveAnimation;
    private CallRequest currentJob;

    public Elevator(String name, Pane shaftPane, Group cabinGroup, ElevatorUI ui, ElevatorSystem system) {
        this.name = name;
        this.shaftPane = shaftPane;
        this.cabinGroup = cabinGroup;
        this.ui = ui;
        this.elevatorSystem = system;
        this.cabinVisual = cabinGroup.getChildren().get(0);
        this.statusText = (Text) cabinGroup.getChildren().get(1);
        this.sensor = new Sensor();
        this.currentFloor = FloorNumber.FLOOR1;
        this.status = ElevatorStatus.IDLE;
        this.isDoorOpen = false;

        // Позиція (встановлюється один раз при запуску)
        updatePositionOnResize();
        updateStatusText();
    }

    // --- Getters ---
    public String getName() { return name; }
    public FloorNumber getCurrentFloor() { return currentFloor; }
    public ElevatorStatus getStatus() { return status; }
    public ElevatorUI getUi() { return ui; }
    public Pane getShaftPane() { return shaftPane; }
    public CallRequest getCurrentJob() { return currentJob; }
    @Override public String toString() { return name; }

    public void updatePositionOnResize() {
        if (status == ElevatorStatus.MOVING) {
            // Якщо ліфт рухається, нехай анімація завершиться
            return;
        }
        double shaftHeight = shaftPane.getHeight();
        if (shaftHeight <= 0) return;

        double dynamicFloorHeight = shaftHeight / FloorNumber.values().length;
        double dynamicCabinHeight = dynamicFloorHeight - 4;
        ((Region)cabinVisual).setPrefHeight(dynamicCabinHeight);

        int currentFloorIndex = (FloorNumber.values().length - 1) - currentFloor.ordinal();
        double targetY = (currentFloorIndex * dynamicFloorHeight) + 2;

        // --- !!! КРИТИЧНЕ ВИПРАВЛЕННЯ ПОЗИЦІЇ !!! ---
        // Встановлюємо TranslateY (відносний зсув)
        cabinGroup.setTranslateY(targetY);
        // ------------------------------------------
        updateStatusText();
    }

    // --- ЛОГІКА ВИКЛИКІВ ---

    /**
     * <--- ЗМІНА: Логіка переривання ---
     */
    public void assignJob(CallRequest call) {
        // 1. Якщо ліфт рухається
        if (status == ElevatorStatus.MOVING) {
            // TODO: Додати логіку "підібрати по дорозі"
            ui.log(name + " is MOVING. Call " + call + " ignored for now.");
            return;
        }

        // 2. Якщо ліфт ВЖЕ на цьому поверсі (двері відчинені або зачинені)
        if (call.getFloor() == currentFloor) {
            if (currentDoorTimer != null) {
                currentDoorTimer.stop(); // Зупиняємо поточний таймер (відкриття/закриття)
                currentDoorTimer = null;
            }
            // (Ваш запит "нажав перепутав 14 він повинен закрити потім відкрити")
            // Це реалізує "перезапуск" таймера
            ui.log(name + " re-called at " + currentFloor + ". Resetting door timer.");
            openAndCloseDoors(call.getFloor());
            return;
        }

        // 3. Якщо ліфт стоїть (IDLE) або двері відчинені (DOORS_OPEN), але викликали ІНШИЙ поверх
        if (status == ElevatorStatus.DOORS_OPEN) {
            if (currentDoorTimer != null) {
                currentDoorTimer.stop();
                currentDoorTimer = null;
            }
            // (Ваш запит "якщо я вибрав інший поверх поїхати туди")
            // Спочатку закриваємо двері, ПОТІМ їдемо
            ui.log(name + " received new job. Closing doors at " + currentFloor);
            closeDoorsAfterDelay(() -> runMoveAnimation(call.getFloor(), () -> openAndCloseDoors(call.getFloor())));
            return;
        }

        // 4. Якщо ліфт просто стоїть (IDLE)
        if (status == ElevatorStatus.IDLE) {
            runMoveAnimation(call.getFloor(), () -> openAndCloseDoors(call.getFloor()));
        }
    }

    public void manualGoToFloor(FloorNumber targetFloor) {
        CallRequest manualCall = new CallRequest(targetFloor);
        // Ручне керування має вищий пріоритет і може переривати

        if (status == ElevatorStatus.MOVING) {
            if (currentMoveAnimation != null) {
                currentMoveAnimation.stop(); // Зупиняємо анімацію
            }
        }
        if (status == ElevatorStatus.DOORS_OPEN) {
            if (currentDoorTimer != null) {
                currentDoorTimer.stop();
            }
        }

        if (currentFloor == targetFloor) {
            openAndCloseDoors(targetFloor); // Просто відкрити двері
            return;
        }

        // Закриваємо двері (якщо відкриті) і їдемо
        closeDoorsAfterDelay(() -> runMoveAnimation(targetFloor, () -> {
            status = ElevatorStatus.IDLE;
            updateStatusText();
            ui.log(name + " ARRIVED at " + targetFloor.name() + " (Manual)");
            elevatorSystem.elevatorBecameIdle(this);
        }));
    }

    // (manualOpenDoors та manualCloseDoors залишаються без змін)
    public void manualOpenDoors() {
        if (status == ElevatorStatus.MOVING) return;
        if(currentDoorTimer != null) currentDoorTimer.stop();
        isDoorOpen = true;
        status = ElevatorStatus.DOORS_OPEN;
        updateStatusText();
        ui.log(name + " doors OPENING (Manual)");
    }

    public void manualCloseDoors() {
        if (status == ElevatorStatus.MOVING) return;
        if(currentDoorTimer != null) currentDoorTimer.stop();
        if (sensor.isObstacleDetected()) {
            ui.log(name + " OBSTACLE detected! Cannot close doors. (Manual)");
            playObstacleAlarm();
            return;
        }
        isDoorOpen = false;
        status = ElevatorStatus.IDLE;
        updateStatusText();
        ui.log(name + " doors CLOSING (Manual)");
        elevatorSystem.elevatorBecameIdle(this);
    }


    // --- ОСНОВНА ЛОГІКА РУХУ ТА ДВЕРЕЙ ---

    private void runMoveAnimation(FloorNumber targetFloor, Runnable onArrival) {
        currentJob = new CallRequest(targetFloor); // Запам'ятовуємо роботу
        status = ElevatorStatus.MOVING;
        ui.log(name + " starting move from " + currentFloor.name() + " to " + targetFloor.name());
        updateStatusText("...");

        double shaftHeight = shaftPane.getHeight();
        int numFloors = FloorNumber.values().length;
        double dynamicFloorHeight = shaftHeight / numFloors;
        double dynamicCabinHeight = dynamicFloorHeight - 4;
        ((Region)cabinVisual).setPrefHeight(dynamicCabinHeight);

        int targetFloorIndex = (numFloors - 1) - targetFloor.ordinal();
        double targetY = (targetFloorIndex * dynamicFloorHeight) + 2;

        Duration duration = Duration.millis(
                Math.abs(currentFloor.ordinal() - targetFloor.ordinal()) * SPEED_PER_FLOOR_MS
        );

        TranslateTransition tt = new TranslateTransition(duration, cabinGroup);

        // --- !!! КРИТИЧНЕ ВИПРАВЛЕННЯ АНІМАЦІЇ !!! ---
        // setLayoutY(0) - базове положення
        // setTranslateY(targetY) - цільове положення (абсолютне)
        // Поточна позиція - cabinGroup.getTranslateY()
        tt.setToY(targetY); // Встановлюємо абсолютну цільову Y
        // ------------------------------------------

        tt.setOnFinished(event -> {
            currentFloor = targetFloor;
            currentMoveAnimation = null;
            currentJob = null; // Робота виконана
            onArrival.run();
        });

        currentMoveAnimation = tt;
        tt.play();
    }

    private void openAndCloseDoors(FloorNumber floor) {
        status = ElevatorStatus.DOORS_OPEN;
        isDoorOpen = true;
        updateStatusText();
        ui.log(name + " doors OPENING at " + floor.name());
        ui.clearCallButton(floor); // "Гасимо" кнопку виклику

        PauseTransition openDelay = new PauseTransition(Duration.millis(DOOR_OPEN_TIME_MS));
        openDelay.setOnFinished(e -> {
            currentDoorTimer = null;
            closeDoorsAfterDelay(null); // Просто закрити
        });
        currentDoorTimer = openDelay;
        openDelay.play();
    }

    /**
     * <--- ЗМІНА: Тепер приймає Runnable "що зробити ПІСЛЯ закриття" ---
     */
    private void closeDoorsAfterDelay(Runnable onClosed) {
        if (sensor.isObstacleDetected()) {
            ui.log(name + " OBSTACLE detected! Doors cannot close. Retrying...");
            playObstacleAlarm();
            PauseTransition retryDelay = new PauseTransition(Duration.millis(DOOR_OPEN_TIME_MS));
            retryDelay.setOnFinished(e -> {
                currentDoorTimer = null;
                closeDoorsAfterDelay(onClosed); // Спробувати знову з тією ж задачею
            });
            currentDoorTimer = retryDelay;
            retryDelay.play();
            return;
        }

        ui.log(name + " doors CLOSING at " + currentFloor.name());
        isDoorOpen = false;

        PauseTransition closeDelay = new PauseTransition(Duration.millis(DOOR_OPEN_TIME_MS));
        closeDelay.setOnFinished(e -> {
            currentDoorTimer = null;
            status = ElevatorStatus.IDLE;
            updateStatusText();
            ui.log(name + " is READY at " + currentFloor.name());

            if (onClosed != null) {
                onClosed.run(); // Виконуємо наступну дію (напр. рух)
            } else {
                elevatorSystem.elevatorBecameIdle(this); // Повідомляємо, що вільні
            }
        });
        currentDoorTimer = closeDelay;
        closeDelay.play();
    }


    private void playObstacleAlarm() {
        Platform.runLater(() -> {
            cabinVisual.getStyleClass().add("cabin-alarm");
            PauseTransition flash = new PauseTransition(Duration.millis(500));
            flash.setOnFinished(e -> cabinVisual.getStyleClass().remove("cabin-alarm"));
            flash.play();
        });
    }

    private void updateStatusText() {
        updateStatusText(currentFloor.name().replace("FLOOR", "F"));
    }

    private void updateStatusText(String floorText) {
        String elevatorNum = name.substring(name.length() - 1);
        String statusTextStr;

        if (status == ElevatorStatus.MOVING && floorText.equals("...")) {
            statusTextStr = "E" + elevatorNum + " | " + "MOVING" + " | " + status.name();
        } else {
            statusTextStr = "E" + elevatorNum + " | " + floorText + " | " + status.name();
        }

        statusText.setText(statusTextStr);

        double cabinHeight = ((Region)cabinVisual).getPrefHeight();
        if (cabinHeight <= 0) {
            cabinHeight = shaftPane.getHeight() / FloorNumber.values().length;
            if (cabinHeight <= 0) cabinHeight = 50;
        }

        double textWidth = statusText.getLayoutBounds().getWidth();
        double cabinWidth = ((Region)cabinVisual).getPrefWidth();

        statusText.setX((cabinWidth - textWidth) / 2.0);
        statusText.setY((cabinHeight / 2.0) + 5);
    }
}