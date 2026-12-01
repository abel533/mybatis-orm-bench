#!/usr/bin/env bash
# 记录压测机器信息
PG_URL=${1:-}; PG_USER=${2:-bench}; PG_PASSWORD=${3:-bench}
echo "日期: $(date '+%Y-%m-%d %H:%M %Z')"
echo "CPU: $(lscpu | sed -n 's/^Model name: *//p' | head -1)"
echo "逻辑核数: $(nproc)"
lscpu | grep -E '^(Thread|Core|Socket|CPU MHz|L3)' | sed 's/  */ /g'
echo "内存: $(free -h | awk '/^Mem:/{print $2" 总量, "$7" 可用(开始时)"}')"
echo "系统: $(. /etc/os-release; echo "$PRETTY_NAME") / 内核 $(uname -r)"
systemd-detect-virt 2>/dev/null | sed 's/^/虚拟化: /' || true
echo "JDK: $(java -version 2>&1 | head -2 | tr '\n' ' ')"
echo "Maven: $(mvn -v 2>/dev/null | head -1 | sed 's/\x1b\[[0-9;]*m//g')"
if [[ -n "$PG_URL" ]] && command -v psql >/dev/null; then
  HOSTPORT=$(echo "$PG_URL" | sed -E 's#jdbc:postgresql://([^/]+)/([^?]+).*#\1 \2#')
  H=${HOSTPORT%%:*}; REST=${HOSTPORT#*:}; P=${REST%% *}; D=${REST#* }
  echo "PostgreSQL: $(PGPASSWORD=$PG_PASSWORD psql -h "$H" -p "$P" -U "$PG_USER" -d "$D" -Atc 'select version()' 2>/dev/null)"
  echo "PostgreSQL shared_buffers: $(PGPASSWORD=$PG_PASSWORD psql -h "$H" -p "$P" -U "$PG_USER" -d "$D" -Atc 'show shared_buffers' 2>/dev/null)（与 JMH 同机，走 127.0.0.1 TCP）"
fi
echo "H2: 2.5.252 内存库 jdbc:h2:mem:bench（与 JMH 同一个 JVM）"
echo "连接池: HikariCP 7.1.0，maximumPoolSize=4，autoCommit=true"
