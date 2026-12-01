package bench.core;

import java.util.ServiceLoader;

public final class Ops {
    private Ops() {
    }

    /** 每个 fw-* 模块的 jar 里只有一个实现 */
    public static OrmOps load() {
        return ServiceLoader.load(OrmOps.class).findFirst()
                .orElseThrow(() -> new IllegalStateException("classpath 里没有 OrmOps 实现"));
    }
}
