/**
 * 组卷页面的小交互（没有脚本时页面也能用，只是少了这些便利）：
 * - 从题库挑选：全选本页、按钮上显示已勾选几道；
 * - 随机抽题：增加 / 删除抽题规则行。
 */

// ---------- 从题库挑选 ----------
const pickForm = document.querySelector('[data-pick-form]');
if (pickForm) {
    const all = pickForm.querySelector('[data-pick-all]');
    const submit = pickForm.querySelector('[data-pick-submit]');
    const boxes = () => [...pickForm.querySelectorAll('input[name="qid"]:not(:disabled)')];
    const label = submit.lastChild.textContent;

    const refresh = () => {
        const list = boxes();
        const n = list.filter((b) => b.checked).length;
        submit.lastChild.textContent = n > 0 ? `${label}（${n} 道）` : label;
        submit.toggleAttribute('disabled', n === 0);
        all.checked = list.length > 0 && n === list.length;
        all.indeterminate = n > 0 && n < list.length;
        all.disabled = list.length === 0;
    };

    all.addEventListener('change', () => {
        boxes().forEach((b) => { b.checked = all.checked; });
        refresh();
    });
    pickForm.addEventListener('change', (e) => {
        if (e.target.name === 'qid') {
            refresh();
        }
    });
    refresh();
}

// ---------- 随机抽题 ----------
const quotaList = document.querySelector('[data-quota-list]');
if (quotaList) {
    let next = quotaList.children.length;

    /** 新的一行：复制第一行，清空取值，给 id / for 换上新编号。 */
    const addRow = () => {
        const row = quotaList.firstElementChild.cloneNode(true);
        const n = next++;
        row.querySelectorAll('[id]').forEach((el) => {
            el.id = el.id.replace(/-\d+$/, `-${n}`);
        });
        row.querySelectorAll('label[for]').forEach((el) => {
            el.htmlFor = el.htmlFor.replace(/-\d+$/, `-${n}`);
        });
        row.querySelectorAll('select').forEach((el) => { el.selectedIndex = 0; });
        row.querySelectorAll('input').forEach((el) => { el.value = ''; });
        quotaList.append(row);
        renumber();
        row.querySelector('select').focus();
    };

    const renumber = () => {
        [...quotaList.children].forEach((row, i) => {
            row.querySelector('legend').textContent = `第 ${i + 1} 条规则`;
        });
    };

    document.querySelector('[data-quota-add]').addEventListener('click', addRow);
    quotaList.addEventListener('click', (e) => {
        const btn = e.target.closest('[data-quota-remove]');
        if (!btn) {
            return;
        }
        const row = btn.closest('.quota');
        if (quotaList.children.length === 1) {
            // 只剩一行时清空，不删掉
            row.querySelectorAll('select').forEach((el) => { el.selectedIndex = 0; });
            row.querySelectorAll('input').forEach((el) => { el.value = ''; });
            row.querySelector('select').focus();
            return;
        }
        const focusTarget = row.previousElementSibling || row.nextElementSibling;
        row.remove();
        renumber();
        focusTarget.querySelector('select').focus();
    });
}

// ---------- 草稿试卷：实时合计分值并提示未保存 ----------
const scoreInputs = [...document.querySelectorAll('input[form="scores-form"].input-score')];
const totalEl = document.querySelector('[data-total-score]');
const dirtyEl = document.querySelector('[data-score-dirty]');
if (scoreInputs.length > 0 && totalEl) {
    const parseScore = (raw) => {
        const normalized = raw.trim().replace(/[．。]/g, '.')
            .replace(/[０-９]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 0xFF10 + 0x30));
        if (!/^\d+(\.\d0*)?$/.test(normalized)) {
            return null;
        }
        const val = Number(normalized);
        return val >= 0.5 && val <= 100 ? Math.round(val * 10) : null;
    };
    const refreshScores = () => {
        let tenths = 0;
        let valid = true;
        let dirty = false;
        scoreInputs.forEach((input) => {
            if (input.value !== input.defaultValue) {
                dirty = true;
            }
            const n = parseScore(input.value);
            if (n === null) {
                valid = false;
            } else {
                tenths += n;
            }
        });
        if (valid) {
            totalEl.textContent = tenths % 10 === 0 ? String(tenths / 10) : (tenths / 10).toFixed(1);
        }
        if (dirtyEl) {
            dirtyEl.hidden = !dirty;
        }
    };
    scoreInputs.forEach((input) => input.addEventListener('input', refreshScores));
}
