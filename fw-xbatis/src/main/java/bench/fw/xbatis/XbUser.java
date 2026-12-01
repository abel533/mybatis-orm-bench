package bench.fw.xbatis;

import bench.core.UserView;
import cn.xbatis.db.annotations.Table;
import cn.xbatis.db.annotations.TableId;

import java.time.LocalDateTime;

@Table("t_user")
public class XbUser implements UserView {
    @TableId
    private Long id;
    private String name;
    private String email;
    private Integer age;
    private Long deptId;
    private Integer status;
    private LocalDateTime createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{id=" + id + ", name=" + name + ", deptId=" + deptId + "}";
    }
}
