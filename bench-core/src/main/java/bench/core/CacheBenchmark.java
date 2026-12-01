package bench.core;

import com.zaxxer.hikari.HikariDataSource;
import org.openjdk.jmh.annotations.*;

import java.util.concurrent.TimeUnit;

/**
 * 缓存对照组：始终查同一个主键 / 同一组条件。
 * NEW_SESSION       每次新开会话 + STATEMENT（正式压测用的设置）
 * SHARED_STATEMENT  同一会话反复查 + STATEMENT
 * SHARED_SESSION    同一会话反复查 + SESSION（MyBatis 默认的一级缓存范围）
 * 三组都关闭二级缓存。
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(value = 1, jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+UseG1GC"})
@Warmup(iterations = 3, time = 2)
@Measurement(iterations = 5, time = 2)
public class CacheBenchmark {

    @Param({"H2", "PG"})
    public String db;

    @Param({"NEW_SESSION", "SHARED_STATEMENT", "SHARED_SESSION"})
    public String mode;

    private HikariDataSource ds;
    private OrmOps ops;

    @Setup(Level.Trial)
    public void setup() throws Exception {
        DbKind kind = DbKind.of(db);
        ds = Db.dataSource(kind);
        Db.resetSchema(ds);
        ops = Ops.load();
        ops.init(ds, kind, SessionMode.valueOf(mode));
        if (!UserView.matches((UserView) ops.selectById(42), 42)) {
            throw new IllegalStateException("selectById 结果不对");
        }
    }

    @TearDown(Level.Trial)
    public void tearDown() {
        ops.close();
        ds.close();
    }

    @Benchmark
    public Object sameIdSelect() {
        return ops.selectById(42);
    }

    @Benchmark
    public Object sameConditionList() {
        return ops.listByCondition(7, Data.MIN_AGE);
    }
}
