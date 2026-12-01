package bench.fw.mp;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface MpUserMapper extends BaseMapper<MpUser> {

    /** MyBatis-Plus 本体不提供连表 API，按官方建议在 Mapper 里手写 SQL */
    @Select("SELECT u.id, u.name, u.email, u.age, u.dept_id, u.status, u.create_time, d.name AS dept_name " +
            "FROM t_user u JOIN t_dept d ON u.dept_id = d.id WHERE u.dept_id = #{deptId} ORDER BY u.id")
    List<MpUserDept> joinByDept(long deptId);
}
