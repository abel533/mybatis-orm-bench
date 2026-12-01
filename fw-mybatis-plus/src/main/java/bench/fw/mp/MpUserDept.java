package bench.fw.mp;

import bench.core.UserDeptView;

public class MpUserDept extends MpUser implements UserDeptView {
    private String deptName;

    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
}
