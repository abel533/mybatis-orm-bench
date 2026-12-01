// 打印各框架实际执行的 SQL：
// cd scripts && J=../fw-xbatis/target/bench-fw-xbatis.jar && javac -cp $J -d /tmp/sqlprobe SqlProbe.java && java -cp $J:/tmp/sqlprobe SqlProbe | grep "/\*SQL"
import bench.core.*;
import com.zaxxer.hikari.*;
public class SqlProbe {
  public static void main(String[] a) throws Exception {
    HikariConfig c = new HikariConfig(); c.setJdbcUrl("jdbc:h2:mem:probe;DB_CLOSE_DELAY=-1"); c.setUsername("sa");
    var ds = new HikariDataSource(c); Db.resetSchema(ds);
    c = new HikariConfig(); c.setJdbcUrl("jdbc:h2:mem:probe;TRACE_LEVEL_SYSTEM_OUT=2"); c.setUsername("sa");
    var ds2 = new HikariDataSource(c);
    OrmOps ops = Ops.load(); ops.init(ds2, DbKind.H2, SessionMode.NEW_SESSION);
    System.out.println("=====INSERT"); ops.insertOne(1);
    System.out.println("=====UPDATE"); ops.updateById(42, 2);
    System.out.println("=====BYID"); ops.selectById(42);
    System.out.println("=====PAGE"); ops.page(1,3,20);
    System.out.println("=====JOIN"); ops.joinByDept(7);
    System.exit(0);
  }
}
