#!/usr/bin/env bash
# 一键运行：构建 -> 记录机器信息 -> 启动耗时/内存 -> JMH 正式压测 -> 缓存对照 -> 汇总
# 用法：./run.sh            完整跑（约 70~80 分钟）
#      QUICK=1 ./run.sh    快速冒烟（每项 1 次预热 1 次测量，只用于确认能跑通）
# 需要：JDK 17+、Maven 3.9+、本机 PostgreSQL（默认 127.0.0.1:5432/bench，用户 bench/bench，
#       可用 PG_URL / PG_USER / PG_PASSWORD 覆盖）。不想测 PG 时设 DBS=H2。
set -euo pipefail
cd "$(dirname "$0")"

FWS=${FWS:-"native xbatis mybatis-mapper tk-mapper mybatis-plus"}
DBS=${DBS:-"H2,PG"}
PG_URL=${PG_URL:-jdbc:postgresql://127.0.0.1:5432/bench}
PG_USER=${PG_USER:-bench}
PG_PASSWORD=${PG_PASSWORD:-bench}
STARTUP_RUNS=${STARTUP_RUNS:-10}
OUT=${OUT:-results/$(date +%Y%m%d-%H%M)}
PGPROPS="-Dpg.url=$PG_URL -Dpg.user=$PG_USER -Dpg.password=$PG_PASSWORD"

if [[ "${QUICK:-0}" == "1" ]]; then
  JMH_OPTS="-f 1 -wi 1 -w 1s -i 1 -r 1s"
  CACHE_OPTS="$JMH_OPTS"
  STARTUP_RUNS=2
else
  JMH_OPTS="-f 2 -wi 3 -w 2s -i 5 -r 2s"
  CACHE_OPTS="-f 1 -wi 3 -w 2s -i 5 -r 2s"
fi

mkdir -p "$OUT/raw"
echo ">> 构建"
mvn -q -B package -DskipTests

echo ">> 机器信息"
./scripts/machine-info.sh "$PG_URL" "$PG_USER" "$PG_PASSWORD" > "$OUT/machine.txt" 2>&1 || true
cat "$OUT/machine.txt"

jar_of() { echo "fw-$1/target/bench-fw-$1.jar"; }

echo ">> 启动耗时与内存（每个框架 $STARTUP_RUNS 个全新 JVM，H2）"
: > "$OUT/raw/startup.jsonl"
for i in $(seq 1 "$STARTUP_RUNS"); do
  for fw in $FWS; do   # 轮流跑，减少机器负载波动对某一个框架的影响
    java -Xms512m -Xmx512m -XX:+UseG1GC $PGPROPS -cp "$(jar_of "$fw")" bench.core.StartupProbe H2 >> "$OUT/raw/startup.jsonl"
  done
done

echo ">> 正式压测（NEW_SESSION + localCacheScope=STATEMENT + cacheEnabled=false）"
for fw in $FWS; do
  echo "   - $fw"
  java $PGPROPS -jar "$(jar_of "$fw")" 'bench.core.OrmBenchmark' -p db="$DBS" $JMH_OPTS \
    -jvmArgsAppend "-Xms2g -Xmx2g -XX:+UseG1GC $PGPROPS" -rf json -rff "$OUT/raw/orm-$fw.json" > "$OUT/raw/orm-$fw.log" 2>&1
done

echo ">> 缓存对照"
for fw in $FWS; do
  echo "   - $fw"
  java $PGPROPS -jar "$(jar_of "$fw")" 'bench.core.CacheBenchmark' -p db="$DBS" $CACHE_OPTS \
    -jvmArgsAppend "-Xms2g -Xmx2g -XX:+UseG1GC $PGPROPS" -rf json -rff "$OUT/raw/cache-$fw.json" > "$OUT/raw/cache-$fw.log" 2>&1
done

if [[ "$DBS" == *PG* ]]; then
  echo ">> 补充：PG 打开 reWriteBatchedInserts=true 后的批量插入"
  RW="-Dpg.url=${PG_URL}?reWriteBatchedInserts=true -Dpg.user=$PG_USER -Dpg.password=$PG_PASSWORD"
  for fw in $FWS; do
    echo "   - $fw"
    java $RW -jar "$(jar_of "$fw")" 'bench.core.OrmBenchmark.insertBatch100' -p db=PG $JMH_OPTS \
      -jvmArgsAppend "-Xms2g -Xmx2g -XX:+UseG1GC $RW" -rf json -rff "$OUT/raw/rewrite-$fw.json" > "$OUT/raw/rewrite-$fw.log" 2>&1
  done
fi

echo ">> 汇总"
python3 scripts/summarize.py "$OUT"
echo "完成，结果在 $OUT"
