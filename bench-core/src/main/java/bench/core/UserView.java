package bench.core;

import java.time.LocalDateTime;

/** 各框架的实体都实现这个接口，只用于压测前的结果校验（确认 7 个字段都映射到了） */
public interface UserView {
    Long getId();

    String getName();

    String getEmail();

    Integer getAge();

    Long getDeptId();

    Integer getStatus();

    LocalDateTime getCreateTime();

    static boolean matches(UserView u, long id) {
        return u != null && u.getId() == id
                && Data.name(id).equals(u.getName())
                && Data.email(id).equals(u.getEmail())
                && u.getAge() == Data.age(id)
                && u.getDeptId() == Data.dept(id)
                && u.getStatus() == Data.status(id)
                && Data.time(id).equals(u.getCreateTime());
    }
}
