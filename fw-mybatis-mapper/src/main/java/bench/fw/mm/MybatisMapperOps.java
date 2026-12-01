package bench.fw.mm;

import bench.core.*;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInterceptor;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** mybatis-mapper（io.mybatis）：通用方法 + ExampleWrapper；分页用 PageHelper，连表手写 @Select，批量插入用 ListMapper.insertList */
public class MybatisMapperOps extends AbstractOps {

    @Override
    public String name() {
        return "mybatis-mapper";
    }

    @Override
    public void init(DataSource dataSource, DbKind db, SessionMode mode) throws Exception {
        Configuration c = new Configuration(environment(dataSource));
        applyCommonSettings(c, mode);
        PageInterceptor pageInterceptor = new PageInterceptor();
        pageInterceptor.setProperties(new Properties());
        c.addInterceptor(pageInterceptor);
        c.addMapper(MmUserMapper.class);
        ready(new SqlSessionFactoryBuilder().build(c), db, mode);
    }

    static MmUser newUser(int seq, long idForData) {
        MmUser u = new MmUser();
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
        return call(MmUserMapper.class, m -> m.selectByPrimaryKey(id).orElse(null));
    }

    @Override
    public List<?> listByCondition(long deptId, int minAge) {
        return call(MmUserMapper.class, m -> m.wrapper()
                .eq(MmUser::getDeptId, deptId)
                .ge(MmUser::getAge, minAge)
                .orderByAsc(MmUser::getId)
                .list());
    }

    @Override
    public PageResult page(int status, int pageNum, int pageSize) {
        return call(MmUserMapper.class, m -> {
            PageHelper.startPage(pageNum, pageSize);
            List<MmUser> rows = m.wrapper()
                    .eq(MmUser::getStatus, status)
                    .orderByAsc(MmUser::getId)
                    .list();
            return new PageResult(((Page<MmUser>) rows).getTotal(), rows);
        });
    }

    @Override
    public long insertOne(int seq) {
        MmUser u = newUser(seq, seq);
        call(MmUserMapper.class, m -> m.insertSelective(u));
        return u.getId();
    }

    @Override
    public int insertBatch(int n, int seq) {
        List<MmUser> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(newUser(seq, i + 1));
        }
        return call(MmUserMapper.class, m -> m.insertList(list));
    }

    @Override
    public int updateById(long id, int seq) {
        MmUser u = newUser(seq, id);
        u.setId(id);
        return call(MmUserMapper.class, m -> m.updateByPrimaryKeySelective(u));
    }

    @Override
    public List<?> joinByDept(long deptId) {
        return call(MmUserMapper.class, m -> m.joinByDept(deptId));
    }

    @Override
    public List<?> listAll() {
        return call(MmUserMapper.class, m -> m.selectList(null));
    }

    @Override
    public String batchInsertStyle() {
        return "ListMapper.insertList（多行 VALUES）";
    }

    @Override
    public String joinStyle() {
        return "Mapper 接口里手写 @Select";
    }

    @Override
    public String pageStyle() {
        return "PageHelper 6.1.1";
    }
}
