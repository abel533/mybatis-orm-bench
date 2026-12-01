package bench.fw.xbatis;

import bench.core.UserDeptView;
import cn.xbatis.db.annotations.ResultEntity;
import cn.xbatis.db.annotations.ResultEntityField;

/** 连表结果：继承 XbUser 拿到用户字段，deptName 来自 XbDept.name */
@ResultEntity(XbUser.class)
public class XbUserDept extends XbUser implements UserDeptView {

    @ResultEntityField(target = XbDept.class, property = "name")
    private String deptName;

    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
}
