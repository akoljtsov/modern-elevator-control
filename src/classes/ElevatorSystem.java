package classes;

import enums.ElevatorStatus;
import enums.FloorNumber;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Singleton. Керує всіма ліфтами та загальною чергою викликів.
 */
public class ElevatorSystem {
    private static ElevatorSystem instance;
    private final List<Elevator> elevators;
    private final List<CallRequest> callQueue = new CopyOnWriteArrayList<>();

    private ElevatorSystem(List<Elevator> elevators) {
        this.elevators = elevators;
    }

    public static ElevatorSystem getInstance(List<Elevator> elevators) {
        if (instance == null) {
            instance = new ElevatorSystem(elevators);
        }
        return instance;
    }

    /**
     * Головний метод, який викликає UI (з однією кнопкою).
     */
    public void requestElevator(FloorNumber floor) {
        CallRequest newCall = new CallRequest(floor);

        // Перевірка, чи не обслуговується цей виклик ВЖЕ ЗАРАЗ
        for (Elevator elevator : elevators) {
            if (elevator.getCurrentJob() != null && elevator.getCurrentJob().equals(newCall)) {
                // Якщо ліфт вже їде на цей поверх, ігноруємо
                // АБО якщо він на цьому поверсі і двері відчинені:
                if (elevator.getStatus() == ElevatorStatus.DOORS_OPEN && elevator.getCurrentFloor() == floor) {
                    elevator.assignJob(newCall); // Посилаємо сигнал "натиснуто знову"
                    return;
                }
            }
        }

        if (callQueue.contains(newCall)) {
            elevators.get(0).getUi().log("SYSTEM: Call " + newCall + " is already in queue.");
            return;
        }

        callQueue.add(newCall);
        elevators.get(0).getUi().log("SYSTEM: Added " + newCall + " to queue.");

        // Намагаємося негайно знайти ВІЛЬНИЙ ліфт
        Optional<Elevator> bestIdleElevator = findBestIdleElevator(floor);

        if (bestIdleElevator.isPresent()) {
            Elevator elevator = bestIdleElevator.get();
            callQueue.remove(newCall);
            elevator.assignJob(newCall);
        }
    }

    /**
     * Цей метод викликає ліфт, коли він стає IDLE (вільним).
     */
    public void elevatorBecameIdle(Elevator elevator) {
        if (callQueue.isEmpty()) {
            return;
        }

        // Знаходимо найближчий виклик у черзі до цього ліфта
        CallRequest closestCall = null;
        int minDistance = Integer.MAX_VALUE;

        for (CallRequest call : callQueue) {
            int distance = Math.abs(elevator.getCurrentFloor().ordinal() - call.getFloor().ordinal());
            if (distance < minDistance) {
                minDistance = distance;
                closestCall = call;
            }
        }

        if (closestCall != null) {
            callQueue.remove(closestCall);
            elevator.assignJob(closestCall);
        }
    }

    /**
     * Знаходить НАЙБЛИЖЧИЙ ВІЛЬНИЙ ліфт.
     */
    private Optional<Elevator> findBestIdleElevator(FloorNumber targetFloor) {
        Elevator bestChoice = null;
        int minDistance = Integer.MAX_VALUE;

        for (Elevator elevator : elevators) {
            if (elevator.getStatus() == ElevatorStatus.IDLE) {
                int distance = Math.abs(elevator.getCurrentFloor().ordinal() - targetFloor.ordinal());
                if (distance < minDistance) {
                    minDistance = distance;
                    bestChoice = elevator;
                }
            }
        }
        return Optional.ofNullable(bestChoice);
    }
}