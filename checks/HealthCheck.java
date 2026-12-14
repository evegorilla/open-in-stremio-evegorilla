package tv.bridge;
import static tv.bridge.ServiceHealth.State.*;

final class HealthCheck {
    private static final String APP="tv.bridge", SERVICE="tv.bridge.Reader";
    private static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args){
        ServiceHealth health=new ServiceHealth();
        String config="com.example/.Reader:tv.bridge/.Reader";
        check(health.state(null,APP,SERVICE,true)==OFF,"empty settings");
        check(health.state("tv.bridge/.ReaderOther",APP,SERVICE,true)==OFF,"similar component");
        check(health.state(null,APP,SERVICE,false)==UNKNOWN,"unreadable settings");
        check(health.state(config,APP,SERVICE,true)==DISCONNECTED,"enabled but not bound");
        check(health.state("tv.bridge/tv.bridge.Reader",APP,SERVICE,true)==DISCONNECTED,"full name");

        int[] refreshes={0};
        Runnable listener=()->refreshes[0]++;
        Object first=new Object(),second=new Object();
        health.watch(listener);
        health.connected(first);
        check(health.state(null,APP,SERVICE,false)==RUNNING,"connection without settings access");
        health.connected(second);
        health.disconnected(first);
        check(health.state(config,APP,SERVICE,true)==RUNNING,"stale disconnect");
        health.disconnected(second);
        check(health.state(config,APP,SERVICE,true)==DISCONNECTED,"service stopped");
        health.unwatch(listener);
        health.connected(second);
        check(refreshes[0]==3,"refresh only while visible");
        System.out.println("Accessibility configuration, connection, reconnection and observer checks passed");
    }
}
