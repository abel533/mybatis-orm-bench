package bench.core;

/**
 * 会话与一级缓存策略。
 * <p>
 * 所有模式都设置 cacheEnabled=false（二级缓存全关）。
 */
public enum SessionMode {
    /** 正式压测：每次操作新开 SqlSession 用完即关，localCacheScope=STATEMENT */
    NEW_SESSION,
    /** 对照：同一个 SqlSession 反复用，localCacheScope=STATEMENT（一级缓存每条语句后清空） */
    SHARED_STATEMENT,
    /** 对照：同一个 SqlSession 反复用，localCacheScope=SESSION（MyBatis 默认值，一级缓存生效） */
    SHARED_SESSION;

    public boolean shared() {
        return this != NEW_SESSION;
    }
}
