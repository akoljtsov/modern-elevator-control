package classes;

/**
 * Відновлений клас Sensor з вашого коду.
 *
 */
public class Sensor {

    // Симулюємо перешкоду в 10% випадків
    public boolean isObstacleDetected() {
        // [cite: 141]
        boolean obstacle = Math.random() < 0.1;
        return obstacle;
    }

    // Інші методи з вашого коду (поки не використовуються)
    public boolean isPassengerDetected() {
        // [cite: 143]
        return false;
    }
}