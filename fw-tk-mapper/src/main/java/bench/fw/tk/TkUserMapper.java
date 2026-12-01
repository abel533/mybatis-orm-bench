package bench.fw.tk;

import org.apache.ibatis.annotations.Select;
import tk.mybatis.mapper.common.Mapper;
import tk.mybatis.mapper.common.special.InsertListMapper;

import java.util.List;

public interface TkUserMapper extends Mapper<TkUser>, InsertListMapper<TkUser> {

    /** 通用 Mapper 不提供连表 API，按推荐做法在接口里手写 SQL */
    @Select("SELECT u.id, u.name, u.email, u.age, u.dept_id, u.status, u.create_time, d.name AS dept_name " +
            "FROM t_user u JOIN t_dept d ON u.dept_id = d.id WHERE u.dept_id = #{deptId} ORDER BY u.id")
    List<TkUserDept> joinByDept(long deptId);
}
