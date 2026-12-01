package bench.fw.tk;

import bench.core.UserView;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import tk.mybatis.mapper.annotation.KeySql;

import java.time.LocalDateTime;

/** 列名按通用 Mapper 默认的驼峰转下划线规则映射（deptId -> dept_id） */
@Table(name = "t_user")
public class TkUser implements UserView {
    @Id
    @KeySql(useGeneratedKeys = true)
    @Column(insertable = false) // PG/H2 的自增列不能显式插 NULL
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
