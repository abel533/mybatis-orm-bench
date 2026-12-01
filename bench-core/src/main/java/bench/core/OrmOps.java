package bench.core;

import javax.sql.DataSource;
import java.util.List;

/**
 * 每个框架实现一份。所有方法语义一致，SQL 结果一致（由 Verifier 在压测前校验）。
 */
public interface OrmOps extends AutoCloseable {

    /** 框架名，用于结果文件 */
    String name();

    /** 构建 SqlSessionFactory，mode 决定缓存/会话策略 */
    void init(DataSource dataSource, DbKind db, SessionMode mode) throws Exception;

    /** 主键查询 */
    Object selectById(long id);

    /** 条件列表：dept_id = ? AND age >= ? ORDER BY id */
    List<?> listByCondition(long deptId, int minAge);

    /** 分页：status = ? ORDER BY id，返回 total（含一次 count 和一次分页查询） */
    PageResult page(int status, int pageNum, int pageSize);

    /** 单条插入（非空字段），返回自增主键 */
    long insertOne(int seq);

    /** 批量插入 n 条，返回影响行数 */
    int insertBatch(int n, int seq);

    /** 按主键更新（非空字段） */
    int updateById(long id, int seq);

    /** 两表连表：t_user JOIN t_dept WHERE u.dept_id = ? ORDER BY u.id，结果映射到 DTO */
    List<?> joinByDept(long deptId);

    /** 大结果集：整表 10000 行映射成实体 */
    List<?> listAll();

    /** 批量插入用的是哪种方式，写进结果说明 */
    String batchInsertStyle();

    /** 连表用的是哪种方式 */
    String joinStyle();

    /** 分页用的是哪种方式 */
    String pageStyle();

    @Override
    void close();
}
