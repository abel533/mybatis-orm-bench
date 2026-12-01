# 构建与运行说明

本文件是压测工程的技术说明：版本、环境、场景、缓存设置、公平性处理、运行方式和目录结构。文章正文见 [README.md](README.md)。

同一张表、同一份数据、同一个连接池，五种写法各跑一遍 JMH。重点是排除 MyBatis 一级、二级缓存对结果的影响，并单独给出一组缓存对照，看缓存能把结果测偏多少。

## 版本

| 组件 | 版本 | Maven Central 发布日期 |
|---|---|---|
| xbatis（cn.xbatis:xbatis-core） | 1.10.15 | 2026-11-05 |
| mybatis-mapper（io.mybatis:mybatis-mapper） | 2.2.6 | 2025-04-14 |
| 通用 Mapper（tk.mybatis:mapper-core / mapper-base） | 6.0.0 | 2026-02-12 |
| MyBatis-Plus（com.baomidou:mybatis-plus-extension + mybatis-plus-jsqlparser） | 3.5.19 | 2026-11-30 |
| MyBatis（五组统一） | 3.5.19 | 四个框架当前版本都基于 3.5.19 构建，原生组也用 3.5.19（3.6.0 已发布，但框架尚未跟进） |
| PageHelper（mybatis-mapper、通用 Mapper 分页用） | 6.1.1 | |
| HikariCP | 7.1.0 | |
| H2 | 2.5.252 | |
| PostgreSQL JDBC | 42.7.15 | |
| JMH | 1.37 | |

每个框架单独一个 Maven 模块、单独打一个 jar（`fw-*/target/bench-fw-*.jar`），类路径互不干扰。PageHelper 依赖 JSqlParser 4.7，MyBatis-Plus 3.5.19 依赖 JSqlParser 5.4，放一个 jar 里会冲突，这也是分模块的原因之一。

## 测试环境

见 `results/<时间>/machine.txt`，本次（results/20261201-full）：

- CPU：Intel Xeon（虚拟化容器，8 个逻辑核，每核 1 线程），15 GiB 内存
- 系统：Debian GNU/Linux 13 (trixie)，内核 6.12
- JDK：OpenJDK 21.0.13.1，JMH fork JVM 参数 `-Xms2g -Xmx2g -XX:+UseG1GC`
- 数据库：
  - H2 2.5.252 内存库（与压测同一个 JVM，几乎没有 IO，主要反映框架自身开销）
  - PostgreSQL 17.12，本机 127.0.0.1 TCP，默认配置（shared_buffers=128MB）
- 连接池：HikariCP 7.1.0，maximumPoolSize=4，autoCommit=true
- 机器是共享的云端容器，绝对数值会有波动，看相对差距即可

## 数据和场景

- `t_dept` 100 行，`t_user` 10000 行（7 个字段：id 自增、name、email、age、dept_id、status、create_time），dept_id 和 status 上有索引
- 每个 JMH trial 开始时删表重建、重新造数；写操作每轮迭代结束后删除新插入的行、恢复被 update 改过的值（PG 再 VACUUM ANALYZE），表不会越测越大

| 场景 | SQL 语义 | 说明 |
|---|---|---|
| selectById | `WHERE id = ?` | 主键在 1..10000 里按固定步长跳着取，五个框架顺序相同 |
| listByCondition | `WHERE dept_id = ? AND age >= 40 ORDER BY id` | 约 50 行 |
| page | `WHERE status = 1 ORDER BY id` 第 N 页 20 行 | 含一次 count，总数 7500 |
| insertOne | 插入非空字段，取回自增主键 | |
| insertBatch100 | 一次插入 100 行 | 各框架推荐的批量方式，见下表 |
| updateById | 按主键更新非空字段 | |
| joinByDept | `t_user JOIN t_dept WHERE u.dept_id = ? ORDER BY u.id` | 约 100 行，映射到带 deptName 的 DTO |
| listAll10k | 整表 10000 行 | 大结果集映射 |

各框架的具体写法：

| 框架 | 查询/条件 | 分页 | 批量插入 | 连表 |
|---|---|---|---|---|
| MyBatis 原生 | XML 手写 SQL（条件用 `<where><if>`，插入/更新用 `<trim>/<set><if>`） | 手写 COUNT + LIMIT/OFFSET | XML `foreach` 多行 VALUES | XML 手写 JOIN |
| xbatis | `getById` / `QueryChain` / `save` / `update` | 内置 `paging(Pager)` | `saveBatch`（多行 VALUES） | `QueryChain.join` + `@ResultEntity` VO |
| mybatis-mapper | `selectByPrimaryKey` / `wrapper()` / `insertSelective` / `updateByPrimaryKeySelective` | PageHelper | `ListMapper.insertList`（多行 VALUES） | Mapper 接口里手写 `@Select` |
| 通用 Mapper | `selectByPrimaryKey` / `Example` / `insertSelective` / `updateByPrimaryKeySelective` | PageHelper | `special.InsertListMapper.insertList`（多行 VALUES，回填主键） | Mapper 接口里手写 `@Select` |
| MyBatis-Plus | `selectById` / `LambdaQueryWrapper` / `insert` / `updateById` | `PaginationInnerInterceptor` | `BaseMapper.insert(Collection)`（BATCH 执行器，逐行 INSERT 的 JDBC 批处理） | Mapper 接口里手写 `@Select` |

mybatis-mapper、MyBatis-Plus、通用 Mapper 本身不提供连表 API，按各自文档推荐的方式在 Mapper 里手写 SQL。PG 和 H2 的自增列不能显式插入 NULL，所以 mybatis-mapper 的主键加了 `insertable = false`，通用 Mapper 的主键加了 `@Column(insertable = false)`，否则 `insertList` / `insertSelective` 会把 id 列写成 NULL。

压测开始前 `Verifier` 会对每个框架跑一遍所有场景，用 JDBC 查出来的期望值逐项比对（行数、总数、分页第一行 id、7 个字段的值、连表的部门名、插入行数、更新是否生效），对不上直接失败，避免某个实现少查了列或者漏了条件。

## 缓存设置

正式压测（`OrmBenchmark`）对五个框架统一设置：

- `cacheEnabled=false`：二级缓存全关。MyBatis 不再用 `CachingExecutor` 包装执行器，Mapper 上即使声明了 `<cache>` 也不生效。五个框架都没有自带额外的结果缓存；xbatis 和 MyBatis-Plus 重写的 `newExecutor` 同样按 cacheEnabled 决定是否包 `CachingExecutor`。压测代码在初始化后断言 cacheEnabled=false、localCacheScope 符合预期
- `localCacheScope=STATEMENT`：一级缓存在每条语句执行完就清空
- 每次操作新开一个 `SqlSession`，用完关闭（相当于 Spring 里每次调用一个事务）

另外有一组对照（`CacheBenchmark`），始终查同一个主键 / 同一组条件：

| 模式 | 会话 | localCacheScope |
|---|---|---|
| NEW_SESSION | 每次新开 | STATEMENT |
| SHARED_STATEMENT | 同一个会话反复用 | STATEMENT |
| SHARED_SESSION | 同一个会话反复用 | SESSION（MyBatis 默认值） |

SHARED_SESSION 下第二次起直接命中一级缓存，不访问数据库，测出来的是缓存查找的耗时。

## 其他公平性处理

- 日志统一走 slf4j-nop，MyBatis `logImpl=NoLoggingImpl`。通用 Mapper 6.0.0 的 mapper-core / mapper-base 把 logback-classic 声明成 compile 依赖，这里排除掉
- xbatis 按官方测试和 starter 的做法用 `MybatisDatabaseIdProvider` 设置 databaseId，关闭 banner；MyBatis-Plus 关闭 banner，分页插件显式指定 DbType
- MyBatis-Plus 的批量插入会自己从 SqlSessionFactory 开一个 BATCH 会话并提交，这是它的实现方式，没有改
- PG 的批量插入额外补了一组 `reWriteBatchedInserts=true`（PG 驱动把 JDBC 批处理改写成多行 VALUES，主要影响 MyBatis-Plus 这种逐行批处理）
- JMH：正式压测 2 个 fork × 3 轮预热（每轮 2 秒）× 5 轮测量（每轮 2 秒），单线程，AverageTime；缓存对照 1 个 fork
- 汇总表取全部测量轮次的中位数。测试机是共享云容器，偶尔有个别轮次被其他负载拖慢，中位数比均值稳；JMH 的均值 ± 误差、最小/最大值在 summary.md 末尾的明细表里

## 实际执行的 SQL

`scripts/SqlProbe.java` 用 H2 的 TRACE 输出各框架实际发给数据库的 SQL（用法见文件头注释）。本次观察到：

- 五种写法的 SELECT / INSERT / UPDATE 语义一致，分页 count 语句均已去掉 ORDER BY
- mybatis-mapper 2.2.6 的 `updateByPrimaryKeySelective` 在 id 非空时会生成 `SET id = ?, name = ?, ...`（把主键也写进 SET），其余框架的 UPDATE 不含主键列
- PageHelper / MyBatis-Plus 分页插件每次用 JSqlParser 解析原 SQL 生成 count 语句（JMH `-prof stack` 可见大量 JSqlParser 栈帧）；xbatis 由查询对象直接生成 count，不解析 SQL

## 运行

```bash
# 准备 PostgreSQL（Debian/Ubuntu 示例）
sudo apt-get install -y postgresql maven
sudo -u postgres psql -c "CREATE USER bench WITH PASSWORD 'bench';" -c "CREATE DATABASE bench OWNER bench;"

# 完整运行，约 70~80 分钟
./run.sh

# 只测 H2，不需要 PostgreSQL
DBS=H2 ./run.sh

# 冒烟测试（每项 1 秒，只确认能跑通）
QUICK=1 ./run.sh

# 指定 PG 连接、只测部分框架
PG_URL=jdbc:postgresql://10.0.0.5:5432/bench PG_USER=u PG_PASSWORD=p FWS="native xbatis" ./run.sh
```

结果写到 `results/<时间>/`：

- `machine.txt` 机器信息
- `raw/orm-*.json`、`raw/cache-*.json`、`raw/rewrite-*.json` JMH 原始结果，`raw/*.log` JMH 完整输出
- `raw/startup.jsonl` 启动探针每次的原始输出
- `summary.md` 汇总表，`chart-*.png` 柱状图

单独跑某个框架某个场景：

```bash
mvn -q package -DskipTests
java -jar fw-xbatis/target/bench-fw-xbatis.jar 'OrmBenchmark.page' -p db=H2 -f 1 -wi 3 -i 5
java -cp fw-xbatis/target/bench-fw-xbatis.jar bench.core.StartupProbe H2
```

## 目录

```
bench-core/         公共部分：OrmOps 接口、建表造数、校验、JMH 基准、启动探针
fw-native/          MyBatis 原生（XML）
fw-xbatis/          xbatis
fw-mybatis-mapper/  mybatis-mapper
fw-tk-mapper/       通用 Mapper
fw-mybatis-plus/    MyBatis-Plus
scripts/            机器信息、结果汇总与画图
results/            每次运行的结果
docs/images/        README 文章用到的图（由 scripts/summarize.py 生成后拷入）
run.sh              一键运行
README.md           文章正文
BUILD.md            本文件
```

图表的短名：Mapper = 通用 Mapper（tk.mybatis），plus = MyBatis-Plus，新Mapper = mybatis-mapper（io.mybatis）。

## 本次结果

见 `results/20261201-full/summary.md`（汇总表、明细、图表）和 `results/20261201-full/recheck-pg-writes.md`（PG 单条写入复核）。

PG 上的单条插入、按主键更新每次都要提交并等 WAL 刷盘，受磁盘和同机其他负载影响很大，正式压测里五个框架又不在同一时间段跑，所以另用 `scripts/recheck-pg-writes.sh` 让五个框架交替跑两轮复核。
