package bench.fw.mm;

import io.mybatis.mapper.Mapper;
import io.mybatis.mapper.list.ListMapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface MmUserMapper extends Mapper<MmUser, Long>, ListMapper<MmUser> {

    /** mybatis-mapper 不提供连表 API，按推荐做法在接口里手写 SQL */
    @Select("SELECT u.id, u.name, u.email, u.age, u.dept_id, u.status, u.create_time, d.name AS dept_name " +
            "FROM t_user u JOIN t_dept d ON u.dept_id = d.id WHERE u.dept_id = #{deptId} ORDER BY u.id")
    List<MmUserDept> joinByDept(long deptId);
}
