package bench.fw.mp;

import bench.core.*;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;

/**
 * MyBatis-Plus：BaseMapper + LambdaQueryWrapper；分页用 PaginationInnerInterceptor，连表手写 @Select，
 * 批量插入用 BaseMapper.insert(Collection)（3.5.7+ 提供，内部是 ExecutorType.BATCH 的 JDBC 批处理，逐行 INSERT）。
 */
public class MybatisPlusOps extends AbstractOps {

    @Override
    public String name() {
        return "mybatis-plus";
    }

    @Override
    public void init(DataSource dataSource, DbKind db, SessionMode mode) throws Exception {
        MybatisConfiguration c = new MybatisConfiguration(environment(dataSource));
        applyCommonSettings(c, mode);
        GlobalConfig gc = GlobalConfigUtils.defaults();
        gc.setBanner(false);
        GlobalConfigUtils.setGlobalConfig(c, gc);
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(db == DbKind.PG ? DbType.POSTGRE_SQL : DbType.H2));
        c.addInterceptor(interceptor);
        c.addMapper(MpUserMapper.class);
        ready(new MybatisSqlSessionFactoryBuilder().build(c), db, mode);
    }

    static MpUser newUser(int seq, long idForData) {
        MpUser u = new MpUser();
        u.setName(Data.newName(seq));
        u.setEmail(Data.email(idForData));
        u.setAge(Data.age(idForData));
        u.setDeptId(Data.dept(idForData));
        u.setStatus(Data.status(idForData));
        u.setCreateTime(Data.time(idForData));
        return u;
    }

    @Override
    public Object selectById(long id) {
        return call(MpUserMapper.class, m -> m.selectById(id));
    }

    @Override
    public List<?> listByCondition(long deptId, int minAge) {
        return call(MpUserMapper.class, m -> m.selectList(new LambdaQueryWrapper<MpUser>()
                .eq(MpUser::getDeptId, deptId)
                .ge(MpUser::getAge, minAge)
                .orderByAsc(MpUser::getId)));
    }

    @Override
    public PageResult page(int status, int pageNum, int pageSize) {
        return call(MpUserMapper.class, m -> {
            Page<MpUser> p = m.selectPage(new Page<>(pageNum, pageSize), new LambdaQueryWrapper<MpUser>()
                    .eq(MpUser::getStatus, status)
                    .orderByAsc(MpUser::getId));
            return new PageResult(p.getTotal(), p.getRecords());
        });
    }

    @Override
    public long insertOne(int seq) {
        MpUser u = newUser(seq, seq);
        call(MpUserMapper.class, m -> m.insert(u));
        return u.getId();
    }

    @Override
    public int insertBatch(int n, int seq) {
        List<MpUser> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(newUser(seq, i + 1));
        }
        List<BatchResult> results = call(MpUserMapper.class, m -> m.insert(list));
        int rows = 0;
        for (BatchResult r : results) {
            for (int c : r.getUpdateCounts()) {
                rows += Math.max(c, 0);
            }
        }
        return rows;
    }

    @Override
    public int updateById(long id, int seq) {
        MpUser u = newUser(seq, id);
        u.setId(id);
        return call(MpUserMapper.class, m -> m.updateById(u));
    }

    @Override
    public List<?> joinByDept(long deptId) {
        return call(MpUserMapper.class, m -> m.joinByDept(deptId));
    }

    @Override
    public List<?> listAll() {
        return call(MpUserMapper.class, m -> m.selectList(null));
    }

    @Override
    public String batchInsertStyle() {
        return "BaseMapper.insert(Collection)（JDBC batch，逐行 INSERT）";
    }

    @Override
    public String joinStyle() {
        return "Mapper 接口里手写 @Select";
    }

    @Override
    public String pageStyle() {
        return "PaginationInnerInterceptor";
    }
}
