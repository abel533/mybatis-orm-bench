package bench.core;

import org.apache.ibatis.logging.nologging.NoLoggingImpl;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.ExecutorType;
import org.apache.ibatis.session.LocalCacheScope;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;

import javax.sql.DataSource;
import java.util.function.Function;

/**
 * 统一的会话管理与 MyBatis 设置。各框架只负责创建自己的 Configuration 子类和 Mapper。
 */
public abstract class AbstractOps implements OrmOps {

    protected SqlSessionFactory factory;
    protected SessionMode mode;
    protected DbKind db;
    private SqlSession shared;

    protected static Environment environment(DataSource ds) {
        return new Environment("bench", new JdbcTransactionFactory(), ds);
    }

    /**
     * 所有框架共用的设置：
     * cacheEnabled=false 关掉二级缓存（不会包 CachingExecutor，Mapper 上声明的 cache 也不生效）；
     * localCacheScope 正式压测用 STATEMENT，对照组 SHARED_SESSION 用 SESSION。
     */
    protected static void applyCommonSettings(Configuration c, SessionMode mode) {
        c.setCacheEnabled(false);
        c.setLocalCacheScope(mode == SessionMode.SHARED_SESSION ? LocalCacheScope.SESSION : LocalCacheScope.STATEMENT);
        c.setMapUnderscoreToCamelCase(true);
        c.setLazyLoadingEnabled(false);
        c.setDefaultExecutorType(ExecutorType.SIMPLE);
        c.setLogImpl(NoLoggingImpl.class);
    }

    /** 由子类在 init 末尾调用 */
    protected void ready(SqlSessionFactory factory, DbKind db, SessionMode mode) {
        this.factory = factory;
        this.db = db;
        this.mode = mode;
        Configuration c = factory.getConfiguration();
        if (c.isCacheEnabled()) {
            throw new IllegalStateException(name() + ": cacheEnabled 应为 false");
        }
        LocalCacheScope expect = mode == SessionMode.SHARED_SESSION ? LocalCacheScope.SESSION : LocalCacheScope.STATEMENT;
        if (c.getLocalCacheScope() != expect) {
            throw new IllegalStateException(name() + ": localCacheScope=" + c.getLocalCacheScope() + "，应为 " + expect);
        }
        if (mode.shared()) {
            shared = factory.openSession(true);
        }
    }

    /** 查询/写入统一入口 */
    protected <M, R> R call(Class<M> mapperType, Function<M, R> fn) {
        if (shared != null) {
            return fn.apply(shared.getMapper(mapperType));
        }
        try (SqlSession session = factory.openSession(true)) {
            return fn.apply(session.getMapper(mapperType));
        }
    }

    /** 二级缓存实例个数（用于 README 记录，应为 0 或虽然声明但因 cacheEnabled=false 不生效） */
    public int declaredCaches() {
        return factory.getConfiguration().getCacheNames().size();
    }

    @Override
    public void close() {
        if (shared != null) {
            shared.close();
            shared = null;
        }
    }
}
