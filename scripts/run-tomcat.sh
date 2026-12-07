#!/usr/bin/env bash
# 本地开发：打包 WAR，部署到项目内独立的 Tomcat 实例（.tomcat/，不影响系统里其他 Tomcat），前台运行。
#   scripts/run-tomcat.sh            # 默认 http://localhost:8090/adaptive-practice/
#   PORT=8081 scripts/run-tomcat.sh
# 需要：Tomcat 10.1（CATALINA_HOME 指向它；Homebrew 安装的 tomcat@10 会自动识别）、项目根目录的 setenv.sh。
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PORT="${PORT:-8090}"
SHUTDOWN_PORT="${SHUTDOWN_PORT:--1}"

if [[ -z "${CATALINA_HOME:-}" ]]; then
  if command -v brew >/dev/null && [[ -d "$(brew --prefix)/opt/tomcat@10/libexec" ]]; then
    CATALINA_HOME="$(brew --prefix)/opt/tomcat@10/libexec"
  else
    echo "请设置 CATALINA_HOME 指向 Tomcat 10.1 安装目录" >&2
    exit 1
  fi
fi
export CATALINA_HOME

if [[ ! -f "$ROOT/setenv.sh" ]]; then
  echo "缺少 $ROOT/setenv.sh，请先：cp setenv.sh.example setenv.sh 并填写数据库配置" >&2
  exit 1
fi

export CATALINA_BASE="$ROOT/.tomcat"
if [[ ! -d "$CATALINA_BASE/conf" ]]; then
  mkdir -p "$CATALINA_BASE"/{bin,logs,temp,webapps,work}
  # -L：Homebrew 的 conf 是符号链接，必须复制真实文件，不能改到系统 Tomcat 的配置
  cp -RL "$CATALINA_HOME/conf" "$CATALINA_BASE/conf"
fi
# 每次都按 PORT 重写端口；前台运行默认 SHUTDOWN_PORT=-1（禁用关闭端口），避免和已在运行的 8080/8005/8015 冲突
sed -E -e "s/port=\"[0-9]+\" shutdown=/port=\"$SHUTDOWN_PORT\" shutdown=/" \
       -e "s/Connector port=\"[0-9]+\" protocol=\"HTTP\/1.1\"/Connector port=\"$PORT\" protocol=\"HTTP\/1.1\"/" \
       "$CATALINA_HOME/conf/server.xml" > "$CATALINA_BASE/conf/server.xml"
cp "$ROOT/setenv.sh" "$CATALINA_BASE/bin/setenv.sh"

(cd "$ROOT" && mvn -q -DskipTests package)
rm -rf "$CATALINA_BASE/webapps/adaptive-practice" "$CATALINA_BASE/webapps/adaptive-practice.war"
# WAR 里的文件时间戳是固定值，Tomcat 会误以为旧的 JSP 编译结果仍然有效，所以每次清掉
rm -rf "$CATALINA_BASE/work/Catalina/localhost/adaptive-practice"
cp "$ROOT/target/adaptive-practice.war" "$CATALINA_BASE/webapps/"

echo "启动中：http://localhost:$PORT/adaptive-practice/"
exec "$CATALINA_HOME/bin/catalina.sh" run
