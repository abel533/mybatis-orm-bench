package bench.core;

import com.zaxxer.hikari.HikariDataSource;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;

/**
 * 在一个全新的 JVM 里测一次：
 * init     构建 SqlSessionFactory（含注册 Mapper、框架自身初始化）
 * first    第一次执行主键查询 + 条件查询 + 分页 + 连表（框架的懒加载、SQL 模板生成都算在里面）
 * heap     初始化并各跑一次后，Full GC 之后堆内存比初始化前多出来的部分
 * metaspace 同上，元空间增量（主要反映加载了多少类）
 * classes  框架初始化和首次查询期间新加载的类数量
 * 建库造数、连接池启动不计入。
 */
public final class StartupProbe {
    public static void main(String[] args) throws Exception {
        DbKind kind = DbKind.of(args.length > 0 ? args[0] : "H2");
        try (HikariDataSource ds = Db.dataSource(kind)) {
            Db.resetSchema(ds);
            OrmOps ops = Ops.load();
            gc();
            long heap0 = heapUsed();
            long meta0 = metaspaceUsed();
            long cls0 = ManagementFactory.getClassLoadingMXBean().getTotalLoadedClassCount();

            long t0 = System.nanoTime();
            ops.init(ds, kind, SessionMode.NEW_SESSION);
            long t1 = System.nanoTime();
            ops.selectById(1);
            ops.listByCondition(1, Data.MIN_AGE);
            ops.page(1, 1, 20);
            ops.joinByDept(1);
            long t2 = System.nanoTime();

            gc();
            long heap1 = heapUsed();
            long meta1 = metaspaceUsed();
            long cls1 = ManagementFactory.getClassLoadingMXBean().getTotalLoadedClassCount();
            System.out.printf("{\"framework\":\"%s\",\"db\":\"%s\",\"initMs\":%.2f,\"firstQueriesMs\":%.2f,"
                            + "\"heapDeltaKB\":%d,\"metaspaceDeltaKB\":%d,\"classesLoaded\":%d}%n",
                    ops.name(), kind, (t1 - t0) / 1e6, (t2 - t1) / 1e6,
                    (heap1 - heap0) / 1024, (meta1 - meta0) / 1024, cls1 - cls0);
            ops.close();
        }
    }

    private static void gc() throws InterruptedException {
        for (int i = 0; i < 3; i++) {
            System.gc();
            Thread.sleep(100);
        }
    }

    private static long heapUsed() {
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static long metaspaceUsed() {
        long sum = 0;
        for (MemoryPoolMXBean p : ManagementFactory.getMemoryPoolMXBeans()) {
            if (p.getType() == MemoryType.NON_HEAP && p.getName().contains("Metaspace")) {
                sum += p.getUsage().getUsed();
            }
        }
        return sum;
    }
}
