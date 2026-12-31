# Which order breaks when the review limit changes?

Three orders are charged and waiting for stock. You lower the review limit from
$1,000 to $500, restart the worker, and see which order gets stuck.

## What you need

- Java 11 or newer: `java -version`
- Maven: `mvn -version`
- The Temporal CLI: `temporal --version`

## Run it

Run the `mvn` commands from this folder.

**1. Start Temporal** in its own terminal, and leave it running:

    temporal server start-dev

**2. Start the orders** in a second terminal. The limit is $1,000:

    mvn -q compile exec:java -Dexec.args="start"

**3. Change the limit.** In `src/main/java/OrderWorkflowImpl.java`, change `1000` to `500` and save:

    return amount > 500;

**4. Restart the worker:**

    mvn -q compile exec:java -Dexec.args="restart"

This takes about 20 seconds, because it waits for the stuck order.

## What you should see

- `order-200`: OK, finished
- `order-700`: STUCK, with a nondeterminism error
- `order-1500`: OK, finished

Open http://localhost:8233 and click `order-700` to see the failed workflow task
in its history.

## Try it without the change

Change `500` back to `1000`, then run `start` and `restart` again. All three
orders should finish. This shows that the restart alone doesn't cause the error.

## If something goes wrong

- **Connection refused:** Temporal isn't running. Do step 1 again.
- **order-700 finishes:** the limit is probably still 1000. Check that the file is
  saved, then run `start` with 1000 and `restart` with 500.
- **Workflow not found:** the Temporal server was restarted, which clears its data.
  Begin again from step 2, with the limit at 1000.
