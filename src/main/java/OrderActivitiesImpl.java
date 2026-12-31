/** Fake activities: they only print, so nothing real is charged or shipped. */
public class OrderActivitiesImpl implements OrderActivities {
    @Override
    public int getTotal(String order) {
        return Integer.parseInt(order.replace("order-", "")); // "order-700" -> 700
    }

    @Override
    public void reviewOrder(String order) {
        System.out.println("  " + order + ": reviewed");
    }

    @Override
    public void chargeCard(String order) {
        System.out.println("  " + order + ": card charged");
    }

    @Override
    public void shipOrder(String order) {
        System.out.println("  " + order + ": shipped");
    }
}
