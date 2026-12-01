package bench.fw.nativ;

import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface UserMapper {
    User selectById(long id);

    List<User> listByCondition(@Param("deptId") long deptId, @Param("minAge") int minAge);

    long countByStatus(int status);

    List<User> pageByStatus(@Param("status") int status, @Param("offset") int offset, @Param("limit") int limit);

    int insertSelective(User user);

    int insertList(@Param("list") List<User> list);

    int updateByIdSelective(User user);

    List<UserDept> joinByDept(long deptId);

    List<User> listAll();
}
