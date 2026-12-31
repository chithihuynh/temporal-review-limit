import io.temporal.activity.ActivityInterface;

@ActivityInterface
public interface OrderActivities {
    int getTotal(String order);

    void reviewOrder(String order);

    void chargeCard(String order);

    void shipOrder(String order);
}
