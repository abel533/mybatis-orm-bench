package bench.fw.nativ;

import bench.core.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;

import javax.sql.DataSource;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** MyBatis 原生：XML 手写 SQL，分页手写 count + LIMIT/OFFSET，批量插入用 foreach 拼多行 VALUES */
public class NativeOps extends AbstractOps {

    @Override
    public String name() {
        return "mybatis-native";
    }

    @Override
    public void init(DataSource dataSource, DbKind db, SessionMode mode) throws Exception {
        Configuration c = new Configuration(environment(dataSource));
        applyCommonSettings(c, mode);
        String res = "nativ/UserMapper.xml";
        try (InputStream in = Resources.getResourceAsStream(res)) {
            new XMLMapperBuilder(in, c, res, c.getSqlFragments()).parse();
        }
        ready(new SqlSessionFactoryBuilder().build(c), db, mode);
    }

    static User newUser(int seq, long idForData) {
        User u = new User();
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
        return call(UserMapper.class, m -> m.selectById(id));
    }

    @Override
    public List<?> listByCondition(long deptId, int minAge) {
        return call(UserMapper.class, m -> m.listByCondition(deptId, minAge));
    }

    @Override
    public PageResult page(int status, int pageNum, int pageSize) {
        return call(UserMapper.class, m -> {
            long total = m.countByStatus(status);
            List<User> rows = m.pageByStatus(status, (pageNum - 1) * pageSize, pageSize);
            return new PageResult(total, rows);
        });
    }

    @Override
    public long insertOne(int seq) {
        User u = newUser(seq, seq);
        call(UserMapper.class, m -> m.insertSelective(u));
        return u.getId();
    }

    @Override
    public int insertBatch(int n, int seq) {
        List<User> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(newUser(seq, i + 1));
        }
        return call(UserMapper.class, m -> m.insertList(list));
    }

    @Override
    public int updateById(long id, int seq) {
        User u = newUser(seq, id);
        u.setId(id);
        return call(UserMapper.class, m -> m.updateByIdSelective(u));
    }

    @Override
    public List<?> joinByDept(long deptId) {
        return call(UserMapper.class, m -> m.joinByDept(deptId));
    }

    @Override
    public List<?> listAll() {
        return call(UserMapper.class, UserMapper::listAll);
    }

    @Override
    public String batchInsertStyle() {
        return "XML foreach 多行 VALUES";
    }

    @Override
    public String joinStyle() {
        return "XML 手写 JOIN";
    }

    @Override
    public String pageStyle() {
        return "手写 COUNT + LIMIT/OFFSET";
    }
}
