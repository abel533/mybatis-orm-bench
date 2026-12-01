package bench.core;

import java.time.LocalDateTime;

/** 测试数据的生成规则，各框架共用，保证写入内容完全相同 */
public final class Data {
    public static final int USERS = 10_000;
    public static final int DEPTS = 100;
    public static final int MIN_AGE = 40;
    public static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 1, 1, 8, 0, 0);

    private Data() {
    }

    public static String name(long id) {
        return "user_" + id;
    }

    public static String email(long id) {
        return "user_" + id + "@example.com";
    }

    public static int age(long id) {
        return 20 + (int) ((id * 7) % 41);
    }

    public static long dept(long id) {
        return id % DEPTS + 1;
    }

    public static int status(long id) {
        return id % 4 == 0 ? 0 : 1;
    }

    public static LocalDateTime time(long id) {
        return BASE_TIME.plusMinutes(id);
    }

    /** 写操作用的名字：insert/update 时各框架拿同一个 seq 生成同样的值 */
    public static String newName(int seq) {
        return "new_" + seq;
    }
}
