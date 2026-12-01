package bench.fw.tk;

import bench.core.UserDeptView;

public class TkUserDept extends TkUser implements UserDeptView {
    private String deptName;

    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
}
