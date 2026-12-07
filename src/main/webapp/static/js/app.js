/**
 * 统一的 AJAX 封装：带上 X-Requested-With，让 ExceptionFilter / AuthFilter 返回 JSON；
 * 带上页面 <meta name="csrf-token"> 里的令牌，写请求由 CsrfFilter 校验；
 * 后端约定响应体为 {code, msg, data}，code 为 0 表示成功；失败时抛出的 Error 带上 code（即 HTTP 状态码），
 * 调用方可以区分“状态已变、不必重试”（如 409）和网络问题（code 为 0）。
 */
async function api(url, options = {}) {
    let resp;
    const csrf = document.querySelector('meta[name="csrf-token"]');
    try {
        resp = await fetch(url, {
            ...options,
            headers: {
                'X-Requested-With': 'XMLHttpRequest',
                ...(csrf ? {'X-CSRF-Token': csrf.content} : {}),
                ...(options.headers || {}),
            },
        });
    } catch (e) {
        throw Object.assign(new Error('网络连接中断'), {code: 0});
    }
    if (resp.status === 401) {
        // 重新加载会被 AuthFilter 重定向到登录页
        location.reload();
        throw Object.assign(new Error('登录已过期'), {code: 401});
    }
    let body;
    try {
        body = await resp.json();
    } catch (e) {
        throw Object.assign(new Error('服务器返回的内容无法识别'), {code: resp.status});
    }
    if (body.code !== 0) {
        throw Object.assign(new Error(body.msg || '请求失败'), {code: body.code});
    }
    return body.data;
}

/**
 * 页面内的确认对话框，代替浏览器原生 confirm()：原生对话框在有的环境里会被直接屏蔽
 * （例如桌面应用内置的浏览器，不显示、立即返回“取消”），按钮看起来就像没反应。
 * 确认按钮的文字沿用被点按钮的文字（“发布练习”“删除草稿”），危险操作用红色按钮、默认聚焦“取消”。
 */
function confirmDialog(message, actionLabel, danger) {
    let dialog = document.getElementById('confirm-dialog');
    if (!dialog) {
        dialog = document.createElement('dialog');
        dialog.id = 'confirm-dialog';
        dialog.className = 'dialog';
        dialog.setAttribute('aria-labelledby', 'confirm-dialog-msg');
        dialog.innerHTML = '<form method="dialog" class="dialog-body">'
            + '<p id="confirm-dialog-msg"></p>'
            + '<div class="form-actions dialog-actions">'
            + '<button class="btn btn-secondary" value="cancel" data-cancel>取消</button>'
            + '<button class="btn" value="ok" data-ok></button>'
            + '</div></form>';
        document.body.append(dialog);
    }
    dialog.querySelector('#confirm-dialog-msg').textContent = message;
    const ok = dialog.querySelector('[data-ok]');
    ok.textContent = actionLabel || '确定';
    ok.className = 'btn ' + (danger ? 'btn-danger' : 'btn-primary');
    dialog.returnValue = '';
    dialog.showModal();
    (danger ? dialog.querySelector('[data-cancel]') : ok).focus();
    return new Promise((resolve) => {
        dialog.addEventListener('close', () => resolve(dialog.returnValue === 'ok'), {once: true});
    });
}

/** 点对话框外面（遮罩）也算取消。 */
document.addEventListener('click', (e) => {
    if (e.target.id === 'confirm-dialog') {
        e.target.close('cancel');
    }
});

function checkMatch(confirmEl) {
    const target = confirmEl.form && confirmEl.form.elements[confirmEl.dataset.match];
    if (!target) {
        return true;
    }
    const mismatch = confirmEl.value !== '' && confirmEl.value !== target.value;
    if (mismatch) {
        confirmEl.setAttribute('aria-invalid', 'true');
    } else {
        confirmEl.removeAttribute('aria-invalid');
    }
    const errId = confirmEl.getAttribute('aria-describedby');
    const errEl = errId ? document.getElementById(errId) : null;
    if (errEl) {
        errEl.hidden = !mismatch;
    }
    return !mismatch;
}

function refreshCharCount(field) {
    if (!field || !field.id) {
        return;
    }
    const hint = document.querySelector(`[data-count-for="${CSS.escape(field.id)}"]`);
    if (!hint) {
        return;
    }
    const max = field.maxLength > 0 ? field.maxLength : 5000;
    hint.textContent = field.value.length > 0
        ? `已输入 ${field.value.length} / ${max} 字`
        : `最多 ${max} 字`;
}
window.refreshCharCount = refreshCharCount;
document.querySelectorAll('[data-count-for]').forEach((hint) => {
    refreshCharCount(document.getElementById(hint.dataset.countFor));
});

function hasReviewAnswer(form) {
    const radios = [...form.querySelectorAll('input[type="radio"], input[type="checkbox"]')];
    if (radios.some((f) => f.checked)) {
        return true;
    }
    const texts = [...form.querySelectorAll('input:not([type="hidden"]):not([type="radio"]):not([type="checkbox"]), textarea')];
    return texts.some((f) => f.value.trim() !== '');
}

function showEmptyReviewTip(form) {
    let tip = form.querySelector('[data-empty-tip]');
    if (!tip) {
        tip = document.createElement('p');
        tip.className = 'field-error';
        tip.setAttribute('role', 'alert');
        tip.dataset.emptyTip = '1';
        tip.textContent = '请先作答，或点击“跳过并查看答案”。';
        const actions = form.querySelector('.form-actions');
        if (actions) {
            actions.before(tip);
        } else {
            form.append(tip);
        }
    }
    const first = form.querySelector('input:not([type="hidden"]), textarea');
    if (first) {
        first.focus();
    }
}

/**
 * 通用表单行为（用 data 属性声明，页面上不写内联脚本）：
 * - form[data-confirm]：提交前在页面内确认，例如删除、发布；
 * - select[data-autosubmit]：选中后立即提交所在表单（筛选栏）；data-clear 列出提交前要清空的字段。
 */
document.addEventListener('submit', (e) => {
    const form = e.target;
    // 对话框里的 method="dialog" 表单只是关闭对话框，不发请求，不走下面的确认和防重复提交
    if (form.method === 'dialog') {
        return;
    }
    if (form.matches('.review-form')) {
        const sub = e.submitter;
        const skipCheck = sub && (sub.name === 'giveup' || sub.name === 'selfcheck');
        if (!skipCheck && !hasReviewAnswer(form)) {
            e.preventDefault();
            showEmptyReviewTip(form);
            return;
        }
    }
    const badMatch = [...form.querySelectorAll('[data-match]')].find((el) => !checkMatch(el));
    if (badMatch) {
        e.preventDefault();
        badMatch.focus();
        return;
    }
    if (form.dataset.confirm && !form.dataset.confirmed) {
        e.preventDefault();
        if (form.dataset.busy) {
            return;
        }
        const submitter = e.submitter;
        const label = submitter ? submitter.textContent.trim() : '';
        const danger = !!submitter && (submitter.classList.contains('is-danger') || submitter.classList.contains('btn-danger'));
        confirmDialog(form.dataset.confirm, label, danger).then((yes) => {
            if (yes) {
                // 再提交一次，带上原来被点的按钮（保留它的 name/value），这次跳过确认
                form.dataset.confirmed = '1';
                form.requestSubmit(submitter && submitter.form === form ? submitter : undefined);
            } else if (submitter) {
                submitter.focus();
            }
        });
        return;
    }
    delete form.dataset.confirmed;
    // 防重复提交：第一次提交后忽略后续提交，被点的按钮显示转圈。
    // 不用 disabled：提交事件之后才收集表单数据，禁用的按钮会把它的 name/value（如 next=new）丢掉
    if (form.dataset.busy) {
        e.preventDefault();
        return;
    }
    form.dataset.busy = '1';
    const button = e.submitter || form.querySelector('[type="submit"]');
    if (button && button.classList.contains('btn')) {
        button.classList.add('is-busy');
        button.setAttribute('aria-busy', 'true');
    }
}, false);

/** 浏览器“后退”从缓存恢复页面时，清掉上次提交留下的等待状态。 */
window.addEventListener('pageshow', (e) => {
    if (!e.persisted) {
        return;
    }
    document.querySelectorAll('form[data-busy]').forEach((form) => delete form.dataset.busy);
    document.querySelectorAll('.btn.is-busy').forEach((button) => {
        button.classList.remove('is-busy');
        button.removeAttribute('aria-busy');
    });
});

document.addEventListener('input', (e) => {
    const el = e.target;
    refreshCharCount(el);
    if (el.matches && el.matches('[data-match]')) {
        checkMatch(el);
    } else if (el.form && el.name) {
        el.form.querySelectorAll(`[data-match="${CSS.escape(el.name)}"]`).forEach(checkMatch);
    }
    if (el.form && el.form.matches('.review-form')) {
        el.form.querySelector('[data-empty-tip]')?.remove();
    }
});

document.addEventListener('change', (e) => {
    const el = e.target;
    const wrongToggle = el.closest('[data-wrong-only]');
    if (wrongToggle) {
        const panel = wrongToggle.closest('.panel');
        if (panel) {
            panel.querySelectorAll('.paper > li[data-correct="true"]').forEach((li) => {
                li.hidden = wrongToggle.checked;
            });
        }
        return;
    }
    if (el.form && el.form.matches('.review-form')) {
        el.form.querySelector('[data-empty-tip]')?.remove();
    }
    if (!el.matches('select[data-autosubmit]') || !el.form) {
        return;
    }
    (el.dataset.clear || '').split(',').filter(Boolean).forEach((name) => {
        const field = el.form.elements[name.trim()];
        if (field) {
            field.value = '';
        }
    });
    el.form.requestSubmit();
});

function clearPopPos(pop) {
    const body = pop.querySelector('.pop-body');
    if (!body) {
        return;
    }
    body.style.position = '';
    body.style.top = '';
    body.style.bottom = '';
    body.style.left = '';
    body.style.right = '';
    body.style.transformOrigin = '';
}

function positionTablePop(pop) {
    const body = pop.querySelector('.pop-body');
    const summary = pop.querySelector('summary');
    if (!body || !summary) {
        return;
    }
    clearPopPos(pop);
    if (!pop.closest('.table-wrap') || window.innerWidth <= 640) {
        return;
    }
    const rect = summary.getBoundingClientRect();
    const gap = 4;
    body.style.position = 'fixed';
    body.style.right = Math.max(8, window.innerWidth - rect.right) + 'px';
    body.style.left = 'auto';
    const bodyHeight = body.offsetHeight;
    const spaceBelow = window.innerHeight - rect.bottom - gap;
    const spaceAbove = rect.top - gap;
    if (spaceBelow < bodyHeight && spaceAbove > spaceBelow) {
        body.style.bottom = (window.innerHeight - rect.top + gap) + 'px';
        body.style.top = 'auto';
        body.style.transformOrigin = 'bottom right';
    } else {
        body.style.top = (rect.bottom + gap) + 'px';
        body.style.bottom = 'auto';
        body.style.transformOrigin = 'top right';
    }
}

/** details.pop 弹出的小表单：同时只开一个，点外面或按 Esc 关闭；打开时聚焦第一个输入框。 */
document.addEventListener('toggle', (e) => {
    const pop = e.target;
    if (!(pop instanceof HTMLDetailsElement) || !pop.matches('.pop')) {
        return;
    }
    if (!pop.open) {
        clearPopPos(pop);
        return;
    }
    document.querySelectorAll('details.pop[open]').forEach((other) => {
        if (other !== pop) {
            other.open = false;
        }
    });
    positionTablePop(pop);
    const input = pop.querySelector('input:not([type="hidden"])');
    if (input) {
        input.focus();
        input.select();
    }
}, true);

window.addEventListener('resize', () => {
    document.querySelectorAll('.table-wrap details.pop[open]').forEach((pop) => {
        pop.open = false;
    });
});

document.addEventListener('scroll', (e) => {
    const open = document.querySelectorAll('.table-wrap details.pop[open]');
    if (open.length === 0) {
        return;
    }
    if (e.target instanceof Element && e.target.classList.contains('table-wrap')) {
        open.forEach((pop) => {
            if (e.target.contains(pop)) {
                pop.open = false;
            }
        });
        return;
    }
    open.forEach(positionTablePop);
}, true);

document.addEventListener('click', (e) => {
    const dismiss = e.target.closest('[data-dismiss-alert]');
    if (dismiss) {
        dismiss.closest('.alert')?.remove();
        return;
    }
    const close = e.target.closest('[data-pop-close]');
    if (close) {
        const pop = close.closest('details.pop');
        pop.open = false;
        pop.querySelector('summary').focus();
        return;
    }
    document.querySelectorAll('details.pop[open]').forEach((pop) => {
        if (!pop.contains(e.target)) {
            pop.open = false;
        }
    });
});

document.addEventListener('keydown', (e) => {
    if (e.key !== 'Escape') {
        return;
    }
    const pop = document.querySelector('details.pop[open]');
    if (pop) {
        pop.open = false;
        pop.querySelector('summary').focus();
    }
});

/**
 * 等后台 AI 任务（错因分析、简答题建议分）：
 * - a[data-reload]：重新加载当前页面并保留滚动位置。链接地址和当前页只差 #锚点 时，浏览器只会跳锚点、不会重新请求，所以要用脚本刷新；
 * - [data-ai-pending]：页面上有还在生成的 AI 结果时，每 3 秒在后台取一次当前页，排队中的变少了就刷新页面。
 *   正在填写的表单（例如复核时输入了分数）不打断，等填完再说；最多等 2 分钟，之后只能手动刷新。
 */
document.addEventListener('click', (e) => {
    const link = e.target.closest('a[data-reload]');
    if (link && !e.defaultPrevented && e.button === 0 && !e.metaKey && !e.ctrlKey && !e.shiftKey) {
        e.preventDefault();
        location.reload();
    }
});

(() => {
    const pending = () => document.querySelectorAll('[data-ai-pending]').length;
    if (pending() === 0) {
        return;
    }
    const editing = () => [...document.querySelectorAll('input, textarea')].some((el) =>
        el.type !== 'hidden' && (el === document.activeElement || el.value !== el.defaultValue));
    let tries = 0;
    const poll = async () => {
        if (++tries > 40) {
            return;
        }
        try {
            const resp = await fetch(location.href, {cache: 'no-store', credentials: 'same-origin'});
            if (resp.ok && resp.url === location.href.split('#')[0]) {
                const doc = new DOMParser().parseFromString(await resp.text(), 'text/html');
                if (doc.querySelectorAll('[data-ai-pending]').length < pending() && !editing()) {
                    location.reload();
                    return;
                }
            }
        } catch (err) {
            // 网络抖动：下一轮再试
        }
        setTimeout(poll, 3000);
    };
    setTimeout(poll, 3000);
})();
