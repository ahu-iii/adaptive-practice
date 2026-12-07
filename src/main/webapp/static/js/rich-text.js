/**
 * 题干、选项、答案、解析里的“带格式文本”渲染。
 * <p>
 * 服务端一律用 <c:out> 输出转义后的纯文本，这里在浏览器里读 textContent，再用 DOM 接口（不拼 innerHTML）
 * 重新排成：代码块（```lang … ```，没写围栏但明显是多行代码的也认）、行内代码（`x`）、
 * 数学公式（$…$、$$…$$、\(…\)、\[…\]，用 KaTeX 渲染，页面里有公式时才加载）、粗体（**x**），其余文字保留换行。
 * <p>
 * 用法：元素加 class="rich"（完整渲染）或 class="rich-inline"（表格里的题干摘要：只做行内渲染，代码块压成一行）。
 */
(function () {
    'use strict';

    const SCRIPT_URL = document.currentScript && document.currentScript.src;
    const KATEX_BASE = SCRIPT_URL ? new URL('../vendor/katex/', SCRIPT_URL).href : null;

    // ---------- 切块：代码块 / 独立公式 / 普通文字 ----------

    const FENCE = /^[ \t]*(`{3,}|~{3,})[ \t]*([\w#+.-]*)[^\n]*$/;

    /** 把整段文字切成 [{kind:'code'|'math'|'text', ...}]。 */
    function blocks(src) {
        const out = [];
        const lines = src.replace(/\r\n?/g, '\n').split('\n');
        let text = [];
        const flushText = () => {
            if (text.length) {
                splitDisplayMath(text.join('\n'), out);
                text = [];
            }
        };
        for (let i = 0; i < lines.length; i++) {
            const m = lines[i].match(FENCE);
            if (!m) {
                // 同一行里的 ```code```（模型偶尔这样写）
                const one = lines[i].match(/^(.*?)```([\w#+.-]*)\s+(.+?)```(.*)$/);
                if (one && one[3].trim()) {
                    text.push(one[1]);
                    flushText();
                    out.push({kind: 'code', lang: one[2], code: one[3]});
                    if (one[4].trim()) text.push(one[4]);
                    continue;
                }
                text.push(lines[i]);
                continue;
            }
            flushText();
            const fence = m[1];
            const body = [];
            let j = i + 1;
            // 没闭合的围栏：后面全当代码
            while (j < lines.length && !lines[j].trim().startsWith(fence)) {
                body.push(lines[j]);
                j++;
            }
            out.push({kind: 'code', lang: m[2], code: dedent(body).join('\n')});
            i = j;
        }
        flushText();
        return detectBareCode(out);
    }

    /** 文字里的 $$…$$ 和 \[…\] 单独成块。 */
    function splitDisplayMath(s, out) {
        const re = /\$\$([\s\S]+?)\$\$|\\\[([\s\S]+?)\\\]/g;
        let last = 0;
        let m;
        while ((m = re.exec(s))) {
            if (m.index > last) out.push({kind: 'text', text: s.slice(last, m.index)});
            out.push({kind: 'math', tex: (m[1] || m[2]).trim()});
            last = re.lastIndex;
        }
        if (last < s.length) out.push({kind: 'text', text: s.slice(last)});
    }

    // 没写围栏的代码：连续两行以上“像代码”的行
    const CODE_LINE = /^(\s{2,}|\t)\S|[;{}]\s*(\/\/.*)?$|^\s*(#include|#define|import\s|package\s|from\s+\S+\s+import|(public|private|protected|static)\s|class\s+\w|interface\s+\w|def\s+\w+\(|function\s+\w*\(|(for|while|if|switch)\s*\(|else\b|return\b|System\.out|printf\s*\(|print\s*\(|console\.log|SELECT\s|INSERT\s|UPDATE\s|CREATE\s|<\/?[a-zA-Z][\w-]*[\s>])/;
    const CJK = /[㐀-鿿＀-￯]/g;

    function looksLikeCode(line) {
        if (!CODE_LINE.test(line)) return false;
        // 中文为主的句子不算（代码里的中文注释、字符串除外）
        const bare = line.replace(/\/\/.*$|#.*$|"[^"]*"|'[^']*'/g, '');
        const cjk = (bare.match(CJK) || []).length;
        return cjk === 0 || cjk / bare.replace(/\s/g, '').length < 0.3;
    }

    function detectBareCode(list) {
        const out = [];
        for (const b of list) {
            if (b.kind !== 'text') {
                out.push(b);
                continue;
            }
            const lines = b.text.split('\n');
            let text = [];
            for (let i = 0; i < lines.length;) {
                if (!looksLikeCode(lines[i])) {
                    text.push(lines[i++]);
                    continue;
                }
                let j = i;
                let codey = 0;
                // 连着的代码行，中间可以夹空行和单独的 } )
                while (j < lines.length && (looksLikeCode(lines[j]) || /^\s*[})\]]*;?\s*$/.test(lines[j]))) {
                    if (looksLikeCode(lines[j])) codey++;
                    j++;
                }
                while (j > i && !lines[j - 1].trim()) j--;
                if (codey >= 2) {
                    if (text.length) out.push({kind: 'text', text: text.join('\n')});
                    text = [];
                    out.push({kind: 'code', lang: '', code: dedent(lines.slice(i, j)).join('\n')});
                    i = j;
                } else {
                    text.push(lines[i++]);
                }
            }
            if (text.length) out.push({kind: 'text', text: text.join('\n')});
        }
        return out;
    }

    function dedent(lines) {
        const indents = lines.filter(l => l.trim()).map(l => l.match(/^[ \t]*/)[0].length);
        const n = indents.length ? Math.min(...indents) : 0;
        return lines.map(l => l.slice(Math.min(n, l.match(/^[ \t]*/)[0].length)));
    }

    // ---------- 行内：`code`、$tex$、\(tex\)、**粗体** ----------

    const INLINE = /`([^`\n]+)`|\\\((.+?)\\\)|\$(?!\s)([^$\n]+?)(?<!\s)\$(?!\d)|\*\*([^*\n]+)\*\*/g;

    function inline(text, parent, math) {
        let last = 0;
        let m;
        INLINE.lastIndex = 0;
        while ((m = INLINE.exec(text))) {
            if (m.index > last) parent.append(text.slice(last, m.index));
            if (m[1] !== undefined) {
                parent.append(el('code', 'rt-code', m[1]));
            } else if (m[4] !== undefined) {
                parent.append(el('strong', null, m[4]));
            } else {
                parent.append(mathNode(m[2] !== undefined ? m[2] : m[3], false, math));
            }
            last = INLINE.lastIndex;
        }
        if (last < text.length) parent.append(text.slice(last));
    }

    // ---------- 公式（KaTeX 懒加载） ----------

    let katexReady = null;

    function loadKatex() {
        if (window.katex) return Promise.resolve(window.katex);
        if (!katexReady) {
            katexReady = new Promise((resolve, reject) => {
                if (!KATEX_BASE) return reject(new Error('no base'));
                const css = document.createElement('link');
                css.rel = 'stylesheet';
                css.href = KATEX_BASE + 'katex.min.css';
                document.head.append(css);
                const js = document.createElement('script');
                js.src = KATEX_BASE + 'katex.min.js';
                js.onload = () => resolve(window.katex);
                js.onerror = reject;
                document.head.append(js);
            });
        }
        return katexReady;
    }

    function mathNode(tex, display, pending) {
        const node = el(display ? 'div' : 'span', display ? 'rt-math rt-math-display' : 'rt-math', tex);
        node.dataset.tex = tex;
        pending.push(node);
        return node;
    }

    function renderMath(nodes) {
        if (!nodes.length) return;
        loadKatex().then(katex => {
            for (const node of nodes) {
                try {
                    katex.render(node.dataset.tex, node, {
                        displayMode: node.classList.contains('rt-math-display'),
                        throwOnError: false,
                        strict: 'ignore',
                    });
                } catch (e) {
                    node.textContent = node.dataset.tex;
                }
            }
        }).catch(() => nodes.forEach(n => n.classList.add('rt-math-raw')));
    }

    // ---------- 代码高亮（只分注释、字符串、关键字三类，不做语言细分） ----------

    const KEYWORDS = new Set(('abstract assert boolean break byte case catch char class const continue default do double else enum '
        + 'extends final finally float for goto if implements import instanceof int interface long native new package private '
        + 'protected public return short static super switch synchronized this throw throws transient try void volatile while '
        + 'var let function async await yield typeof delete in of null true false undefined '
        + 'def elif except lambda pass raise with as from global nonlocal not and or is None True False print '
        + 'include define struct typedef unsigned signed sizeof namespace using template typename').split(' '));
    // SQL 关键字只在 ```sql 或者代码本身以 SQL 语句开头时用，免得 C/Java 里的 sum、count、max 被加粗
    const SQL_KEYWORDS = new Set(('select insert update delete from where join left right inner outer on group by order '
        + 'having limit values into set create table primary key foreign references drop alter index distinct count sum '
        + 'avg max min union and or not null is in like between as case when then else end exists').split(' '));
    const TOKEN = /(\/\/[^\n]*|\/\*[\s\S]*?\*\/|#(?!include|define)[^\n]*|--[^\n]*)|("(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*')|\b([A-Za-z_]\w*)\b/g;

    function highlight(code, lang, parent) {
        const l = (lang || '').toLowerCase();
        const sql = l === 'sql' || (!l && /^\s*(SELECT|INSERT|UPDATE|DELETE|CREATE|ALTER|DROP)\s/i.test(code));
        const hashComment = /^(py|python|sh|bash|shell|yaml|yml|r|ruby|rb)$/.test(l);
        let last = 0;
        let m;
        TOKEN.lastIndex = 0;
        while ((m = TOKEN.exec(code))) {
            let cls = null;
            if (m[1] !== undefined) {
                const c = m[1];
                // # 只在 Python/Shell 里是注释，-- 只在 SQL 里是注释
                if ((c.startsWith('#') && !hashComment) || (c.startsWith('--') && !sql)) {
                    TOKEN.lastIndex = m.index + 1;
                    continue;
                }
                cls = 'rt-c';
            } else if (m[2] !== undefined) {
                cls = 'rt-s';
            } else if (sql ? SQL_KEYWORDS.has(m[3].toLowerCase()) : KEYWORDS.has(m[3])) {
                cls = 'rt-k';
            }
            if (!cls) continue;
            if (m.index > last) parent.append(code.slice(last, m.index));
            parent.append(el('span', cls, m[0]));
            last = TOKEN.lastIndex;
        }
        if (last < code.length) parent.append(code.slice(last));
    }

    // ---------- 组装 ----------

    function el(tag, cls, text) {
        const e = document.createElement(tag);
        if (cls) e.className = cls;
        if (text !== undefined) e.textContent = text;
        return e;
    }

    function renderFull(node, math) {
        const src = node.textContent;
        const list = blocks(src);
        if (list.length === 1 && list[0].kind === 'text' && !/[`$\\*\n]/.test(src)) return;
        const frag = document.createDocumentFragment();
        list.forEach((b, idx) => {
            if (b.kind === 'code') {
                const pre = el('pre', 'rt-pre');
                if (b.lang) pre.dataset.lang = b.lang;
                const code = el('code');
                highlight(b.code, b.lang, code);
                pre.append(code);
                frag.append(pre);
            } else if (b.kind === 'math') {
                frag.append(mathNode(b.tex, true, math));
            } else {
                // 和代码块、公式块挨着的那一个换行不要
                let t = b.text;
                if (idx > 0) t = t.replace(/^[ \t]*\n/, '');
                if (idx < list.length - 1) t = t.replace(/\n[ \t]*$/, '');
                if (!t.trim()) return;
                const span = el('span', 'rt-text');
                inline(t, span, math);
                frag.append(span);
            }
        });
        node.textContent = '';
        node.append(frag);
    }

    function renderInline(node, math) {
        const src = node.textContent;
        const list = blocks(src);
        if (list.length === 1 && list[0].kind === 'text' && !/[`$\\*]/.test(src)) return;
        const frag = document.createDocumentFragment();
        let needSpace = false;
        const appendSpace = () => {
            if (needSpace) frag.append(' ');
            needSpace = true;
        };
        list.forEach((b) => {
            if (b.kind === 'code') {
                appendSpace();
                frag.append(el('span', 'rt-badge', b.lang ? `代码 · ${b.lang}` : '代码'));
            } else if (b.kind === 'math') {
                appendSpace();
                frag.append(mathNode(b.tex, false, math));
            } else {
                const t = b.text.replace(/\s*\n\s*/g, ' ').trim();
                if (!t) return;
                appendSpace();
                inline(t, frag, math);
            }
        });
        node.textContent = '';
        node.append(frag);
    }

    function renderRich(root) {
        const math = [];
        (root || document).querySelectorAll('.rich:not([data-rt]), .rich-inline:not([data-rt])').forEach(node => {
            node.dataset.rt = '1';
            node.classList.contains('rich') ? renderFull(node, math) : renderInline(node, math);
        });
        renderMath(math);
    }

    window.renderRich = renderRich;
    window.RichText = {blocks};
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', () => renderRich());
    } else {
        renderRich();
    }
})();
