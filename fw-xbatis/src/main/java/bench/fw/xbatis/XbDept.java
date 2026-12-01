package bench.fw.xbatis;

import cn.xbatis.db.annotations.Table;
import cn.xbatis.db.annotations.TableId;

@Table("t_dept")
public class XbDept {
    @TableId
    private Long id;
    private String name;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
