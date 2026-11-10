#!/usr/bin/env bash
# 跑带数据库的集成测试（src/test/java/**/*IT.java）。
#   scripts/run-it.sh                       # 全部
#   scripts/run-it.sh -Dtest=SubmitRaceIT   # 只跑一个类
# 数据库账号读项目根目录的 setenv.sh（和 run-tomcat.sh 一样）；测试用单独的 adaptive_practice_test 库，
# 每次运行按 sql/schema.sql 删掉重建，不碰开发库 adaptive_practice。账号需要有建库和建触发器的权限。
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
if [[ ! -f "$ROOT/setenv.sh" ]]; then
  echo "缺少 $ROOT/setenv.sh，请先：cp setenv.sh.example setenv.sh 并填写数据库配置" >&2
  exit 1
fi
# shellcheck disable=SC1091
source "$ROOT/setenv.sh"
cd "$ROOT"
exec mvn -q -Pit test "$@"
