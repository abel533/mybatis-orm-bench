#!/usr/bin/env bash
# 复核：PG 单条写入（insertOne/updateById）受 WAL 刷盘影响大，正式压测里各框架不在同一时间段跑。
# 这里五个框架交替跑两轮，看差距是否稳定。用法：scripts/recheck-pg-writes.sh results/<时间>
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=${1:?结果目录}
PG_URL=${PG_URL:-jdbc:postgresql://127.0.0.1:5432/bench}; PG_USER=${PG_USER:-bench}; PG_PASSWORD=${PG_PASSWORD:-bench}
P="-Dpg.url=$PG_URL -Dpg.user=$PG_USER -Dpg.password=$PG_PASSWORD"
mkdir -p "$OUT/raw/recheck"
for round in 1 2; do
  ORDER="native xbatis mybatis-mapper tk-mapper mybatis-plus"
  [[ $round == 2 ]] && ORDER="mybatis-plus tk-mapper mybatis-mapper xbatis native"
  for fw in $ORDER; do
    echo "round $round $fw"
    java -jar "fw-$fw/target/bench-fw-$fw.jar" 'OrmBenchmark.(insertOne|updateById)$' -p db=PG -f 1 -wi 3 -w 2s -i 5 -r 2s \
      -jvmArgsAppend "-Xms2g -Xmx2g -XX:+UseG1GC $P" -rf json -rff "$OUT/raw/recheck/r$round-$fw.json" > "$OUT/raw/recheck/r$round-$fw.log" 2>&1
  done
done
python3 - "$OUT" <<'PY'
import json,statistics,sys,glob,os
out=sys.argv[1]; rows={}
for f in sorted(glob.glob(f"{out}/raw/recheck/r*-*.json")):
    rnd,fw=os.path.basename(f)[:-5].split('-',1)
    for r in json.load(open(f)):
        b=r['benchmark'].rsplit('.',1)[1]
        rows.setdefault((b,fw),{})[rnd]=statistics.median(x for k in r['primaryMetric']['rawData'] for x in k)
lines=["| 场景 | 框架 | 第 1 轮中位数 | 第 2 轮中位数 |","|---|---|---|---|"]
for (b,fw),v in sorted(rows.items()):
    lines.append(f"| {b} | {fw} | {v.get('r1',0):.1f} µs | {v.get('r2',0):.1f} µs |")
open(f"{out}/recheck-pg-writes.md","w").write("# PG 单条写入复核（五个框架交替跑两轮）\n\n"+"\n".join(lines)+"\n")
print("\n".join(lines))
PY
