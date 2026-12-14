package open.in.stremio;
import static open.in.stremio.ServiceHealth.State.*;

final class HealthCheck {
    private static final String APP="open.in.stremio", SERVICE="open.in.stremio.Reader";
    private static void check(boolean ok,String reason){if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args){
        ServiceHealth health=new ServiceHealth();
        String config="com.example/.Reader:open.in.stremio/.Reader";
        check(health.state(null,APP,SERVICE,true)==OFF,"empty settings");
        check(health.state("open.in.stremio/.ReaderOther",APP,SERVICE,true)==OFF,"similar component");
        check(health.state(null,APP,SERVICE,false)==UNKNOWN,"unreadable settings");
        check(health.state(config,APP,SERVICE,true)==DISCONNECTED,"enabled but not bound");
        check(health.state("open.in.stremio/open.in.stremio.Reader",APP,SERVICE,true)==DISCONNECTED,"full name");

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
