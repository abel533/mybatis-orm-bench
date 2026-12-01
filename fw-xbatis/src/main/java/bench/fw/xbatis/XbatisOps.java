package bench.fw.xbatis;

import bench.core.*;
import cn.xbatis.core.mybatis.configuration.MybatisConfiguration;
import cn.xbatis.core.mybatis.configuration.MybatisDatabaseIdProvider;
import cn.xbatis.core.mybatis.mapper.context.Pager;
import cn.xbatis.core.sql.executor.chain.QueryChain;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;

/** xbatis：内置方法 + QueryChain；分页用内置 paging，连表用 QueryChain.join，批量插入用 saveBatch（多行 VALUES） */
public class XbatisOps extends AbstractOps {

    @Override
    public String name() {
        return "xbatis";
    }

    @Override
    public void init(DataSource dataSource, DbKind db, SessionMode mode) throws Exception {
        MybatisConfiguration c = new MybatisConfiguration(environment(dataSource));
        applyCommonSettings(c, mode);
        c.setBanner(false);
        // 与官方测试、Spring Boot starter 一致：用 MybatisDatabaseIdProvider 识别数据库类型
        c.setDatabaseId(new MybatisDatabaseIdProvider().getDatabaseId(dataSource));
        c.addMapper(XbUserMapper.class);
        ready(new SqlSessionFactoryBuilder().build(c), db, mode);
    }

    static XbUser newUser(int seq, long idForData) {
        XbUser u = new XbUser();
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
        return call(XbUserMapper.class, m -> m.getById(id));
    }

    @Override
    public List<?> listByCondition(long deptId, int minAge) {
        return call(XbUserMapper.class, m -> QueryChain.of(m)
                .eq(XbUser::getDeptId, deptId)
                .gte(XbUser::getAge, minAge)
                .orderBy(XbUser::getId)
                .list());
    }

    @Override
    public PageResult page(int status, int pageNum, int pageSize) {
        return call(XbUserMapper.class, m -> {
            Pager<XbUser> pager = QueryChain.of(m)
                    .eq(XbUser::getStatus, status)
                    .orderBy(XbUser::getId)
                    .paging(Pager.of(pageNum, pageSize));
            return new PageResult(pager.getTotal(), pager.getResults());
        });
    }

    @Override
    public long insertOne(int seq) {
        XbUser u = newUser(seq, seq);
        call(XbUserMapper.class, m -> m.save(u));
        return u.getId();
    }

    @Override
    public int insertBatch(int n, int seq) {
        List<XbUser> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(newUser(seq, i + 1));
        }
        return call(XbUserMapper.class, m -> m.saveBatch(list));
    }

    @Override
    public int updateById(long id, int seq) {
        XbUser u = newUser(seq, id);
        u.setId(id);
        return call(XbUserMapper.class, m -> m.update(u));
    }

    @Override
    public List<?> joinByDept(long deptId) {
        return call(XbUserMapper.class, m -> QueryChain.of(m)
                .select(XbUserDept.class)
                .from(XbUser.class)
                .join(XbUser.class, XbDept.class, on -> on.eq(XbUser::getDeptId, XbDept::getId))
                .eq(XbUser::getDeptId, deptId)
                .orderBy(XbUser::getId)
                .returnType(XbUserDept.class)
                .list());
    }

    @Override
    public List<?> listAll() {
        return call(XbUserMapper.class, m -> m.listAll());
    }

    @Override
    public String batchInsertStyle() {
        return "saveBatch（多行 VALUES）";
    }

    @Override
    public String joinStyle() {
        return "QueryChain.join + @ResultEntity VO";
    }

    @Override
    public String pageStyle() {
        return "内置 paging(Pager)";
    }
}
