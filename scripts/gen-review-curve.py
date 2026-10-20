#!/usr/bin/env python3
"""生成登录页左侧的复习曲线图 src/main/webapp/static/img/review-curve.svg。

模型（示意，不是精确的记忆模型）：
- 记忆保持率 R(t) = exp(-(t - 上次复习) / S)
- 按第 1、2、4、7、15 天复习，每次复习后 R 回到 100%，稳定度 S 乘以 2.3，曲线越来越平
- 虚线是不复习时的遗忘曲线
复习间隔和 wrong_item 的 review_stage 一致；改间隔时同时改这里的 REVIEWS 并重新运行：
    python3 scripts/gen-review-curve.py
"""
import math
from pathlib import Path

REVIEWS = [1, 2, 4, 7, 15]
END_DAY = 19
S0, GROWTH = 0.9, 2.3

W, H = 600, 250
X0, DX = 24, 30          # 第 d 天 → x
YT, YB = 34, 214         # 保持率 100% → YT，0 → YB

LINE = "#DCE3F0"         # --navy-100
LABEL = "#93A0BA"        # --navy-300
GROUND = "#1D2B4A"       # --navy-800


def x(d):
    return X0 + d * DX


def y(r):
    return YB - r * (YB - YT)


def review_path():
    s, last = S0, 0.0
    d = f"M{x(0):.1f},{y(1):.1f}"
    for rv in REVIEWS + [END_DAY]:
        steps = round((rv - last) / 0.2)
        for i in range(1, steps + 1):
            t = last + i * 0.2
            d += f" L{x(t):.1f},{y(math.exp(-(t - last) / s)):.1f}"
        if rv != END_DAY:
            d += f" L{x(rv):.1f},{y(1):.1f}"
            last, s = rv, s * GROWTH
    return d


def forget_path():
    d = f"M{x(0):.1f},{y(1):.1f}"
    for i in range(1, round(END_DAY / 0.2) + 1):
        t = i * 0.2
        r = math.exp(-t / S0) * 0.8 + 0.2 * math.exp(-t / 30)
        d += f" L{x(t):.1f},{y(r):.1f}"
    return d


def main():
    guides = "".join(
        f'<line x1="{x(r)}" y1="{y(1)}" x2="{x(r)}" y2="{YB}" stroke="{LINE}" stroke-opacity=".10" stroke-dasharray="2 5"/>'
        for r in REVIEWS)
    nodes = "".join(
        f'<circle cx="{x(r)}" cy="{y(1)}" r="4" fill="{GROUND}" stroke="{LINE}" stroke-opacity=".55" stroke-width="1.5"/>'
        for r in REVIEWS[:-1])
    last = REVIEWS[-1]
    nodes += f'<circle cx="{x(last)}" cy="{y(1)}" r="5" fill="{LINE}"/>'
    labels = "".join(
        f'<text x="{x(r)}" y="{YB + 22}" text-anchor="middle">{"第 1 天" if i == 0 else r}</text>'
        for i, r in enumerate(REVIEWS))

    svg = f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" width="{W}" height="{H}">
  <!-- 由 scripts/gen-review-curve.py 生成，不要手改 -->
  <style>text {{ font: 12px -apple-system, "PingFang SC", "Microsoft YaHei", sans-serif; fill: {LABEL}; fill-opacity: .75; }}</style>
  <line x1="{X0}" y1="{YB}" x2="{W}" y2="{YB}" stroke="{LINE}" stroke-opacity=".14"/>
  {guides}
  <path d="{forget_path()}" fill="none" stroke="{LINE}" stroke-opacity=".20" stroke-width="1.5" stroke-dasharray="4 6"/>
  <path d="{review_path()}" fill="none" stroke="{LINE}" stroke-opacity=".34" stroke-width="1.75" stroke-linejoin="round"/>
  {nodes}
  {labels}
  <text x="{x(last)}" y="{y(1) - 14}" text-anchor="middle" style="fill:{LINE};fill-opacity:.8">已掌握</text>
  <text x="{x(9.5)}" y="{YB - 12}">不复习</text>
</svg>
'''
    out = Path(__file__).resolve().parent.parent / "src/main/webapp/static/img/review-curve.svg"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(svg, encoding="utf-8")
    print(f"写入 {out}（{len(svg)} 字节）")


if __name__ == "__main__":
    main()
