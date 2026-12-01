package bench.core;

import com.zaxxer.hikari.HikariDataSource;
import org.openjdk.jmh.annotations.*;

import java.util.concurrent.TimeUnit;

/**
 * 正式压测：每次操作新开 SqlSession，localCacheScope=STATEMENT，cacheEnabled=false。
 * 默认参数在 run.sh 里通过命令行覆盖。
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(value = 2, jvmArgsAppend = {"-Xms2g", "-Xmx2g", "-XX:+UseG1GC"})
@Warmup(iterations = 3, time = 2)
@Measurement(iterations = 5, time = 2)
public class OrmBenchmark {

    @Param({"H2", "PG"})
    public String db;

    private HikariDataSource ds;
    private OrmOps ops;
    private long cursor;
    private int seq;

    @Setup(Level.Trial)
    public void setup() throws Exception {
        DbKind kind = DbKind.of(db);
        ds = Db.dataSource(kind);
        Db.resetSchema(ds);
        ops = Ops.load();
        ops.init(ds, kind, SessionMode.NEW_SESSION);
        Verifier.verify(ops, ds);
    }

    /** 写操作产生的数据在每轮迭代后清掉，避免表越来越大影响后面几轮 */
    @TearDown(Level.Iteration)
    public void cleanup() throws Exception {
        Db.cleanup(ds);
    }

    @TearDown(Level.Trial)
    public void tearDown() {
        ops.close();
        ds.close();
    }

    /** 主键在 1..10000 里跳着取，各框架顺序完全相同 */
    private long nextId() {
        cursor = (cursor + 7919) % Data.USERS;
        return cursor + 1;
    }

    private long nextDept() {
        return nextId() % Data.DEPTS + 1;
    }

    @Benchmark
    public Object selectById() {
        return ops.selectById(nextId());
    }

    @Benchmark
    public Object listByCondition() {
        return ops.listByCondition(nextDept(), Data.MIN_AGE);
    }

    @Benchmark
    public Object page() {
        return ops.page(1, (int) (nextId() % 50) + 1, 20);
    }

    @Benchmark
    public long insertOne() {
        return ops.insertOne(seq++);
    }

    @Benchmark
    public int insertBatch100() {
        return ops.insertBatch(100, seq++);
    }

    @Benchmark
    public int updateById() {
        return ops.updateById(nextId(), seq++);
    }

    @Benchmark
    public Object joinByDept() {
        return ops.joinByDept(nextDept());
    }

    @Benchmark
    public Object listAll10k() {
        return ops.listAll();
    }
}
