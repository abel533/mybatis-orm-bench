package bench.fw.tk;

import bench.core.*;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInterceptor;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import tk.mybatis.mapper.entity.Config;
import tk.mybatis.mapper.entity.Example;
import tk.mybatis.mapper.session.Configuration;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** 通用 Mapper（tk.mybatis）：通用方法 + Example；分页用 PageHelper，连表手写 @Select，批量插入用 special.InsertListMapper */
public class TkMapperOps extends AbstractOps {

    @Override
    public String name() {
        return "tk-mapper";
    }

    @Override
    public void init(DataSource dataSource, DbKind db, SessionMode mode) throws Exception {
        // 不用 Spring 时官方推荐的方式：用 tk.mybatis.mapper.session.Configuration 代替 MyBatis 的 Configuration
        Configuration c = new Configuration();
        c.setEnvironment(environment(dataSource));
        c.setConfig(new Config());
        applyCommonSettings(c, mode);
        PageInterceptor pageInterceptor = new PageInterceptor();
        pageInterceptor.setProperties(new Properties());
        c.addInterceptor(pageInterceptor);
        c.addMapper(TkUserMapper.class);
        ready(new SqlSessionFactoryBuilder().build(c), db, mode);
    }

    static TkUser newUser(int seq, long idForData) {
        TkUser u = new TkUser();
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
        return call(TkUserMapper.class, m -> m.selectByPrimaryKey(id));
    }

    @Override
    public List<?> listByCondition(long deptId, int minAge) {
        Example example = new Example(TkUser.class);
        example.createCriteria().andEqualTo("deptId", deptId).andGreaterThanOrEqualTo("age", minAge);
        example.orderBy("id").asc();
        return call(TkUserMapper.class, m -> m.selectByExample(example));
    }

    @Override
    public PageResult page(int status, int pageNum, int pageSize) {
        Example example = new Example(TkUser.class);
        example.createCriteria().andEqualTo("status", status);
        example.orderBy("id").asc();
        return call(TkUserMapper.class, m -> {
            PageHelper.startPage(pageNum, pageSize);
            List<TkUser> rows = m.selectByExample(example);
            return new PageResult(((Page<TkUser>) rows).getTotal(), rows);
        });
    }

    @Override
    public long insertOne(int seq) {
        TkUser u = newUser(seq, seq);
        call(TkUserMapper.class, m -> m.insertSelective(u));
        return u.getId();
    }

    @Override
    public int insertBatch(int n, int seq) {
        List<TkUser> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(newUser(seq, i + 1));
        }
        return call(TkUserMapper.class, m -> m.insertList(list));
    }

    @Override
    public int updateById(long id, int seq) {
        TkUser u = newUser(seq, id);
        u.setId(id);
        return call(TkUserMapper.class, m -> m.updateByPrimaryKeySelective(u));
    }

    @Override
    public List<?> joinByDept(long deptId) {
        return call(TkUserMapper.class, m -> m.joinByDept(deptId));
    }

    @Override
    public List<?> listAll() {
        return call(TkUserMapper.class, TkUserMapper::selectAll);
    }

    @Override
    public String batchInsertStyle() {
        return "special.InsertListMapper.insertList（多行 VALUES，回填主键）";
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
