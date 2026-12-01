package bench.fw.mm;

import bench.core.UserDeptView;

public class MmUserDept extends MmUser implements UserDeptView {
    private String deptName;

    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
}
