package bench.fw.nativ;

import bench.core.UserDeptView;

public class UserDept extends User implements UserDeptView {
    private String deptName;

    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
}
