import io.temporal.activity.ActivityOptions;
import io.temporal.workflow.Workflow;
import java.time.Duration;

public class OrderWorkflowImpl implements OrderWorkflow {

    private final OrderActivities activities = Workflow.newActivityStub(
            OrderActivities.class,
            ActivityOptions.newBuilder()
                    .setStartToCloseTimeout(Duration.ofSeconds(10))
                    .build());

    private boolean inStock = false;

    static boolean needsReview(int amount) {
        return amount > 1000; // STEP 2: change 1000 to 500
    }

    @Override
    public void processOrder(String order) {
        int amount = activities.getTotal(order);
        if (needsReview(amount)) {
            activities.reviewOrder(order);
        }
        activities.chargeCard(order);
        Workflow.await(() -> inStock); // can wait for days
        activities.shipOrder(order);
    }

    @Override
    public void markInStock() {
        inStock = true;
    }
}
