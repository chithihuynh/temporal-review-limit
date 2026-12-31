import io.temporal.api.enums.v1.EventType;
import io.temporal.api.enums.v1.WorkflowIdConflictPolicy;
import io.temporal.api.history.v1.HistoryEvent;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowOptions;
import io.temporal.serviceclient.WorkflowServiceStubs;
import io.temporal.worker.Worker;
import io.temporal.worker.WorkerFactory;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** "start" charges three orders and stops the worker. "restart" brings the worker back. */
public class Main {
    private static final String TASK_QUEUE = "orders";
    private static final String[] ORDERS = {"order-200", "order-700", "order-1500"};

    public static void main(String[] args) throws Exception {
        String mode = args.length == 1 ? args[0] : "";
        if (!mode.equals("start") && !mode.equals("restart")) {
            System.out.println("Use \"start\" or \"restart\". See README.md.");
            System.exit(1);
        }

        WorkflowClient client = WorkflowClient.newInstance(WorkflowServiceStubs.newLocalServiceStubs());
        WorkerFactory factory = WorkerFactory.newInstance(client);
        Worker worker = factory.newWorker(TASK_QUEUE);
        worker.registerWorkflowImplementationTypes(OrderWorkflowImpl.class);
        worker.registerActivitiesImplementations(new OrderActivitiesImpl());
        factory.start();

        System.out.println("\nDoes a $700 order need review? " + OrderWorkflowImpl.needsReview(700));
        if (mode.equals("start")) {
            startOrders(client);
        } else {
            finishOrders(client);
        }

        factory.shutdown();
        factory.awaitTermination(5, TimeUnit.SECONDS);
        System.exit(0);
    }

    private static void startOrders(WorkflowClient client) throws Exception {
        System.out.println("Starting three orders...");
        for (String order : ORDERS) {
            OrderWorkflow workflow = client.newWorkflowStub(
                    OrderWorkflow.class,
                    WorkflowOptions.newBuilder()
                            .setTaskQueue(TASK_QUEUE)
                            .setWorkflowId(order)
                            // Lets you run "start" again to begin fresh.
                            .setWorkflowIdConflictPolicy(
                                    WorkflowIdConflictPolicy.WORKFLOW_ID_CONFLICT_POLICY_TERMINATE_EXISTING)
                            .build());
            WorkflowClient.start(workflow::processOrder, order);
        }
        for (String order : ORDERS) {
            while (!isWaitingForStock(client, order)) {
                Thread.sleep(200);
            }
        }
        System.out.println("All three are charged and waiting for stock. The worker is stopping.");
        System.out.println("Next: change 1000 to 500 in OrderWorkflowImpl.java, then run \"restart\".");
    }

    private static void finishOrders(WorkflowClient client) {
        System.out.println("Worker restarted. Marking all three orders as in stock...");
        for (String order : ORDERS) {
            client.newWorkflowStub(OrderWorkflow.class, order).markInStock();
        }
        StringBuilder results = new StringBuilder("\nResults\n");
        for (String order : ORDERS) {
            results.append("  ").append(order).append(": ");
            try {
                client.newUntypedWorkflowStub(order).getResult(20, TimeUnit.SECONDS, Void.class);
                results.append("OK, finished\n");
            } catch (TimeoutException e) {
                results.append("STUCK\n    ").append(lastError(client, order)).append("\n");
            }
        }
        System.out.println(results);
    }

    /** True once the card is charged and the workflow has nothing left to do but wait. */
    private static boolean isWaitingForStock(WorkflowClient client, String order) {
        List<HistoryEvent> events = client.fetchHistory(order).getEvents();
        boolean charged = events.stream().anyMatch(e ->
                e.getEventType() == EventType.EVENT_TYPE_ACTIVITY_TASK_SCHEDULED
                        && e.getActivityTaskScheduledEventAttributes()
                                .getActivityType().getName().equals("ChargeCard"));
        EventType last = events.get(events.size() - 1).getEventType();
        return charged && last == EventType.EVENT_TYPE_WORKFLOW_TASK_COMPLETED;
    }

    private static String lastError(WorkflowClient client, String order) {
        String error = "No error recorded yet. Check the order in the Temporal UI.";
        for (HistoryEvent e : client.fetchHistory(order).getEvents()) {
            if (e.getEventType() == EventType.EVENT_TYPE_WORKFLOW_TASK_FAILED) {
                error = e.getWorkflowTaskFailedEventAttributes().getCause()
                        + ": " + e.getWorkflowTaskFailedEventAttributes().getFailure().getMessage();
            }
        }
        return error;
    }
}
