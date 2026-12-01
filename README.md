# MyBatis 扩展框架 xbatis 介绍

xbatis 是一个基于 MyBatis 扩展的 ORM 框架，作者 Ai东，Apache-2.0 协议，代码在 GitHub 和 Gitee 同步。11 月 5 日发布的 1.10.15 是目前的最新版，最低支持 JDK 8，提供 Spring Boot 2/3/4 和 Solon 的 starter。

它和通用 Mapper、MyBatis-Plus 一样，实体类加注解，Mapper 继承一个基础接口，单表的增删改查就不用写 SQL 了。区别在于查询 API 能写多表：`QueryChain` 里可以直接 `join` 另一张表、做子查询和 union，分页也是自己拼 count 语句，不经过 SQL 解析。官网首页把它概括成「写起来像直接写 SQL 一样简单」，还列了 DDL 自动化、多数据库同时兼容、逻辑删除带删除时间、动态默认值、多租户这些功能。

官方快速开始里的写法是这样：

```java
@Table
public class SysUser {
    @TableId
    private Integer id;
    private String userName;
    private Integer roleId;
    private LocalDateTime createTime;
    // getter / setter 省略
}

public interface SysUserMapper extends MybatisMapper<SysUser> {
}

// 单表条件 + 分页
Pager<SysUser> pager = QueryChain.of(sysUserMapper)
        .eq(SysUser::getId, 1)
        .like(SysUser::getUserName, "xxx")
        .paging(Pager.of(1, 10));

// 连表：按 roleId 关联 SysRole
Pager<SysUser> pager2 = QueryChain.of(sysUserMapper)
        .join(SysUser::getRoleId, SysRole::getId)
        .like(SysUser::getUserName, "abc")
        .paging(Pager.of(1));
```

连表查出来的字段可以映射到 VO 上，VO 用 `@ResultEntity` 指定主实体，其他表的字段用 `@ResultEntityField` 标出来源，select 的列由框架按 VO 字段自动生成。

增删改也各有一条链。`InsertChain` 支持 `INSERT ... VALUES` 和 `INSERT ... SELECT`，还能设置主键冲突时改成更新；`UpdateChain` 可以动态 set、让字段在原值上自增；`UpdateChain` 和 `DeleteChain` 在支持 RETURNING 的数据库上，可以直接拿回改动或删除的行。改写自官方文档的更新示例：

```java
UpdateChain.of(sysUserMapper)
        .update(SysUser.class)
        .set(SysUser::getUserName, "new name")
        .set(SysUser::getVersion, c -> c.plus(1))
        .eq(SysUser::getId, 1)
        .execute();
```

写搜索接口时，`forSearch(true)` 会一次打开忽略 null、忽略空字符串和自动 trim，条件参数为空就不拼进 SQL，不用再写一串 if 判断。

多数据库是它着重强调的方向。官方文档列出的已测试数据库有 MySQL、MariaDB、Oracle、DB2、H2、PostgreSQL、SQL Server、SQLite、OceanBase，以及达梦、人大金仓、瀚高等国产数据库。`dbAdapt` 可以按当前数据库拼不同的 SQL 片段，同一套代码可以同时连多种数据库。

官方文档对 xbatis 的定位是能应付九成左右的 SQL 需求，剩下的复杂 SQL 仍可以写在 XML 或 `@Select` 里，同样能自动分页，结果也能按实体或 VO 映射。

## 常用的几个 MyBatis 增强框架

通用 Mapper（tk.mybatis，仓库 abel533/Mapper）是 MyBatis 里第一个通用 Dao 框架，2014 年 11 月开源，同年 12 月在 Maven Central 发布 1.0.0。Mapper 接口继承 `Mapper<T>` 就有单表增删改查，实体类用 JPA 注解对应表和字段，条件查询用 `Example`，分页一般搭配 PageHelper。官方 README 写明它只支持单表操作，不支持通用的多表联合查询。目前 master 分支的 6.x 面向 Spring Boot 4 和 JDK 17，另有 5.x、4.3.x 分支对应 Spring Boot 3 和 2。

MyBatis-Plus（baomidou）2016 年在 Gitee 开源，官方的定位是在 MyBatis 的基础上只做增强不做改变，引入后原有的 MyBatis 用法不受影响。`BaseMapper` 和通用 Service 覆盖单表增删改查，条件用 `QueryWrapper`、`LambdaQueryWrapper` 构造，另外提供主键生成策略、ActiveRecord、代码生成器，以及分页、乐观锁、多租户、防止全表更新删除等插件。分页插件靠 JSqlParser 解析 SQL，从 3.5.9 起要单独引入解析模块。这几个框架里它的用户最多，GitHub 上约 1.75 万 star。

mybatis-mapper（io.mybatis）2020 年底开源，基于 mybatis-mapper/provider 实现，通用 Mapper 的 README 把它作为新项目的推荐版本。它完全作为 MyBatis 的扩展存在，不修改 MyBatis、mybatis-spring 和 Spring Boot starter 的代码，也不需要额外配置。继承基类 Mapper 就有通用方法，也可以把需要的方法复制组合成自己的基类 Mapper，另外提供 Service 层封装、ActiveRecord 模式和 Java SPI 扩展点。条件查询用 `wrapper()` 链式构造，分页同样搭配 PageHelper，要求 MyBatis 3.5.1 和 Java 8 以上。

xbatis 2024 年在 GitHub 开源，是这几个里最新的。和前三个相比，最大的不同是把多表查询放进了 API，分页也不依赖 SQL 解析，用法见上一节。

四个框架的写法和功能可以对照文档比较，运行时比原生 MyBatis 多花多少时间，就要放到同一台机器上实际跑一跑。下面用同一套数据和场景，把它们和手写 XML 的原生 MyBatis 放在一起测，先交代版本、环境和测试场景。

## 对比测试：版本、环境和场景

参加对比的是五种写法，都用 Maven Central 上的最新正式版：

| 框架 | 版本 | 发布日期 |
| --- | --- | --- |
| xbatis | 1.10.15 | 2026-11-05 |
| mybatis-mapper（io.mybatis） | 2.2.6 | 2025-04-14 |
| 通用 Mapper（tk.mybatis） | 6.0.0 | 2026-02-12 |
| MyBatis-Plus | 3.5.19 | 2026-11-30 |
| MyBatis 原生（XML 手写 SQL） | 3.5.19 | |

四个框架当前版本都基于 MyBatis 3.5.19 构建，原生组也统一用 3.5.19。每个框架单独打一个 jar，类路径互不影响。PageHelper 依赖 JSqlParser 4.7，MyBatis-Plus 3.5.19 依赖 JSqlParser 5.4，放进同一个工程会冲突。

测试机是一台云端容器：Intel Xeon 8 个逻辑核，15 GiB 内存，Debian 13，OpenJDK 21.0.13。数据库准备了两个：

1. H2 2.5.252 内存库，和压测代码在同一个 JVM 里，几乎没有网络和磁盘开销，测出来的差距主要来自框架自己。
2. PostgreSQL 17.12，装在同一台机器上，走 127.0.0.1，默认配置，代表带真实数据库的端到端耗时。

连接池统一用 HikariCP 7.1.0。测试表 `t_user` 1 万行、`t_dept` 100 行，每个场景开始前删表重建；写操作每轮结束后把新插入的行删掉、改过的值恢复，表不会越测越大。

| 场景 | 内容 |
| --- | --- |
| 主键查询 | `WHERE id = ?` |
| 条件列表 | `dept_id = ? AND age >= 40`，约 50 行 |
| 分页 | `status = 1` 按 id 排序，取第 N 页 20 条，含 count |
| 单条插入 | 插入非空字段，取回自增主键 |
| 批量插入 | 一次 100 行，用各框架推荐的批量方法 |
| 按主键更新 | 更新非空字段 |
| 两表连表 | `t_user JOIN t_dept`，约 100 行，映射到带部门名的 DTO |
| 大结果集 | 整表 1 万行映射成实体 |

每个框架用的都是自己常规的写法：xbatis 用 `getById`、`QueryChain`、内置 `paging` 和 `saveBatch`，连表用 `QueryChain.join` 加 VO；MyBatis-Plus 用 `LambdaQueryWrapper`、分页插件和 `BaseMapper.insert(Collection)`；mybatis-mapper 用 `wrapper()` 和 `insertList`，通用 Mapper 用 `Example` 和 `InsertListMapper`，这两个分页都用 PageHelper 6.1.1。MyBatis-Plus、mybatis-mapper、通用 Mapper 本身不提供连表 API，连表按各自文档的建议在 Mapper 接口里手写 `@Select`。

压测前会先把每个框架的所有场景跑一遍，和直接用 JDBC 查出来的结果逐项比对，包括行数、分页总数、7 个字段的值和连表的部门名，对不上就不往下测。

## 先把缓存关掉

MyBatis 有两层缓存，不处理的话测出来的是缓存速度。

二级缓存是 Mapper 级别的，开启后同一条查询会直接从缓存拿结果。这里全局设置 `cacheEnabled=false`，MyBatis 就不会再用 `CachingExecutor` 包装执行器，Mapper 上即使声明了缓存也不生效。xbatis 和 MyBatis-Plus 都重写了 `newExecutor`，同样按这个开关决定要不要包 `CachingExecutor`，五个框架也都没有额外的结果缓存。

一级缓存在 `SqlSession` 里，默认范围是 `SESSION`，同一个会话里同样的查询第二次直接返回缓存。正式压测做了两件事：`localCacheScope` 设成 `STATEMENT`，每条语句执行完就清空；每次操作新开一个 `SqlSession`，用完关闭，相当于 Spring 里每次调用一个事务。

JMH 设置：单线程，每个场景 2 个 fork，3 轮预热、5 轮测量，每轮 2 秒。测试机是共享的云容器，个别轮次会被其他负载拖慢，比如有一轮主键查询从 36 µs 跳到 20 ms，下面的表格都取 10 轮测量的中位数。

## H2：框架自身的开销

H2 内存库几乎没有 IO，表里的数字可以看成「框架做了多少额外的事」。单位是每次操作的耗时，括号里是相对 MyBatis 原生的倍数，越小越好。表头和图里用的是短名：Mapper 指通用 Mapper，plus 指 MyBatis-Plus，新Mapper 指 mybatis-mapper。

| 场景 | 原生 | xbatis | Mapper | plus | 新Mapper |
| --- | --- | --- | --- | --- | --- |
| 主键查询 | 5.68 µs | 8.72 µs（1.54） | 7.33 µs（1.29） | 7.91 µs（1.39） | 9.50 µs（1.67） |
| 条件列表 | 56.1 µs | 64.4 µs（1.15） | 78.9 µs（1.41） | 69.0 µs（1.23） | 81.7 µs（1.46） |
| 分页 | 1.33 ms | 1.48 ms（1.12） | 1.85 ms（1.39） | 2.19 ms（1.65） | 1.74 ms（1.31） |
| 单条插入 | 12.9 µs | 11.1 µs（0.86） | 14.9 µs（1.15） | 15.7 µs（1.22） | 18.6 µs（1.44） |
| 批量插入 100 行 | 1.09 ms | 0.34 ms（0.32） | 1.18 ms（1.09） | 1.38 ms（1.27） | 1.69 ms（1.56） |
| 按主键更新 | 9.90 µs | 10.5 µs（1.06） | 12.3 µs（1.24） | 14.5 µs（1.47） | 17.7 µs（1.79） |
| 两表连表 | 98.7 µs | 128.4 µs（1.30） | 105.5 µs（1.07） | 100.9 µs（1.02） | 100.9 µs（1.02） |
| 大结果集 1 万行 | 4.16 ms | 6.05 ms（1.45） | 6.19 ms（1.49） | 4.48 ms（1.08） | 4.45 ms（1.07） |

![](docs/images/chart-h2.png)

图：H2 内存库，各框架耗时相对 MyBatis 原生的倍数

几个比较明显的差别：

批量插入 100 行，xbatis 只要 0.34 ms，是原生 XML 的三分之一。原生、mybatis-mapper 和通用 Mapper 都靠 `<foreach>` 拼多行 VALUES，100 行 6 列就是 600 个占位符，MyBatis 每次都要重新解析一遍动态 SQL。xbatis 的 `saveBatch` 在 Java 代码里直接拼出 SQL，省掉了这一步。MyBatis-Plus 的 `insert(Collection)` 走的是 JDBC 批处理，逐行执行 INSERT，在 H2 上排在中间。

单条插入和按主键更新，xbatis 和原生基本持平，插入还略快一点。原生 XML 为了只写非空字段，用了 `<trim>` 加一串 `<if>`，同样要每次解析。

主键查询正好反过来，原生 XML 是一条静态 SQL，最快。四个框架慢 1.7 到 3.8 µs，多出来的时间花在 Mapper 代理、分页插件的拦截和每次组装 SQL 上。

连表和大结果集是 xbatis 偏慢的两项，分别是原生的 1.30 倍和 1.45 倍。1 万行整表映射，原生 4.16 ms，xbatis 6.05 ms，通用 Mapper 6.19 ms，mybatis-mapper 和 MyBatis-Plus 只多出 7% 到 8%。xbatis 用的是自己实现的结果集处理器，每行多出来的一点开销，到 1 万行就累积成接近 2 ms。

H2 的分页里 count 查询本身就要 1 ms 以上，所以倍数看着不大。分页插件额外花的时间到 PG 上会更清楚。

## PostgreSQL：加上真实数据库

| 场景 | 原生 | xbatis | Mapper | plus | 新Mapper |
| --- | --- | --- | --- | --- | --- |
| 主键查询 | 31.9 µs | 36.2 µs（1.14） | 34.8 µs（1.09） | 37.0 µs（1.16） | 37.3 µs（1.17） |
| 条件列表 | 118.3 µs | 130.3 µs（1.10） | 153.6 µs（1.30） | 136.7 µs（1.16） | 161.5 µs（1.36） |
| 分页 | 450 µs | 485 µs（1.08） | 982 µs（2.18） | 937 µs（2.08） | 801 µs（1.78） |
| 批量插入 100 行 | 1.71 ms | 0.78 ms（0.45） | 2.01 ms（1.17） | 2.55 ms（1.49） | 2.45 ms（1.43） |
| 两表连表 | 171.2 µs | 214.5 µs（1.25） | 188.7 µs（1.10） | 183.3 µs（1.07） | 192.1 µs（1.12） |
| 大结果集 1 万行 | 7.29 ms | 9.77 ms（1.34） | 9.86 ms（1.35） | 7.99 ms（1.10） | 8.26 ms（1.13） |

![](docs/images/chart-pg.png)

图：PostgreSQL 本机，各框架耗时相对 MyBatis 原生的倍数

有了网络往返和数据库执行，主键查询的差距缩小到 10% 到 17%，几微秒的框架开销被数据库耗时盖住了。真实项目里库在另一台机器上，差距还会更小。

分页是 PG 上差别最大的一项。xbatis 485 µs，比手写 count 加 LIMIT 只多 8%。PageHelper 和 MyBatis-Plus 分页插件多出 350 到 530 µs，原因是它们要拿原 SQL 用 JSqlParser 解析一遍，再生成 count 语句，压测时用 JMH 的栈采样也能看到大量 JSqlParser 的调用。xbatis 的查询本身就是对象结构，count 语句直接从对象生成，官方文档的对比表里把这一点写成「分页查询无 SQL 解析设计」。

批量插入 xbatis 仍然最快，0.78 ms。MyBatis-Plus 是逐行的 JDBC 批处理，PG 驱动有个 `reWriteBatchedInserts=true` 参数，能把批处理改写成多行 VALUES。补测打开这个参数后，MyBatis-Plus 从 2.55 ms 降到 2.24 ms，其他几种本来就是多行 VALUES，变化在波动范围内。

连表和大结果集，xbatis 在 PG 上依然是原生的 1.25 倍和 1.34 倍左右。

表里没有放 PG 的单条插入和按主键更新。这两项每次都要提交事务、等 WAL 刷盘，正式压测里同一框架的单次迭代能从 70 µs 跳到 600 µs。随后让五个框架交替再跑两轮，各家的中位数都落在 67 到 108 µs 之间，只有 mybatis-mapper 的一轮更新到了 150 µs，第二轮又回到 81 µs。同一个框架两轮之间能差 20% 以上，比框架之间的差别还大，所以这两项在 PG 上看不出谁快谁慢，H2 上的数字更能说明框架开销。

## 不关缓存会差多少

另外跑了一组对照：始终查同一个主键、同一组条件，比较三种会话设置。三组都关闭了二级缓存。

| 设置 | 原生 | xbatis | Mapper | plus | 新Mapper |
| --- | --- | --- | --- | --- | --- |
| 每次新会话，STATEMENT | 33.4 µs | 35.9 µs | 36.6 µs | 34.6 µs | 36.7 µs |
| 同一会话，STATEMENT | 31.6 µs | 36.4 µs | 34.1 µs | 35.7 µs | 36.1 µs |
| 同一会话，SESSION | 0.17 µs | 2.67 µs | 1.06 µs | 0.19 µs | 1.78 µs |

表：PostgreSQL，同一主键反复查询

![](docs/images/chart-cache.png)

图：纵轴为对数坐标，红色一组命中了一级缓存

前两行几乎一样，说明每次新开会话本身的成本很小，真正起作用的是 `localCacheScope`。换成 MyBatis 默认的 `SESSION` 以后，第二次起就不再访问数据库：原生从 33.4 µs 降到 0.17 µs，快了约 200 倍；MyBatis-Plus 快了约 185 倍；xbatis 只快了 13 倍，通用 Mapper 34 倍，mybatis-mapper 21 倍。

命中缓存之前，MyBatis 要先拿到最终 SQL 和参数来算缓存的键。原生 XML 和 MyBatis-Plus 的 `selectById` 都是启动时就生成好的静态 SQL，这一步几乎不花时间；另外三个框架每次都要先组装一遍 SQL，所以命中缓存也要 1 到 2.7 µs。

如果压测代码复用同一个 `SqlSession`，又沿用默认设置，测出来的是「谁组装 SQL 更快」，和数据库访问没有关系。按这组数据，xbatis 会显得比原生慢 15 倍，而关掉缓存后真实差距只有 7% 左右。条件列表也一样，原生在缓存下快了 68 倍，mybatis-mapper 只快了 8 倍。看别人的 ORM 压测，可以先看它有没有处理一级缓存。

## 启动和内存

每个框架起 10 个全新的 JVM，测构建 `SqlSessionFactory` 和第一次执行四类查询的时间，以及 Full GC 后多占用的内存，取中位数：

| 框架 | 构建工厂 | 首次查询 | 堆增量 | 元空间增量 | 新加载类 |
| --- | --- | --- | --- | --- | --- |
| 原生 | 88 ms | 71 ms | 0.8 MB | 5.9 MB | 985 |
| xbatis | 109 ms | 180 ms | 1.4 MB | 6.7 MB | 1153 |
| Mapper | 157 ms | 129 ms | 1.6 MB | 8.6 MB | 1375 |
| plus | 122 ms | 177 ms | 6.8 MB | 10.5 MB | 1595 |
| 新Mapper | 77 ms | 186 ms | 1.6 MB | 8.7 MB | 1419 |

四个框架的构建加首次查询都在 260 到 300 ms 之间，原生是 159 ms。四个框架里 xbatis 新加载的类最少，MyBatis-Plus 的堆增量最大，多出 6.8 MB。这里只有一个实体和一个 Mapper，实体多的项目差距会不同。

## xbatis 的长处

批量写入快。`saveBatch` 在 H2 上是原生 XML 的 0.32 倍，在 PG 上是 0.45 倍，五种写法里最快。单条插入和按主键更新在 H2 上和原生持平。

条件查询的开销小。条件列表在 H2 上是原生的 1.15 倍，PG 上 1.10 倍，四个框架里最低，`QueryChain` 拼条件的成本不高。

分页省事也快。不用另外装分页插件，count 语句由框架生成，不解析 SQL，PG 上分页只比手写多 8%，PageHelper 和 MyBatis-Plus 分页插件要多出 78% 到 118%。

count 语句会自动优化。官方文档的「SQL 自动优化」一节写明，count 时会去掉无用的 left join 和 order by，union 查询也做同样处理，几项优化都可以在单个查询上关闭。

连表能直接写在查询 API 里。另外三个框架遇到连表都要回到手写 SQL，xbatis 用 `join` 加 VO 注解就能完成，查询的列由 VO 字段决定，VO 还可以多层嵌套。官方文档里还列了子查询分页、union、复合主键、update 和 delete 的 returning、逻辑删除时自动填充删除时间、DDL 自动化等功能。

手写 SQL 也能用上框架功能。XML 和 `@Select` 写的查询同样可以自动分页，XML 的 returnType 也能按实体做映射，复杂的报表 SQL 不必全部改写成 API。

多数据库项目省事。官网的功能对比表里，同一个实体可以按数据库配置不同的 ID 自增方式，局部 SQL 可以按数据库写不同版本，常用函数也做了跨数据库封装。

启动轻。只有一个实体时，xbatis 新加载 1153 个类，四个框架里最少，堆增量 1.4 MB，仅次于原生。

## xbatis 的短处

读多行的场景偏慢。两表连表约 100 行，H2 上是原生的 1.30 倍，PG 上 1.25 倍；1 万行整表映射分别是 1.45 倍和 1.34 倍，同样的场景 mybatis-mapper 和 MyBatis-Plus 只多出 2% 到 13%。列表接口返回行数多的项目，要留意这一点。

每次调用都要组装 SQL。主键查询在 H2 上比原生多 3 µs，PG 上多 4 µs 左右，日常业务里感觉不到。缓存对照里命中一级缓存仍要 2.67 µs，是五个里最慢的。

社区小。截至 12 月 1 日，GitHub 上 186 个 star，Gitee 上 254 个；MyBatis-Plus 约 1.75 万，通用 Mapper 约 7400。提问主要靠 QQ 群，搜索引擎能找到的资料不多。项目更新很勤快，最近一次提交在 11 月 23 日。

文档以 Spring Boot 接入为主。不用 Spring 时怎么配置，要参考仓库里的测试代码。GitHub README 里 Spring Boot 3 的示例版本还写着 1.9.2-RC3-spring-boot3，Maven Central 上已经有 1.10.15-spring-boot3 和 1.10.15-spring-boot4。

它同样替换了 MyBatis 的 `Configuration`、执行器和结果集处理器，和 MyBatis-Plus 等框架放在同一个项目里时，先看官方文档里关于共存的说明。

## 压测代码

代码地址：https://github.com/abel533/mybatis-orm-bench

完整工程是一个 Maven 多模块项目，每个框架一个模块，`run.sh` 一键完成构建、记录机器信息、启动与内存测试、JMH 正式压测、缓存对照和结果汇总，原始 JSON 和柱状图都会写到 `results` 目录。只想看框架开销、不装 PostgreSQL 的话，用 `DBS=H2 ./run.sh`。在自己的机器上跑，绝对数值会不一样，几种写法之间的相对差距可以对照着看。

## 参考资料

1. xbatis 仓库：https://github.com/xbatis/xbatis
2. xbatis 和同类框架功能对比：https://xbatis.cn/zh-CN/intro/comparison.html
3. mybatis-mapper 仓库：https://github.com/mybatis-mapper/mapper
4. 通用 Mapper 仓库：https://github.com/abel533/Mapper
5. MyBatis-Plus 仓库：https://github.com/baomidou/mybatis-plus

---

工程结构、构建和运行方式见 [BUILD.md](BUILD.md)。
