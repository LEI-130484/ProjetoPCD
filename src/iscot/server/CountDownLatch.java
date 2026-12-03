package iscot.server;

public class CountDownLatch {
    private int count ;

    public CountDownLatch(int count) {
        this.count = count;
    }
    public synchronized void await(int sec) throws InterruptedException {
        while (count > 0) {
            wait(sec);
        }
    }

    public synchronized void countDown(){
        count--;
        if(count == 0) {
            notifyAll();
        }
    }
}