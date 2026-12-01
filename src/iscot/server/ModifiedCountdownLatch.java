package iscot.server;

public class ModifiedCountdownLatch {
    private int count;

    public ModifiedCountdownLatch(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("Count must be >= 0");
        }
        this.count = count;
    }

    public synchronized void countdown() {
        if (count > 0) {
            count--;
            System.out.println("[LATCH][COUNTDOWN] thread=" + Thread.currentThread().getName()
                    + " remaining=" + count);
            if (count == 0) {
                notifyAll();
            }
        }
    }

    public synchronized void await(int waitPeriod) throws InterruptedException {
        System.out.println("[LATCH][AWAIT] thread=" + Thread.currentThread().getName()
                + " initialCount=" + count + " waitPeriodMs=" + waitPeriod);

        if (waitPeriod <= 0) {
            while (count > 0) {
                wait();
            }
        } else {
            long deadline = System.currentTimeMillis() + waitPeriod;
            while (count > 0) {
                long remaining = deadline - System.currentTimeMillis();
                if (remaining <= 0) {
                    break;
                }
                wait(remaining);
            }
        }

        System.out.println("[LATCH][RELEASED] thread=" + Thread.currentThread().getName()
                + " finalCount=" + count);
    }

    public synchronized int getCount() {
        return count;
    }
}