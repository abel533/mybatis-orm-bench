#!/usr/bin/env python3
"""把 results/<时间>/raw 下的 JMH JSON 和启动探针输出汇总成 summary.md 和柱状图。"""
import json, statistics, sys
from pathlib import Path

out = Path(sys.argv[1])
raw = out / "raw"
FWS = ["native", "xbatis", "tk-mapper", "mybatis-plus", "mybatis-mapper"]
# 短名：Mapper = 通用 Mapper(tk.mybatis)，plus = MyBatis-Plus，新Mapper = mybatis-mapper(io.mybatis)
LABEL = {"native": "原生", "xbatis": "xbatis", "tk-mapper": "Mapper", "mybatis-plus": "plus",
         "mybatis-mapper": "新Mapper"}
SCEN = [("selectById", "主键查询"), ("listByCondition", "条件列表(~50行)"), ("page", "分页(count+20行)"),
        ("insertOne", "单条插入"), ("insertBatch100", "批量插入100行"), ("updateById", "按主键更新"),
        ("joinByDept", "两表连表(~100行)"), ("listAll10k", "大结果集1万行")]


def load(prefix):
    data = {}
    for fw in FWS:
        f = raw / f"{prefix}-{fw}.json"
        if not f.exists() or f.stat().st_size == 0:
            continue
        for r in json.loads(f.read_text()):
            name = r["benchmark"].rsplit(".", 1)[1]
            params = r.get("params", {})
            m = r["primaryMetric"]
            its = sorted(x for fork in m["rawData"] for x in fork)
            med = statistics.median(its)
            # (中位数, 最小, 最大, JMH 均值, JMH 误差, 迭代数)
            data[(fw, name, params.get("db"), params.get("mode"))] = (med, its[0], its[-1], m["score"], m["scoreError"], len(its))
    return data


def fmt(v):
    if not isinstance(v, (int, float)) or v != v:
        return "n/a"
    if v >= 1000:
        return f"{v/1000:.2f} ms"
    return f"{v:.1f} µs" if v >= 10 else f"{v:.2f} µs"


lines = ["# 压测结果汇总", "",
         "数值为每次操作耗时（越小越好）。主表取所有测量轮次（2 fork × 5 轮 = 10 个值）的中位数，括号内为相对 MyBatis 原生的倍数。",
         "测试机是共享云容器，偶尔有几轮被其他负载拖慢，中位数比 JMH 默认的均值更稳；均值、误差和最小/最大值见文末明细表。", ""]
orm = load("orm")
for db in ["H2", "PG"]:
    if not any(k[2] == db for k in orm):
        continue
    lines += [f"## 正式压测：{db}", "", "| 场景 | " + " | ".join(LABEL[f] for f in FWS) + " |",
              "|---|" + "---|" * len(FWS)]
    for key, zh in SCEN:
        base = orm.get(("native", key, db, None))
        cells = []
        for fw in FWS:
            v = orm.get((fw, key, db, None))
            if not v:
                cells.append("-")
                continue
            ratio = f"（{v[0]/base[0]:.2f}x）" if base else ""
            cells.append(f"{fmt(v[0])}{ratio}")
        lines.append(f"| {zh} | " + " | ".join(cells) + " |")
    lines.append("")

cache = load("cache")
if cache:
    lines += ["## 缓存对照（同一主键 / 同一条件反复查）", "",
              "| 数据库 | 场景 | 框架 | 每次新会话+STATEMENT | 同一会话+STATEMENT | 同一会话+SESSION | SESSION 比新会话快 |",
              "|---|---|---|---|---|---|---|"]
    for db in ["H2", "PG"]:
        for key, zh in [("sameIdSelect", "主键查询"), ("sameConditionList", "条件列表")]:
            for fw in FWS:
                a = cache.get((fw, key, db, "NEW_SESSION"))
                b = cache.get((fw, key, db, "SHARED_STATEMENT"))
                c = cache.get((fw, key, db, "SHARED_SESSION"))
                if not (a and b and c):
                    continue
                lines.append(f"| {db} | {zh} | {LABEL[fw]} | {fmt(a[0])} | {fmt(b[0])} | {fmt(c[0])} | {a[0]/c[0]:.0f} 倍 |")
    lines.append("")

rw = load("rewrite")
if rw:
    lines += ["## 补充：PG 连接串加 reWriteBatchedInserts=true 后的批量插入 100 行", "",
              "| 框架 | 默认连接串 | reWriteBatchedInserts=true |", "|---|---|---|"]
    for fw in FWS:
        a = orm.get((fw, "insertBatch100", "PG", None))
        b = rw.get((fw, "insertBatch100", "PG", None))
        if a and b:
            lines.append(f"| {LABEL[fw]} | {fmt(a[0])} | {fmt(b[0])} |")
    lines.append("")

st = raw / "startup.jsonl"
if st.exists():
    rows = [json.loads(l) for l in st.read_text().splitlines() if l.startswith("{")]
    lines += ["## 启动与内存（H2，每个框架多个全新 JVM 取中位数）", "",
              "| 框架 | 构建 SqlSessionFactory | 首次执行 4 类查询 | 合计 | 堆增量 | 元空间增量 | 新加载类数 | 样本数 |",
              "|---|---|---|---|---|---|---|---|"]
    name2fw = {"mybatis-native": "native"}
    for fw in FWS:
        rs = [r for r in rows if name2fw.get(r["framework"], r["framework"]) == fw]
        if not rs:
            continue
        med = lambda k: statistics.median(r[k] for r in rs)
        lines.append(f"| {LABEL[fw]} | {med('initMs'):.0f} ms | {med('firstQueriesMs'):.0f} ms | "
                     f"{statistics.median(r['initMs'] + r['firstQueriesMs'] for r in rs):.0f} ms | "
                     f"{med('heapDeltaKB')/1024:.1f} MB | {med('metaspaceDeltaKB')/1024:.1f} MB | {med('classesLoaded'):.0f} | {len(rs)} |")
    lines.append("")

if orm:
    lines += ["## 明细：JMH 均值 ± 99.9% 误差，及测量轮次的最小/中位/最大值", "",
              "| 数据库 | 场景 | 框架 | 均值 ± 误差 | 最小 | 中位 | 最大 | 轮次 |", "|---|---|---|---|---|---|---|---|"]
    for db in ["H2", "PG"]:
        for key, zh in SCEN:
            for fw in FWS:
                v = orm.get((fw, key, db, None))
                if v:
                    lines.append(f"| {db} | {zh} | {LABEL[fw]} | {fmt(v[3])} ± {fmt(v[4])} | {fmt(v[1])} | {fmt(v[0])} | {fmt(v[2])} | {v[5]} |")
    lines.append("")

(out / "summary.md").write_text("\n".join(lines), encoding="utf-8")
print("\n".join(lines))

# 柱状图
try:
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from matplotlib import font_manager
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", "/usr/share/fonts/opentype/noto/NotoSerifCJK-Regular.ttc"]:
        if Path(p).exists():
            font_manager.fontManager.addfont(p)
            plt.rcParams["font.family"] = font_manager.FontProperties(fname=p).get_name()
            break
    plt.rcParams["axes.unicode_minus"] = False
    COLOR = {"native": "#9aa5b1", "xbatis": "#e8590c", "mybatis-mapper": "#1c7ed6", "tk-mapper": "#2f9e44", "mybatis-plus": "#7048e8"}
    for db in ["H2", "PG"]:
        if not any(k[2] == db for k in orm):
            continue
        fig, ax = plt.subplots(figsize=(10, 5.2), dpi=150)
        n = len(FWS)
        w = 0.8 / n
        for i, fw in enumerate(FWS):
            ys = []
            for key, _ in SCEN:
                v = orm.get((fw, key, db, None)); b = orm.get(("native", key, db, None))
                ys.append(v[0] / b[0] if v and b else 0)
            xs = [j + (i - (n - 1) / 2) * w for j in range(len(SCEN))]
            ax.bar(xs, ys, w, label=LABEL[fw], color=COLOR[fw])
        ax.axhline(1, color="#444", lw=0.8, ls="--")
        ax.set_xticks(range(len(SCEN)))
        ax.set_xticklabels([zh for _, zh in SCEN], fontsize=9)
        ax.set_ylabel("耗时 / MyBatis 原生（越低越好）")
        ax.set_title(f"{'H2 内存库（主要是框架自身开销）' if db == 'H2' else 'PostgreSQL 17 本机（端到端）'}", fontsize=12)
        ax.legend(fontsize=9, ncol=5, loc="upper center", bbox_to_anchor=(0.5, -0.1), frameon=False)
        ax.spines[["top", "right"]].set_visible(False)
        fig.tight_layout()
        fig.savefig(out / f"chart-{db.lower()}.png")
        plt.close(fig)
    if cache:
        fig, ax = plt.subplots(figsize=(10, 4.6), dpi=150)
        modes = [("NEW_SESSION", "每次新会话+STATEMENT"), ("SHARED_STATEMENT", "同一会话+STATEMENT"), ("SHARED_SESSION", "同一会话+SESSION")]
        mc = ["#495057", "#adb5bd", "#e03131"]
        n = len(modes); w = 0.8 / n
        for i, (m, zh) in enumerate(modes):
            ys = [cache.get((fw, "sameIdSelect", "PG", m), (0,))[0] for fw in FWS]
            xs = [j + (i - (n - 1) / 2) * w for j in range(len(FWS))]
            ax.bar(xs, ys, w, label=zh, color=mc[i])
        ax.set_yscale("log")
        ax.set_xticks(range(len(FWS)))
        ax.set_xticklabels([LABEL[f] for f in FWS], fontsize=9)
        ax.set_ylabel("每次耗时 µs（对数坐标）")
        ax.set_title("PostgreSQL：同一主键反复查，一级缓存的影响", fontsize=12)
        ax.legend(fontsize=9, ncol=3, loc="upper center", bbox_to_anchor=(0.5, -0.1), frameon=False)
        ax.spines[["top", "right"]].set_visible(False)
        fig.tight_layout()
        fig.savefig(out / "chart-cache.png")
        plt.close(fig)
except Exception as e:  # 画图失败不影响表格
    print("画图失败:", e)
