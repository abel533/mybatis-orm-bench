package bench.core;

import javax.sql.DataSource;
import java.util.List;

/** 压测前校验各框架返回的结果和直接 JDBC 查出来的一致，防止某个实现少查或多查 */
public final class Verifier {
    private Verifier() {
    }

    public static void verify(OrmOps ops, DataSource ds) throws Exception {
        UserView u = (UserView) ops.selectById(42);
        check(UserView.matches(u, 42), ops, "selectById 字段映射不对: " + u);

        long expList = Db.count(ds, "SELECT COUNT(*) FROM t_user WHERE dept_id = 7 AND age >= " + Data.MIN_AGE);
        List<?> list = ops.listByCondition(7, Data.MIN_AGE);
        check(list.size() == expList, ops, "listByCondition 行数 " + list.size() + " != " + expList);

        long expTotal = Db.count(ds, "SELECT COUNT(*) FROM t_user WHERE status = 1");
        PageResult p = ops.page(1, 3, 20);
        check(p.total() == expTotal, ops, "page total " + p.total() + " != " + expTotal);
        check(p.rows().size() == 20, ops, "page rows " + p.rows().size());
        long firstId = ((UserView) p.rows().get(0)).getId();
        check(firstId == 54, ops, "page 第 3 页第一行应为 id=54，实际 " + firstId);

        long expJoin = Db.count(ds, "SELECT COUNT(*) FROM t_user u JOIN t_dept d ON u.dept_id = d.id WHERE u.dept_id = 7");
        List<?> join = ops.joinByDept(7);
        check(join.size() == expJoin, ops, "joinByDept 行数 " + join.size() + " != " + expJoin);
        UserDeptView j0 = (UserDeptView) join.get(0);
        check("dept_7".equals(j0.getDeptName()) && UserView.matches(j0, j0.getId()), ops, "joinByDept 映射不对");

        long all = Db.count(ds, "SELECT COUNT(*) FROM t_user");
        List<?> allRows = ops.listAll();
        check(allRows.size() == all, ops, "listAll 行数不对");
        check(UserView.matches((UserView) allRows.get(allRows.size() - 1), ((UserView) allRows.get(allRows.size() - 1)).getId()), ops, "listAll 映射不对");

        long before = Db.count(ds, "SELECT COUNT(*) FROM t_user");
        long id = ops.insertOne(1);
        check(id > Data.USERS, ops, "insertOne 没拿到自增主键: " + id);
        int n = ops.insertBatch(100, 2);
        long after = Db.count(ds, "SELECT COUNT(*) FROM t_user");
        check(after - before == 101, ops, "insert 行数不对: " + (after - before) + " (batch 返回 " + n + ")");
        int upd = ops.updateById(42, 3);
        check(Db.count(ds, "SELECT COUNT(*) FROM t_user WHERE id = 42 AND name = '" + Data.newName(3) + "'") == 1,
                ops, "updateById 未生效, 返回 " + upd);
        Db.cleanup(ds);
        check(Db.count(ds, "SELECT COUNT(*) FROM t_user") == Data.USERS, ops, "cleanup 失败");
    }

    private static void check(boolean ok, OrmOps ops, String msg) {
        if (!ok) {
            throw new IllegalStateException("[" + ops.name() + "] " + msg);
        }
    }
}
