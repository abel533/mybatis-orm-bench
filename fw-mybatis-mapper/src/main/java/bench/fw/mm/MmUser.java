package bench.fw.mm;

import bench.core.UserView;
import io.mybatis.provider.Entity;

import java.time.LocalDateTime;

@Entity.Table("t_user")
public class MmUser implements UserView {
    @Entity.Column(id = true, useGeneratedKeys = true, insertable = false)
    private Long id;
    @Entity.Column("name")
    private String name;
    @Entity.Column("email")
    private String email;
    @Entity.Column("age")
    private Integer age;
    @Entity.Column("dept_id")
    private Long deptId;
    @Entity.Column("status")
    private Integer status;
    @Entity.Column("create_time")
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
