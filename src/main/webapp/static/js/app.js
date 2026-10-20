/**
 * 统一的 AJAX 封装：带上 X-Requested-With，让 ExceptionFilter / AuthFilter 返回 JSON；
 * 后端约定响应体为 {code, msg, data}，code 为 0 表示成功。
 */
async function api(url, options = {}) {
    const resp = await fetch(url, {
        ...options,
        headers: {'X-Requested-With': 'XMLHttpRequest', ...(options.headers || {})},
    });
    if (resp.status === 401) {
        // 重新加载会被 AuthFilter 重定向到登录页
        location.reload();
        throw new Error('登录已过期');
    }
    const body = await resp.json();
    if (body.code !== 0) {
        throw new Error(body.msg || '请求失败');
    }
    return body.data;
}

/**
 * 通用表单行为（用 data 属性声明，页面上不写内联脚本）：
 * - form[data-confirm]：提交前确认，例如删除；
 * - select[data-autosubmit]：选中后立即提交所在表单（筛选栏）；data-clear 列出提交前要清空的字段。
 */
document.addEventListener('submit', (e) => {
    const form = e.target;
    if (form.dataset.confirm && !confirm(form.dataset.confirm)) {
        e.preventDefault();
        return;
    }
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

document.addEventListener('change', (e) => {
    const el = e.target;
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

/** details.pop 弹出的小表单：同时只开一个，点外面或按 Esc 关闭；打开时聚焦第一个输入框。 */
document.addEventListener('toggle', (e) => {
    const pop = e.target;
    if (!(pop instanceof HTMLDetailsElement) || !pop.matches('.pop') || !pop.open) {
        return;
    }
    document.querySelectorAll('details.pop[open]').forEach((other) => {
        if (other !== pop) {
            other.open = false;
        }
    });
    const input = pop.querySelector('input:not([type="hidden"])');
    if (input) {
        input.focus();
        input.select();
    }
}, true);

document.addEventListener('click', (e) => {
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
