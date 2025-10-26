package classes;

import enums.FloorNumber;
import java.util.Objects;

/**
 * Об'єкт, що представляє один виклик у загальній черзі.
 * (Спрощена версія, без напрямку)
 */
public class CallRequest {
    private final FloorNumber floor;

    public CallRequest(FloorNumber floor) {
        this.floor = floor;
    }

    public FloorNumber getFloor() {
        return floor;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CallRequest that = (CallRequest) o;
        return floor == that.floor;
    }

    @Override
    public int hashCode() {
        return Objects.hash(floor);
    }

    @Override
    public String toString() {
        return "Call(Floor=" + floor.name() + ")";
    }
}