/**
 * 作答页：一次显示一题、答题卡、倒计时、自动保存。
 * 自动保存（spec §4）：每 30 秒、切换题目时、页面被切到后台或关闭时，把改动过的题 POST 到 /student/practices/save。
 * 服务器只在作答中且没过截止时间时接受；返回 409（已交卷、已截止）就锁定页面，不再重试。
 */
(() => {
    const root = document.getElementById('answer');
    if (!root) {
        return;
    }
    const AUTOSAVE_MS = 30000;
    const URGENT_SECONDS = 300;
    const practiceId = Number(root.dataset.practiceId);
    const saveUrl = root.dataset.saveUrl;
    let editable = root.dataset.editable === 'true';

    const items = [...root.querySelectorAll('.answer-paper > li')];
    const sheetLinks = [...root.querySelectorAll('.sheet-item')];
    const statusEl = document.getElementById('save-status');
    const saveNow = document.getElementById('save-now');
    const answeredEl = document.getElementById('answered-count');

    /** 改动过、还没保存成功的题目 id。 */
    const dirty = new Set();
    let saving = null;
    let current = 0;

    // ---------- 一次显示一题 ----------

    root.classList.add('is-paged');
    items.forEach((li) => li.querySelector('.answer-nav').hidden = false);

    function indexFromHash() {
        const i = items.findIndex((li) => '#' + li.id === location.hash);
        return i < 0 ? 0 : i;
    }

    function show(index, focus) {
        if (index < 0 || index >= items.length) {
            return;
        }
        if (index !== current && dirty.size > 0) {
            save();
        }
        current = index;
        items.forEach((li, i) => li.hidden = i !== index);
        sheetLinks.forEach((a, i) => {
            a.classList.toggle('is-current', i === index);
            if (i === index) {
                a.setAttribute('aria-current', 'step');
            } else {
                a.removeAttribute('aria-current');
            }
        });
        history.replaceState(null, '', '#' + items[index].id);
        if (focus) {
            // 换题后把焦点放到题干上，读屏能读出新题；页面滚回试题顶部
            const stem = items[index].querySelector('.stem');
            stem.tabIndex = -1;
            stem.focus({preventScroll: true});
            root.scrollIntoView({block: 'start', behavior: 'smooth'});
        }
    }

    root.addEventListener('click', (e) => {
        const go = e.target.closest('[data-go]');
        if (go) {
            show(current + (go.dataset.go === 'next' ? 1 : -1), true);
            return;
        }
        const link = e.target.closest('.sheet-item');
        if (link) {
            e.preventDefault();
            show(sheetLinks.indexOf(link), true);
        }
    });

    // ---------- 读取答案 ----------

    function valueOf(li) {
        const name = 'q' + li.dataset.qid;
        const fields = [...li.querySelectorAll(`[name="${name}"]`)];
        switch (li.dataset.type) {
            case 'SINGLE':
            case 'JUDGE': {
                const checked = fields.find((f) => f.checked);
                return checked ? checked.value : null;
            }
            case 'MULTIPLE':
                return fields.filter((f) => f.checked).map((f) => f.value);
            case 'BLANK':
                return fields.map((f) => f.value);
            default:
                return fields[0].value;
        }
    }

    function isAnswered(value) {
        if (Array.isArray(value)) {
            return value.some((v) => v.trim() !== '');
        }
        return value !== null && value.trim() !== '';
    }

    function refreshAnswered(li) {
        const link = sheetLinks[items.indexOf(li)];
        const answered = isAnswered(valueOf(li));
        link.classList.toggle('is-answered', answered);
        link.setAttribute('aria-label', link.getAttribute('aria-label').replace(/(已答|未答)$/,answered ? '已答' : '未答'));
        answeredEl.textContent = sheetLinks.filter((a) => a.classList.contains('is-answered')).length;
    }

    function onEdit(e) {
        const li = e.target.closest('.answer-paper > li');
        if (!li || !editable) {
            return;
        }
        dirty.add(li.dataset.qid);
        refreshAnswered(li);
        updateCount(e.target);
        setStatus('有改动，稍后自动保存');
    }

    root.addEventListener('input', onEdit);
    root.addEventListener('change', onEdit);

    /** 简答题字数。 */
    function updateCount(field) {
        const hint = root.querySelector(`[data-count-for="${field.id}"]`);
        if (hint) {
            hint.textContent = `已写 ${field.value.length} / ${field.maxLength} 字`;
        }
    }
    root.querySelectorAll('.textarea-answer').forEach((t) => t.value && updateCount(t));

    // ---------- 自动保存 ----------

    function setStatus(text, error) {
        statusEl.textContent = text;
        statusEl.classList.toggle('is-error', !!error);
    }

    function lock(message) {
        editable = false;
        dirty.clear();
        root.querySelectorAll('.answer-paper input, .answer-paper textarea').forEach((f) => f.disabled = true);
        if (saveNow) {
            saveNow.disabled = true;
        }
        setStatus(message);
    }

    /**
     * 保存改动过的题。同一时间只发一个请求；请求期间又有改动，结束后接着保存。
     * keepalive：页面关闭时请求也能发完。
     */
    function save(keepalive) {
        if (!editable || dirty.size === 0) {
            return saving || Promise.resolve();
        }
        if (saving) {
            return saving.then(() => save(keepalive));
        }
        const ids = [...dirty];
        dirty.clear();
        const answers = {};
        ids.forEach((id) => answers[id] = valueOf(root.querySelector(`.answer-paper > li[data-qid="${id}"]`)));
        setStatus('正在保存…');
        saving = api(saveUrl, {
            method: 'POST',
            keepalive: !!keepalive,
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({id: practiceId, answers}),
        }).then((data) => {
            setStatus(dirty.size > 0 ? '有改动，稍后自动保存' : `已保存 · ${data.savedAt}`);
        }).catch((err) => {
            if (err.code === 409) {
                lock(err.message);
                return;
            }
            // 网络断了或服务器出错：放回待保存，下一轮再试
            ids.forEach((id) => dirty.add(id));
            setStatus(`保存失败：${err.message}。稍后会自动重试`, true);
        }).finally(() => {
            saving = null;
        });
        return saving;
    }

    if (saveNow) {
        saveNow.addEventListener('click', () => {
            if (dirty.size === 0 && !saving) {
                setStatus('没有新的改动，答案都已保存');
                return;
            }
            save();
        });
    }
    setInterval(() => save(), AUTOSAVE_MS);
    document.addEventListener('visibilitychange', () => {
        if (document.visibilityState === 'hidden') {
            save(true);
        }
    });
    window.addEventListener('pagehide', () => save(true));

    // ---------- 倒计时 ----------

    const countdown = document.getElementById('countdown');
    const countdownValue = document.getElementById('countdown-value');
    const deadline = Date.now() + Number(root.dataset.remaining) * 1000;

    function pad(n) {
        return String(n).padStart(2, '0');
    }

    function tick() {
        const left = Math.max(0, Math.round((deadline - Date.now()) / 1000));
        const days = Math.floor(left / 86400);
        const hms = `${pad(Math.floor(left % 86400 / 3600))}:${pad(Math.floor(left % 3600 / 60))}:${pad(left % 60)}`;
        countdownValue.textContent = days > 0 ? `${days} 天 ${hms}` : hms;
        countdown.classList.toggle('is-urgent', left > 0 && left <= URGENT_SECONDS);
        if (left === 15) {
            // 快到截止时间，把最后的改动先存下来，不等 30 秒那一轮
            save();
        }
        if (left === 0) {
            countdown.classList.add('is-over');
            countdownValue.textContent = '已截止';
            if (editable) {
                save().then(() => lock('已到截止时间，答案已锁定，系统会自动交卷'));
            }
            return false;
        }
        return true;
    }

    if (tick()) {
        const timer = setInterval(() => tick() || clearInterval(timer), 1000);
    }

    show(indexFromHash(), false);
})();
